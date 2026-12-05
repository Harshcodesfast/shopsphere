
package com.ecommerce.product.service.impl;

import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ecommerce.product.entity.ImageCleanupTask;
import com.ecommerce.product.service.ImageCleanupTaskService;
import com.ecommerce.product.service.ImageStorageService;

@ExtendWith(MockitoExtension.class)
class ImageCleanupWorkerTest {

    @Mock
    private ImageCleanupTaskService cleanupTaskService;

    @Mock
    private ImageStorageService imageStorageService;

    @InjectMocks
    private ImageCleanupWorker worker;

    private ImageCleanupTask createTask(Long id, String imageKey) {
        ImageCleanupTask task = new ImageCleanupTask();
        task.setId(id);
        task.setImageKey(imageKey);
        return task;
    }

    @Test
    void processCleanupTasks_shouldDeleteImagesAndMarkCompleted() {
        ImageCleanupTask task = createTask(1L, "image-1.png");

        when(cleanupTaskService.claimTasks())
            .thenReturn(List.of(task));

        worker.processCleanupTasks();

        verify(imageStorageService).deleteImage("image-1.png");
        verify(cleanupTaskService).markCompleted(1L);
        verify(cleanupTaskService, never())
            .recordFailure(anyLong(), anyString());
    }

    @Test
    void processCleanupTasks_whenDeletionFails_shouldRecordFailure() {
        ImageCleanupTask task = createTask(1L, "image-1.png");

        when(cleanupTaskService.claimTasks())
            .thenReturn(List.of(task));

        doThrow(new RuntimeException("S3 unavailable"))
            .when(imageStorageService).deleteImage("image-1.png");

        worker.processCleanupTasks();

        verify(cleanupTaskService)
            .recordFailure(1L, "S3 unavailable");

        verify(cleanupTaskService, never()).markCompleted(1L);
    }

    @Test
    void processCleanupTasks_whenOneDeletionFails_shouldContinueWithNextTask() {
        ImageCleanupTask first = createTask(1L, "image-1.png");
        ImageCleanupTask second = createTask(2L, "image-2.png");

        when(cleanupTaskService.claimTasks())
            .thenReturn(List.of(first, second));

        doThrow(new RuntimeException("S3 unavailable"))
            .when(imageStorageService).deleteImage("image-1.png");

        worker.processCleanupTasks();

        verify(cleanupTaskService)
            .recordFailure(1L, "S3 unavailable");

        verify(imageStorageService).deleteImage("image-2.png");
        verify(cleanupTaskService).markCompleted(2L);
    }

    @Test
    void processCleanupTasks_whenNoTasks_shouldDoNothing() {
        when(cleanupTaskService.claimTasks())
            .thenReturn(List.of());

        worker.processCleanupTasks();

        verifyNoInteractions(imageStorageService);
        verify(cleanupTaskService, never()).markCompleted(anyLong());
        verify(cleanupTaskService, never())
            .recordFailure(anyLong(), anyString());
    }
}
