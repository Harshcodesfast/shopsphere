
package com.ecommerce.order.entity;

import java.time.LocalDateTime;

import com.ecommerce.order.enums.InventoryAttemptStatus;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "inventory_attempts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_inventory_attempt_user_idempotency",
            columnNames = {"user_id", "idempotency_key"}
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "idempotency_key", nullable = false)
    private String idempotencyKey;
    
    @Column(name = "execution_owner")
    private String executionOwner;

    @Column(name = "execution_started_at")
    private LocalDateTime executionStartedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InventoryAttemptStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Version
    private Long version;
    
    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;

        if (status == null) {
            status = InventoryAttemptStatus.IN_PROGRESS;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
