
package com.ecommerce.product.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.product.entity.ImageCleanupTask;

public interface ImageCleanupTaskRepository
        extends JpaRepository<ImageCleanupTask, Long> {

    @Query(value = """
            SELECT *
            FROM image_cleanup_tasks
            WHERE
                (status = 'PENDING' AND next_attempt_at <= :now)
                OR
                (status = 'PROCESSING' AND locked_until <= :now)
            ORDER BY created_at ASC
            LIMIT 50
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<ImageCleanupTask> findTasksToClaim(
            @Param("now") Instant now);
}
