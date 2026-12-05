package com.ecommerce.product.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ecommerce.product.entity.InventoryOperation;

public interface InventoryOperationRepository
        extends JpaRepository<InventoryOperation, Long> {

    Optional<InventoryOperation> findByOperationId(String operationId);
}