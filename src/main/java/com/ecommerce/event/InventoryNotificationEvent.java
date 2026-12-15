package com.ecommerce.event;

import com.ecommerce.enums.NotificationType;

public record InventoryNotificationEvent(

        Long productId,

        String productName,

        String sku,

        int availableQuantity,

        int lowStockThreshold,

        NotificationType notificationType,

        String eventKey

) {
}