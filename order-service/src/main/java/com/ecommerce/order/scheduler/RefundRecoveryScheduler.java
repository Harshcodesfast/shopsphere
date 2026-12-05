
package com.ecommerce.order.scheduler;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.order.entity.CheckoutSession;
import com.ecommerce.order.enums.PaymentStatus;
import com.ecommerce.order.repository.CheckoutSessionRepository;
import com.ecommerce.order.service.RefundRecoveryService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RefundRecoveryScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(RefundRecoveryScheduler.class);

    private final CheckoutSessionRepository checkoutSessionRepository;
    private final RefundRecoveryService refundRecoveryService;

    @Scheduled(
        fixedDelayString = "${app.refund-recovery.interval:300000}"
    )
    public void recoverPendingRefunds() {

        List<CheckoutSession> pendingSessions =
                checkoutSessionRepository
                        .findTop50ByPaymentStatusOrderByCreatedAtAsc(
                                PaymentStatus.REFUND_PENDING
                        );

        if (pendingSessions.isEmpty()) {
            return;
        }

        log.info("Found {} pending refunds to recover",
                pendingSessions.size());

        for (CheckoutSession session : pendingSessions) {
            try {
                refundRecoveryService.recoverRefund(session.getId());

            } catch (Exception exception) {
                log.error(
                        "Refund recovery failed for checkout session ID: {}",
                        session.getId(),
                        exception
                );
            }
        }
    }
}
