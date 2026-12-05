package com.ecommerce.order.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.ecommerce.order.enums.PaymentStatus;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "checkout_sessions", indexes = {
		@Index(name = "idx_checkout_user", columnList = "user_id") }, uniqueConstraints = {
				@UniqueConstraint(name = "uk_checkout_razorpay_payment", columnNames = "razorpay_payment_id"),
				@UniqueConstraint(name = "uk_checkout_order", columnNames = "order_id") })
@Getter
@Setter
@NoArgsConstructor
public class CheckoutSession {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;
	
	@Column(name = "refund_receipt", unique = true, length = 40)
	private String refundReceipt;

	@Column(name = "razorpay_order_id", nullable = false, unique = true)
	private String razorpayOrderId;

	@Column(name = "razorpay_payment_id", unique = true)
	private String razorpayPaymentId;
	
	@Column(name = "razorpay_refund_id", unique = true)
	private String razorpayRefundId;

	@Column(name = "order_id", unique = true)
	private Long orderId;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal totalAmount;

	@Column(nullable = false, length = 3)
	private String currency;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PaymentStatus paymentStatus = PaymentStatus.PENDING;

	@Column(nullable = false)
	private LocalDateTime createdAt;

	@OneToMany(mappedBy = "checkoutSession", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<CheckoutSessionItem> items = new ArrayList<>();

	@PrePersist
	protected void onCreate() {
		createdAt = LocalDateTime.now();
	}

	public void addItem(CheckoutSessionItem item) {
		items.add(item);
		item.setCheckoutSession(this);
	}
	
	public String getOrCreateRefundReceipt() {
	    if (refundReceipt == null || refundReceipt.isBlank()) {
	        refundReceipt = "rf_" + razorpayOrderId;
	    }

	    return refundReceipt;
	}
}