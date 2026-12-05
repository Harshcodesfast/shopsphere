package com.ecommerce.product.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.product.entity.ImageCleanupTask;
import com.ecommerce.product.entity.ImageCleanupTask.Status;
import com.ecommerce.product.repository.ImageCleanupTaskRepository;
import com.ecommerce.product.service.ImageCleanupTaskService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ImageCleanupTaskServiceImpl implements ImageCleanupTaskService {

    private static final int MAX_RETRIES = 5;
    private static final int BATCH_SIZE = 50;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(5);

    private final ImageCleanupTaskRepository repository;

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void scheduleDeletion(String imageKey) {
        ImageCleanupTask task = new ImageCleanupTask();
        task.setImageKey(imageKey);
        task.setStatus(Status.PENDING);
        task.setRetryCount(0);
        task.setNextAttemptAt(Instant.now());

        repository.save(task);
    }

    @Override
    @Transactional
    public List<ImageCleanupTask> claimTasks() {
        Instant now = Instant.now();

        List<ImageCleanupTask> tasks = repository.findTasksToClaim(now);

        for (ImageCleanupTask task : tasks) {
            task.setStatus(Status.PROCESSING);
            task.setLockedUntil(now.plus(LOCK_DURATION));
        }

        // Transaction commits before this method returns to the worker.
        return tasks;
    }

    @Override
    @Transactional
    public void markCompleted(Long taskId) {
        ImageCleanupTask task = findTask(taskId);

        task.setStatus(Status.COMPLETED);
        task.setLastError(null);
        task.setLockedUntil(null);
    }

    @Override
    @Transactional
    public void recordFailure(Long taskId, String error) {
        ImageCleanupTask task = findTask(taskId);

        int retries = task.getRetryCount() + 1;

        task.setRetryCount(retries);
        task.setLastError(truncate(
                error == null ? "Unknown storage error" : error
        ));
        task.setLockedUntil(null);

        if (retries >= MAX_RETRIES) {
            task.setStatus(Status.FAILED);
            return;
        }

        long delayMinutes = Math.min(
                1L << (retries - 1),
                60L
        );

        task.setNextAttemptAt(
                Instant.now().plus(Duration.ofMinutes(delayMinutes))
        );

        task.setStatus(Status.PENDING);
    }

    private ImageCleanupTask findTask(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalStateException(
                        "Image cleanup task not found: " + id
                ));
    }

    private String truncate(String value) {
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }
}