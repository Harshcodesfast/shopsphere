
package com.ecommerce.order.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.order.entity.InventoryAttempt;
import com.ecommerce.order.enums.InventoryAttemptStatus;

public interface InventoryAttemptRepository extends JpaRepository<InventoryAttempt, Long> {

	Optional<InventoryAttempt> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("""
			UPDATE InventoryAttempt a
			SET a.executionOwner = :owner,
			    a.executionStartedAt = CURRENT_TIMESTAMP,
			    a.version = a.version + 1
			WHERE a.id = :attemptId
			  AND a.status = :status
			  AND a.executionOwner IS NULL
			""")
	int claimExecution(@Param("attemptId") Long attemptId, @Param("owner") String owner,
			@Param("status") InventoryAttemptStatus status);
}
