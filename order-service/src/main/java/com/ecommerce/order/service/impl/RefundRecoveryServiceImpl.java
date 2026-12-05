
package com.ecommerce.order.service.impl;

import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.order.entity.CheckoutSession;
import com.ecommerce.order.enums.PaymentStatus;
import com.ecommerce.order.repository.CheckoutSessionRepository;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.order.service.RefundRecoveryService;
import com.razorpay.RazorpayException;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefundRecoveryServiceImpl implements RefundRecoveryService {

    private final CheckoutSessionRepository checkoutSessionRepository;
    private final OrderRepository orderRepository;
    private final PaymentService paymentService;

    @Override
    @Transactional
    public void recoverRefund(Long checkoutSessionId) {

        CheckoutSession session = checkoutSessionRepository
                .findByIdForUpdate(checkoutSessionId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Checkout session not found"));

        if (session.getPaymentStatus() != PaymentStatus.REFUND_PENDING) {
            return;
        }

        try {
            JSONObject refund;

            if (session.getRazorpayRefundId() != null) {
                refund = paymentService.fetchRefund(
                        session.getRazorpayRefundId()
                );
            } else {
                refund = paymentService.refundPayment(
                        session.getRazorpayPaymentId(),
                        session.getOrCreateRefundReceipt()
                );
            }

            if (refund.has("id")) {
                session.setRazorpayRefundId(refund.getString("id"));
            }

            String status = refund.optString("status", "pending");

            if ("processed".equalsIgnoreCase(status)) {
                session.setPaymentStatus(PaymentStatus.REFUNDED);
            }

            checkoutSessionRepository.save(session);

            if (session.getOrderId() != null) {
                orderRepository.findById(session.getOrderId())
                        .ifPresent(order -> {
                            order.setPaymentStatus(session.getPaymentStatus());
                            orderRepository.save(order);
                        });
            }

        } catch (RazorpayException exception) {
            // Keep REFUND_PENDING. The next recovery uses the same key.
            checkoutSessionRepository.save(session);
        }
    }
}
