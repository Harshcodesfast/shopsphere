
package com.ecommerce.order.entity;

import java.time.LocalDateTime;

import com.ecommerce.order.enums.InventoryReservationStatus;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "inventory_reservations",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_attempt_product",
            columnNames = {"inventory_attempt_id", "product_id"}
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventory_attempt_id", nullable = false)
    private InventoryAttempt inventoryAttempt;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "reserve_operation_id", nullable = false, unique = true)
    private String reserveOperationId;

    @Column(name = "release_operation_id", nullable = false, unique = true)
    private String releaseOperationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InventoryReservationStatus status;

    @Column(length = 1000)
    private String lastError;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;

        if (status == null) {
            status = InventoryReservationStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
