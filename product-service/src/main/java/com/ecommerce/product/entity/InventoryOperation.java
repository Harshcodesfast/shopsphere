package com.ecommerce.product.entity;

import java.time.LocalDateTime;

import com.ecommerce.product.enums.InventoryOperationType;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "inventory_operations",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_inventory_operation_id",
            columnNames = "operation_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_inventory_product",
            columnList = "product_id"
        )
    }
)
@Getter
@NoArgsConstructor
public class InventoryOperation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "operation_id", nullable = false, length = 200)
    private String operationId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private Integer quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InventoryOperationType operationType;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    public InventoryOperation(
            String operationId,
            Long productId,
            Integer quantity,
            InventoryOperationType operationType) {

        this.operationId = operationId;
        this.productId = productId;
        this.quantity = quantity;
        this.operationType = operationType;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}