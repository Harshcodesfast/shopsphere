
package com.ecommerce.order.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.order.client.ProductServiceClient;
import com.ecommerce.order.dto.InventoryExecution;
import com.ecommerce.order.dto.request.OrderItemRequest;
import com.ecommerce.order.entity.InventoryAttempt;
import com.ecommerce.order.entity.InventoryReservation;
import com.ecommerce.order.enums.InventoryAttemptStatus;
import com.ecommerce.order.enums.InventoryReservationStatus;
import com.ecommerce.order.repository.InventoryAttemptRepository;
import com.ecommerce.order.repository.InventoryReservationRepository;
import com.ecommerce.order.service.InventorySagaService;
import com.ecommerce.order.util.OrderFingerprint;

@Service
public class InventorySagaServiceImpl implements InventorySagaService {

	private final InventoryAttemptRepository attemptRepository;
	private final InventoryReservationRepository reservationRepository;
	private final ProductServiceClient productServiceClient;
	private final TransactionTemplate transactionTemplate;

	public InventorySagaServiceImpl(InventoryAttemptRepository attemptRepository,
			InventoryReservationRepository reservationRepository, ProductServiceClient productServiceClient,
			PlatformTransactionManager transactionManager) {

		this.attemptRepository = attemptRepository;
		this.reservationRepository = reservationRepository;
		this.productServiceClient = productServiceClient;

		this.transactionTemplate = new TransactionTemplate(transactionManager);

		// Commit Saga state independently of the order transaction.
		this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
	}

	@Override
	public InventoryExecution reserveInventory(Long userId, String idempotencyKey, List<OrderItemRequest> items,
			String accessToken) {

		if (items == null || items.isEmpty()) {
			throw new IllegalArgumentException("Inventory reservation items cannot be empty");
		}

		String requestHash = OrderFingerprint.generate(items);

		InventoryAttempt attempt = createOrLoadAttempt(userId, idempotencyKey, requestHash);

		Long attemptId = attempt.getId();
		String executionOwner = UUID.randomUUID().toString();

		int claimed = transactionTemplate.execute(status -> attemptRepository.claimExecution(attemptId, executionOwner,
				InventoryAttemptStatus.IN_PROGRESS));

		if (claimed != 1) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Another request is processing this inventory attempt " + "or the attempt is no longer available");
		}

		InventoryExecution execution = new InventoryExecution(attemptId, executionOwner);

		try {
			for (OrderItemRequest item : items) {

				if (item.productId() == null || item.quantity() == null || item.quantity() <= 0) {
					throw new IllegalArgumentException("Invalid inventory reservation item");
				}

				InventoryReservation reservation = getOrCreateReservation(execution, item);

				if (reservation.getStatus() == InventoryReservationStatus.RESERVED) {
					continue;
				}

				if (reservation.getStatus() != InventoryReservationStatus.PENDING) {
					throw new IllegalStateException(
							"Inventory reservation cannot proceed from status: " + reservation.getStatus());
				}

				updateReservationStatus(execution, reservation.getId(), InventoryReservationStatus.RESERVING, null);

				productServiceClient.reserveStock(reservation.getProductId(), reservation.getReserveOperationId(),
						reservation.getQuantity(), accessToken);

				updateReservationStatus(execution, reservation.getId(), InventoryReservationStatus.RESERVED, null);
			}

			return execution;

		} catch (RuntimeException exception) {

			try {
				updateAttemptStatus(execution, InventoryAttemptStatus.COMPENSATION_REQUIRED, false);

				compensateInventory(execution, accessToken);

			} catch (RuntimeException compensationException) {
				exception.addSuppressed(compensationException);
			}

			throw exception;
		}
	}

	@Override
	public void markOrderCreated(InventoryExecution execution) {

		updateAttemptStatus(execution, InventoryAttemptStatus.COMPLETED, true);
	}

	@Override
	public void compensateInventory(InventoryExecution execution, String accessToken) {

		updateAttemptStatus(execution, InventoryAttemptStatus.COMPENSATING, false);

		List<InventoryReservation> reservations = getReservations(execution.attemptId());

		reservations.sort(Comparator.comparing(InventoryReservation::getId).reversed());

		boolean compensationIncomplete = false;

		for (InventoryReservation reservation : reservations) {

			InventoryReservationStatus status = reservation.getStatus();

			if (status == InventoryReservationStatus.RELEASED || status == InventoryReservationStatus.FAILED
					|| status == InventoryReservationStatus.PENDING) {
				continue;
			}

			// A remote reserve call may have succeeded despite a timeout.
			if (status == InventoryReservationStatus.RESERVING) {
				compensationIncomplete = true;
				continue;
			}

			if (status != InventoryReservationStatus.RESERVED && status != InventoryReservationStatus.RELEASE_PENDING
					&& status != InventoryReservationStatus.RELEASING) {
				throw new IllegalStateException("Unexpected reservation status: " + status);
			}

			try {
				updateReservationStatus(execution, reservation.getId(), InventoryReservationStatus.RELEASING, null);

				productServiceClient.releaseStock(reservation.getProductId(), reservation.getReleaseOperationId(),
						reservation.getQuantity(), accessToken);

				updateReservationStatus(execution, reservation.getId(), InventoryReservationStatus.RELEASED, null);

			} catch (RuntimeException exception) {

				compensationIncomplete = true;

				updateReservationStatus(execution, reservation.getId(), InventoryReservationStatus.RELEASE_PENDING,
						exception.getMessage());
			}
		}

		updateAttemptStatus(execution, compensationIncomplete ? InventoryAttemptStatus.COMPENSATION_REQUIRED
				: InventoryAttemptStatus.COMPENSATED, !compensationIncomplete);
	}

	private InventoryAttempt createOrLoadAttempt(Long userId, String idempotencyKey, String requestHash) {

		InventoryAttempt existing = transactionTemplate.execute(
				status -> attemptRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey).orElse(null));

		if (existing != null) {
			validateRequestHash(existing, requestHash);
			return existing;
		}

		try {
			return transactionTemplate.execute(status -> {

				InventoryAttempt attempt = new InventoryAttempt();

				attempt.setUserId(userId);
				attempt.setIdempotencyKey(idempotencyKey);
				attempt.setRequestHash(requestHash);
				attempt.setStatus(InventoryAttemptStatus.IN_PROGRESS);

				return attemptRepository.saveAndFlush(attempt);
			});

		} catch (DataIntegrityViolationException exception) {

			InventoryAttempt concurrentAttempt = transactionTemplate.execute(status -> attemptRepository
					.findByUserIdAndIdempotencyKey(userId, idempotencyKey).orElseThrow(() -> exception));

			validateRequestHash(concurrentAttempt, requestHash);

			return concurrentAttempt;
		}
	}

	private InventoryReservation getOrCreateReservation(InventoryExecution execution, OrderItemRequest item) {

		return transactionTemplate.execute(status -> {

			InventoryAttempt attempt = attemptRepository.findById(execution.attemptId())
					.orElseThrow(() -> new IllegalStateException("Inventory attempt not found"));

			assertExecutionOwner(attempt, execution);

			List<InventoryReservation> existingReservations = reservationRepository
					.findByInventoryAttemptId(execution.attemptId());

			for (InventoryReservation existing : existingReservations) {

				if (existing.getProductId().equals(item.productId())) {

					if (!existing.getQuantity().equals(item.quantity())) {
						throw new IllegalStateException(
								"Reservation quantity does not match " + "the existing inventory attempt");
					}

					return existing;
				}
			}

			InventoryReservation reservation = new InventoryReservation();

			reservation.setInventoryAttempt(attempt);
			reservation.setProductId(item.productId());
			reservation.setQuantity(item.quantity());

			reservation.setReserveOperationId(operationId(execution.attemptId(), item.productId(), "RESERVE"));

			reservation.setReleaseOperationId(operationId(execution.attemptId(), item.productId(), "RELEASE"));

			reservation.setStatus(InventoryReservationStatus.PENDING);

			return reservationRepository.saveAndFlush(reservation);
		});
	}

	private List<InventoryReservation> getReservations(Long attemptId) {

		return transactionTemplate.execute(status -> reservationRepository.findByInventoryAttemptId(attemptId));
	}

	private void updateReservationStatus(InventoryExecution execution, Long reservationId,
			InventoryReservationStatus newStatus, String error) {

		transactionTemplate.executeWithoutResult(status -> {

			InventoryReservation reservation = reservationRepository.findById(reservationId)
					.orElseThrow(() -> new IllegalStateException("Inventory reservation not found"));

			InventoryAttempt attempt = attemptRepository.findById(execution.attemptId())
					.orElseThrow(() -> new IllegalStateException("Inventory attempt not found"));

			assertExecutionOwner(attempt, execution);

			if (!reservation.getInventoryAttempt().getId().equals(execution.attemptId())) {
				throw new IllegalStateException("Reservation does not belong to this inventory attempt");
			}

			reservation.setStatus(newStatus);
			reservation.setLastError(error);

			reservationRepository.save(reservation);
		});
	}

	private void updateAttemptStatus(InventoryExecution execution, InventoryAttemptStatus newStatus,
			boolean releaseOwnership) {

		transactionTemplate.executeWithoutResult(status -> {

			InventoryAttempt attempt = attemptRepository.findById(execution.attemptId())
					.orElseThrow(() -> new IllegalStateException("Inventory attempt not found"));

			assertExecutionOwner(attempt, execution);

			attempt.setStatus(newStatus);

			if (releaseOwnership) {
				attempt.setExecutionOwner(null);
				attempt.setExecutionStartedAt(null);
			}

			attemptRepository.save(attempt);
		});
	}

	private void assertExecutionOwner(InventoryAttempt attempt, InventoryExecution execution) {

		if (!execution.attemptId().equals(attempt.getId())
				|| !execution.executionOwner().equals(attempt.getExecutionOwner())) {

			throw new IllegalStateException("Inventory execution ownership validation failed");
		}
	}

	private String operationId(Long attemptId, Long productId, String operation) {

		return "inventory-attempt:" + attemptId + ":product:" + productId + ":" + operation;
	}

	private void validateRequestHash(InventoryAttempt attempt, String requestHash) {

		if (!requestHash.equals(attempt.getRequestHash())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Idempotency key was already used " + "for a different inventory request");
		}
	}
}
