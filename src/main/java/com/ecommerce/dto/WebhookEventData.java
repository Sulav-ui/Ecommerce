package com.ecommerce.dto;

public record WebhookEventData(

        Long id,

        String gatewayEventId,

        String eventType,

        String gatewayObjectId,

        int processingAttempts

) {
}