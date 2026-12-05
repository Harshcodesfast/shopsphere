
package com.ecommerce.product.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ecommerce.product.entity.ImageCleanupTask;
import com.ecommerce.product.entity.ImageCleanupTask.Status;
import com.ecommerce.product.repository.ImageCleanupTaskRepository;

import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ImageCleanupTaskServiceImplTest {

    @Mock
    private ImageCleanupTaskRepository repository;

    @InjectMocks
    private ImageCleanupTaskServiceImpl cleanupService;

    private ImageCleanupTask task;

    @BeforeEach
    void setUp() {
        task = new ImageCleanupTask();
        ReflectionTestUtils.setField(task, "id", 1L);
        task.setImageKey("test-image.png");
        task.setStatus(Status.PENDING);
        task.setRetryCount(0);
    }

    @Test
    void scheduleDeletion_shouldSavePendingTask() {
        cleanupService.scheduleDeletion("test-image.png");

        verify(repository).save(argThat(saved ->
            saved.getImageKey().equals("test-image.png")
                && saved.getStatus() == Status.PENDING
                && saved.getRetryCount() == 0
                && saved.getNextAttemptAt() != null
        ));
    }

    @Test
    void claimTasks_shouldMarkTasksAsProcessingAndSetLock() {
        when(repository.findTasksToClaim(any(Instant.class)))
            .thenReturn(List.of(task));

        Instant before = Instant.now();

        List<ImageCleanupTask> result = cleanupService.claimTasks();

        Instant after = Instant.now();

        assertEquals(1, result.size());
        assertEquals(Status.PROCESSING, task.getStatus());
        assertNotNull(task.getLockedUntil());

        assertFalse(task.getLockedUntil().isBefore(
            before.plusSeconds(300)
        ));
        assertFalse(task.getLockedUntil().isAfter(
            after.plusSeconds(300)
        ));

        verify(repository).findTasksToClaim(any(Instant.class));
    }

    @Test
    void markCompleted_shouldUpdateTaskStatus() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        cleanupService.markCompleted(1L);

        assertEquals(Status.COMPLETED, task.getStatus());
        assertNull(task.getLastError());
        assertNull(task.getLockedUntil());
    }

    @Test
    void recordFailure_shouldScheduleRetryWithExponentialBackoff() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        Instant before = Instant.now();

        cleanupService.recordFailure(1L, "S3 unavailable");

        Instant after = Instant.now();

        assertEquals(1, task.getRetryCount());
        assertEquals(Status.PENDING, task.getStatus());
        assertEquals("S3 unavailable", task.getLastError());
        assertNull(task.getLockedUntil());

        assertFalse(task.getNextAttemptAt().isBefore(
            before.plusSeconds(60)
        ));
        assertFalse(task.getNextAttemptAt().isAfter(
            after.plusSeconds(60)
        ));
    }

    @Test
    void recordFailure_afterFifthAttempt_shouldMarkTaskFailed() {
        task.setRetryCount(4);

        when(repository.findById(1L)).thenReturn(Optional.of(task));

        cleanupService.recordFailure(1L, "Permanent S3 failure");

        assertEquals(5, task.getRetryCount());
        assertEquals(Status.FAILED, task.getStatus());
        assertNull(task.getLockedUntil());
    }

    @Test
    void recordFailure_withLongError_shouldTruncateError() {
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        String longError = "x".repeat(1500);

        cleanupService.recordFailure(1L, longError);

        assertEquals(1000, task.getLastError().length());
    }

    @Test
    void markCompleted_whenTaskDoesNotExist_shouldThrowException() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
            IllegalStateException.class,
            () -> cleanupService.markCompleted(99L)
        );
    }
}
