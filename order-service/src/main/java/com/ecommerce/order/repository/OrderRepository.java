package com.ecommerce.order.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;

import com.ecommerce.order.entity.Order;
import com.ecommerce.order.enums.OrderStatus;

import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<Order, Long> {

    // Customer orders
    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatus(
            Long userId,
            OrderStatus status,
            Pageable pageable
    );

    boolean existsByIdAndUserId(Long id, Long userId);

    // Admin filtering
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    // Customer cancellation with pessimistic locking
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o FROM Order o
        WHERE o.id = :orderId
          AND o.userId = :userId
    """)
    Optional<Order> findByIdAndUserIdForUpdate(
            @Param("orderId") Long orderId,
            @Param("userId") Long userId
    );

    // Admin status updates with pessimistic locking
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT o FROM Order o
        WHERE o.id = :orderId
    """)
    Optional<Order> findByIdForUpdate(
            @Param("orderId") Long orderId
    );

    // Idempotency
    Optional<Order> findByUserIdAndIdempotencyKey(
            Long userId,
            String idempotencyKey
    );

    // Admin date-range filtering
    Page<Order> findByCreatedAtBetween(
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    // Admin combined search
    @Query("""
        SELECT o FROM Order o
        WHERE (:userId IS NULL OR o.userId = :userId)
          AND (:status IS NULL OR o.status = :status)
          AND (:startDate IS NULL OR o.createdAt >= :startDate)
          AND (:endDate IS NULL OR o.createdAt <= :endDate)
    """)
    Page<Order> searchOrders(
            @Param("userId") Long userId,
            @Param("status") OrderStatus status,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            Pageable pageable
    );
}
