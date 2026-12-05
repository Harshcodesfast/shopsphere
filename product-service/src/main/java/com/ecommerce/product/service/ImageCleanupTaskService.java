
package com.ecommerce.product.service;

import java.util.List;

import com.ecommerce.product.entity.ImageCleanupTask;

public interface ImageCleanupTaskService {

	void scheduleDeletion(String imageKey);

	void markCompleted(Long taskId);

	void recordFailure(Long taskId, String error);

	List<ImageCleanupTask> claimTasks();
}
