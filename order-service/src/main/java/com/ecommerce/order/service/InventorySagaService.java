
package com.ecommerce.order.service;

import java.util.List;

import com.ecommerce.order.dto.InventoryExecution;
import com.ecommerce.order.dto.request.OrderItemRequest;

public interface InventorySagaService {

    InventoryExecution reserveInventory(
            Long userId,
            String idempotencyKey,
            List<OrderItemRequest> items,
            String accessToken);

    void markOrderCreated(InventoryExecution execution);

    void compensateInventory(
            InventoryExecution execution,
            String accessToken);
}
