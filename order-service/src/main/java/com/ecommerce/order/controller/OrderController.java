
package com.ecommerce.order.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.order.dto.request.CreatePaymentRequest;
import com.ecommerce.order.dto.response.CreatePaymentResponse;
import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.request.UpdateOrderStatusRequest;
import com.ecommerce.order.dto.request.VerifyPaymentRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderStatusHistoryResponse;
import com.ecommerce.order.enums.OrderStatus;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.order.service.PaymentVerificationService;
import com.ecommerce.order.service.CheckoutService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@EnableMethodSecurity
public class OrderController {

	private final OrderService orderService;
	private final CheckoutService checkoutService;
	private final PaymentVerificationService paymentVerificationService;

	@PostMapping
	public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody OrderRequest request,
			@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") String idempotencyKey) {

		Long userId = Long.valueOf(jwt.getSubject());

		String accessToken = jwt.getTokenValue();

		try {
			return ResponseEntity.status(HttpStatus.CREATED)
					.body(orderService.createOrder(request, userId, accessToken, idempotencyKey));

		} catch (DataIntegrityViolationException exception) {

		    if (isIdempotencyConflict(exception)) {
		        return ResponseEntity.ok(
		            orderService.getOrderByIdempotencyKey(
		                request, userId, idempotencyKey
		            )
		        );
		    }

		    throw exception;
		}
	}

	@GetMapping
	public ResponseEntity<Page<OrderResponse>> getMyOrders(@AuthenticationPrincipal Jwt jwt,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		Long userId = Long.valueOf(jwt.getSubject());

		Page<OrderResponse> orders = orderService.getOrdersByUserId(userId, pageable);

		return ResponseEntity.ok(orders);
	}

	@GetMapping("/{id}")
	public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {

		Long userId = Long.valueOf(jwt.getSubject());

		OrderResponse response = orderService.getOrderById(id, userId);

		return ResponseEntity.ok(response);
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<Page<OrderResponse>> getOrdersByStatus(@PathVariable OrderStatus status,
			@AuthenticationPrincipal Jwt jwt,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		Long userId = Long.valueOf(jwt.getSubject());

		return ResponseEntity.ok(orderService.getOrdersByStatus(userId, status, pageable));
	}

	@PatchMapping("/{id}/cancel")
	public ResponseEntity<Void> cancelOrder(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {

		Long userId = Long.valueOf(jwt.getSubject());

		String accessToken = jwt.getTokenValue();

		orderService.cancelOrder(id, userId, accessToken);

		return ResponseEntity.noContent().build();
	}

	@PatchMapping("/{id}/status")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Void> updateOrderStatus(@PathVariable Long id,
			@Valid @RequestBody UpdateOrderStatusRequest request, @AuthenticationPrincipal Jwt jwt) {

		orderService.updateOrderStatus(id, request.status(), jwt.getTokenValue(), Long.valueOf(jwt.getSubject()));

		return ResponseEntity.noContent().build();
	}

	@GetMapping("/admin")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Page<OrderResponse>> getAllOrders(
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		return ResponseEntity.ok(orderService.getAllOrders(pageable));
	}

	@GetMapping("/admin/status/{status}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Page<OrderResponse>> getAllOrdersByStatus(@PathVariable OrderStatus status,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		return ResponseEntity.ok(orderService.getAllOrdersByStatus(status, pageable));
	}

	@GetMapping("/admin/customer/{userId}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Page<OrderResponse>> getOrdersByCustomerId(@PathVariable Long userId,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		return ResponseEntity.ok(orderService.getOrdersByUserId(userId, pageable));
	}

	@GetMapping("/admin/date-range")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Page<OrderResponse>> getOrdersByDateRange(
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,

			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		return ResponseEntity.ok(orderService.getOrdersByDateRange(startDate, endDate, pageable));
	}

	@GetMapping("/admin/search")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Page<OrderResponse>> searchOrders(@RequestParam(required = false) Long userId,
			@RequestParam(required = false) OrderStatus status,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,

			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,

			@PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

		return ResponseEntity.ok(orderService.searchOrders(userId, status, startDate, endDate, pageable));
	}

	@GetMapping("/admin/{id}/history")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<List<OrderStatusHistoryResponse>> getAdminOrderStatusHistory(@PathVariable Long id) {

		return ResponseEntity.ok(orderService.getOrderStatusHistoryForAdmin(id));
	}

	@GetMapping("/{id}/history")
	public ResponseEntity<List<OrderStatusHistoryResponse>> getOrderStatusHistory(@PathVariable Long id,
			@AuthenticationPrincipal Jwt jwt) {

		Long userId = Long.valueOf(jwt.getSubject());

		return ResponseEntity.ok(orderService.getOrderStatusHistory(id, userId));
	}

	@PostMapping("/checkout")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CreatePaymentResponse> createCheckout(@Valid @RequestBody CreatePaymentRequest request,
			@AuthenticationPrincipal Jwt jwt) {

		Long userId = Long.valueOf(jwt.getSubject());
		String accessToken = jwt.getTokenValue();

		CreatePaymentResponse response = checkoutService.createCheckout(request, userId, accessToken);

		return ResponseEntity.ok(response);
	}
	
	@PostMapping("/payment/verify")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<OrderResponse> verifyPayment(
	        @Valid @RequestBody VerifyPaymentRequest request,
	        @AuthenticationPrincipal Jwt jwt) {

	    Long userId = Long.valueOf(jwt.getSubject());
	    String accessToken = jwt.getTokenValue();

	    OrderResponse response = paymentVerificationService.verifyPayment(
	            request,
	            userId,
	            accessToken
	    );

	    return ResponseEntity.ok(response);
	}
	private boolean isIdempotencyConflict(
	        DataIntegrityViolationException exception) {

	    Throwable cause = exception;

	    while (cause != null) {
	        String message = cause.getMessage();

	        if (message != null &&
	                message.contains("uk_order_user_idempotency")) {
	            return true;
	        }

	        cause = cause.getCause();
	    }

	    return false;
	}
	

}
