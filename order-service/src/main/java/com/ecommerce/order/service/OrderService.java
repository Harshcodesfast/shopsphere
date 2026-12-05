package com.ecommerce.order.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderStatusHistoryResponse;
import com.ecommerce.order.entity.CheckoutSessionItem;
import com.ecommerce.order.enums.OrderStatus;

public interface OrderService {

	OrderResponse createOrder(OrderRequest request, Long userId, String accessToken, String idempotencyKey);

	Page<OrderResponse> getOrdersByUserId(Long userId, Pageable pageable);

	OrderResponse getOrderById(Long orderId, Long userId);

	Page<OrderResponse> getOrdersByStatus(Long userId, OrderStatus status, Pageable pageable);
	
	List<OrderStatusHistoryResponse> getOrderStatusHistory(
	        Long orderId,
	        Long userId
	);
	

	Page<OrderResponse> getOrdersByDateRange(
			LocalDateTime startDate,
	        LocalDateTime endDate,
	        Pageable pageable
	);
	
	Page<OrderResponse> searchOrders(
	        Long userId,
	        OrderStatus status,
	        LocalDateTime startDate,
	        LocalDateTime endDate,
	        Pageable pageable
	);

	void updateOrderStatus(
	        Long orderId,
	        OrderStatus newStatus,
	        String accessToken,
	        Long adminUserId
	);

	OrderResponse getOrderByIdempotencyKey(OrderRequest request, Long userId, String idempotencyKey);

	void cancelOrder(Long orderId, Long userId, String accessToken);
	
	Page<OrderResponse> getAllOrders(Pageable pageable);

	Page<OrderResponse> getAllOrdersByStatus(
	        OrderStatus status,
	        Pageable pageable
	);
	
	OrderResponse createPaidOrder(
		    OrderRequest request,
		    Long userId,
		    String accessToken,
		    String idempotencyKey,
		    List<CheckoutSessionItem> checkoutItems
		);
	
	List<OrderStatusHistoryResponse> getOrderStatusHistoryForAdmin(Long orderId);
}