package com.ecommerce.product.service.impl;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.product.service.ImageCleanupTaskService;
import com.ecommerce.product.service.ImageStorageService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class ImageCleanupWorker {

    private final ImageCleanupTaskService cleanupTaskService;
    private final ImageStorageService imageStorageService;

    @Scheduled(fixedDelay = 60000)
    public void processCleanupTasks() {

        var tasks = cleanupTaskService.claimTasks();

        for (var task : tasks) {
            try {
                imageStorageService.deleteImage(task.getImageKey());

                cleanupTaskService.markCompleted(task.getId());

                log.info("Image cleanup successful: {}", task.getImageKey());

            } catch (Exception ex) {
                log.error("Image cleanup failed: {}", task.getImageKey(), ex);

                cleanupTaskService.recordFailure(
                        task.getId(),
                        ex.getMessage()
                );
            }
        }
    }
}