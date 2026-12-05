
package com.ecommerce.order.service.impl;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.order.dto.request.OrderItemRequest;
import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.request.VerifyPaymentRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.entity.CheckoutSession;
import com.ecommerce.order.enums.PaymentStatus;
import com.ecommerce.order.exception.InvalidOrderStateException;
import com.ecommerce.order.exception.PaymentRecoveryException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.repository.CheckoutSessionRepository;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.order.service.PaymentVerificationService;

import com.razorpay.RazorpayException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentVerificationServiceImpl implements PaymentVerificationService {

	private final PaymentService paymentService;
	private final OrderService orderService;
	private final PaymentOrderWorker paymentOrderWorker;
	private final CheckoutSessionRepository checkoutSessionRepository;

	@Override
	@Transactional(noRollbackFor = PaymentRecoveryException.class)
	public OrderResponse verifyPayment(VerifyPaymentRequest request, Long userId, String accessToken) {

		// 1. Find and lock checkout session
		CheckoutSession session = checkoutSessionRepository
				.findByRazorpayOrderIdAndUserIdForUpdate(request.razorpayOrderId(), userId)
				.orElseThrow(() -> new ResourceNotFoundException("Checkout session not found"));

		// 2. Handle repeated verification
		if (session.getPaymentStatus() == PaymentStatus.SUCCESS) {

			if (!request.razorpayPaymentId().equals(session.getRazorpayPaymentId())) {
				throw new InvalidOrderStateException("Payment ID does not match completed checkout");
			}

			if (session.getOrderId() == null) {
				throw new IllegalStateException("Completed checkout has no associated order");
			}

			return orderService.getOrderById(session.getOrderId(), userId);
		}

		// 3. Do not retry an existing refund automatically
		if (session.getPaymentStatus() == PaymentStatus.REFUND_PENDING
				|| session.getPaymentStatus() == PaymentStatus.REFUNDED) {

			throw new PaymentRecoveryException(
					"Order creation previously failed. Refund status: " + session.getPaymentStatus());
		}

		if (session.getPaymentStatus() == PaymentStatus.FAILED) {
			throw new InvalidOrderStateException("This checkout session has failed");
		}

		// 4. Verify Razorpay signature
		boolean signatureValid = paymentService.verifyPaymentSignature(request.razorpayOrderId(),
				request.razorpayPaymentId(), request.razorpaySignature());

		if (!signatureValid) {
			throw new InvalidOrderStateException("Invalid Razorpay payment signature");
		}

		// 5. Prevent payment ID reuse
		if (checkoutSessionRepository.existsByRazorpayPaymentId(request.razorpayPaymentId())) {

			throw new InvalidOrderStateException("This Razorpay payment has already been used");
		}

		try {
			// 6. Fetch payment directly from Razorpay
			JSONObject payment = paymentService.fetchPayment(request.razorpayPaymentId());

			String paymentOrderId = payment.getString("order_id");
			String paymentStatus = payment.getString("status");
			String currency = payment.getString("currency");
			long paymentAmount = payment.getLong("amount");

			long expectedAmount = session.getTotalAmount().movePointRight(2).longValueExact();

			// 7. Validate payment details
			if (!request.razorpayOrderId().equals(paymentOrderId)) {
				throw new InvalidOrderStateException("Payment does not belong to this checkout");
			}

			if (!"captured".equalsIgnoreCase(paymentStatus)) {
				throw new InvalidOrderStateException("Payment has not been captured");
			}

			if (paymentAmount != expectedAmount) {
				throw new InvalidOrderStateException("Payment amount does not match checkout amount");
			}

			if (!session.getCurrency().equalsIgnoreCase(currency)) {
				throw new InvalidOrderStateException("Payment currency does not match checkout currency");
			}

			// 8. Check checkout expiry (15 minutes)
			boolean checkoutExpired = Duration.between(session.getCreatedAt(), LocalDateTime.now())
					.compareTo(Duration.ofMinutes(15)) > 0;

			if (checkoutExpired) {

				session.setRazorpayPaymentId(request.razorpayPaymentId());

				try {
					JSONObject refund = paymentService.refundPayment(request.razorpayPaymentId(),
							session.getOrCreateRefundReceipt());

					String refundStatus = refund.optString("status", "pending");

					if (refund.has("id")) {
						session.setRazorpayRefundId(refund.getString("id"));
					}

					session.setPaymentStatus("processed".equalsIgnoreCase(refundStatus) ? PaymentStatus.REFUNDED
							: PaymentStatus.REFUND_PENDING);

				} catch (RazorpayException | RuntimeException exception) {
					session.setPaymentStatus(PaymentStatus.REFUND_PENDING);
				}

				checkoutSessionRepository.saveAndFlush(session);

				throw new PaymentRecoveryException("Checkout expired. Your payment was captured and a refund "
						+ "has been initiated. Refund status: " + session.getPaymentStatus());
			}

			// 8. Build order request from saved checkout snapshots
			List<OrderItemRequest> items = session.getItems().stream()
					.map(item -> new OrderItemRequest(item.getProductId(), item.getQuantity())).toList();

			OrderRequest orderRequest = new OrderRequest(items);

			String idempotencyKey = "razorpay_" + request.razorpayOrderId();

			// 9. Create order in an independent transaction
			OrderResponse orderResponse;

			try {
				orderResponse = paymentOrderWorker.createPaidOrder(orderRequest, userId, accessToken, idempotencyKey,
						session.getItems());

			} catch (RuntimeException orderException) {

				// Order transaction has failed.
				// Preserve payment information and initiate recovery.
				session.setRazorpayPaymentId(request.razorpayPaymentId());

				try {
					JSONObject refund = paymentService.refundPayment(request.razorpayPaymentId(),
							session.getRefundReceipt());

					String refundStatus = refund.optString("status", "pending");

					if (refund.has("id")) {
						session.setRazorpayRefundId(refund.getString("id"));
					}

					if ("processed".equalsIgnoreCase(refundStatus)) {
						session.setPaymentStatus(PaymentStatus.REFUNDED);
					} else {
						session.setPaymentStatus(PaymentStatus.REFUND_PENDING);
					}

				} catch (RazorpayException | RuntimeException refundException) {

					// Refund outcome is uncertain.
					// Do not automatically submit another refund.
					session.setPaymentStatus(PaymentStatus.REFUND_PENDING);
				}

				checkoutSessionRepository.saveAndFlush(session);

				throw new PaymentRecoveryException("Payment was captured, but order creation failed. "
						+ "Refund status: " + session.getPaymentStatus() + ". Please contact support if the refund "
						+ "is not received.", orderException);
			}

			// 10. Order created successfully
			session.setOrderId(orderResponse.id());
			session.setRazorpayPaymentId(request.razorpayPaymentId());
			session.setPaymentStatus(PaymentStatus.SUCCESS);

			checkoutSessionRepository.save(session);

			return orderResponse;

		} catch (RazorpayException exception) {
			throw new IllegalStateException("Unable to retrieve Razorpay payment details", exception);
		}
	}
}
