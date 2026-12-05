
package com.ecommerce.order.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import com.ecommerce.order.enums.PaymentStatus;

import com.ecommerce.order.entity.CheckoutSession;

import jakarta.persistence.LockModeType;

public interface CheckoutSessionRepository
        extends JpaRepository<CheckoutSession, Long> {
	
	

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT cs FROM CheckoutSession cs
        WHERE cs.razorpayOrderId = :razorpayOrderId
          AND cs.userId = :userId
    """)
    Optional<CheckoutSession> findByRazorpayOrderIdAndUserIdForUpdate(
            @Param("razorpayOrderId") String razorpayOrderId,
            @Param("userId") Long userId
    );
    
    
    List<CheckoutSession> findTop50ByPaymentStatusOrderByCreatedAtAsc(
            PaymentStatus paymentStatus
    );
    
    boolean existsByRazorpayPaymentId(String razorpayPaymentId);
    
    Optional<CheckoutSession> findByOrderId(Long orderId);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT cs FROM CheckoutSession cs WHERE cs.id = :id")
    Optional<CheckoutSession> findByIdForUpdate(@Param("id") Long id);
}
