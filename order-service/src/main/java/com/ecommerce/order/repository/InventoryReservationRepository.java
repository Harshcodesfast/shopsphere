
package com.ecommerce.order.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ecommerce.order.entity.InventoryReservation;
import com.ecommerce.order.enums.InventoryReservationStatus;

public interface InventoryReservationRepository
        extends JpaRepository<InventoryReservation, Long> {

    List<InventoryReservation> findByInventoryAttemptId(Long attemptId);

    List<InventoryReservation> findByStatus(
            InventoryReservationStatus status);
}
