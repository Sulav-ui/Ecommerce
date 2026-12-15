package com.ecommerce.event;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

public record CustomerNotificationEvent(

        Long customerId,

        String title,

        String message,

        NotificationType notificationType,

        NotificationPriority priority,

        String eventKey

) {
}