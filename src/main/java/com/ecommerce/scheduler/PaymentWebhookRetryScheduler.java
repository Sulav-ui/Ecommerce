package com.ecommerce.scheduler;

import java.util.LinkedHashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.service.PaymentGatewayService;
import com.ecommerce.service.StripeWebhookService;
import com.ecommerce.service.WebhookTransactionService;

@Component
public class PaymentWebhookRetryScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    PaymentWebhookRetryScheduler.class
            );

    private final PaymentGatewayService paymentGatewayService;

    private final StripeWebhookService stripeWebhookService;

    private final WebhookTransactionService webhookTransactionService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentWebhookRetryScheduler(

            PaymentGatewayService paymentGatewayService,

            StripeWebhookService stripeWebhookService,

            WebhookTransactionService webhookTransactionService) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.stripeWebhookService =
                stripeWebhookService;

        this.webhookTransactionService =
                webhookTransactionService;
    }


    // ==========================================
    // 2. RECOVER STUCK WEBHOOK EVENTS
    // ==========================================

    private void recoverStuckEvents() {

        for (Long eventId :
                webhookTransactionService
                        .getStuckProcessingEventIds()) {

            try {

                boolean recovered =
                        webhookTransactionService
                                .recoverStuckEvent(eventId);

                if (recovered) {

                    logger.info(
                            "Recovered stuck webhook event ID: {}",
                            eventId
                    );
                }

            } catch (Exception exception) {

                logger.warn(
                        "Webhook recovery failed. "
                                + "Event ID: {}, Error type: {}",

                        eventId,

                        exception.getClass().getSimpleName()
                );
            }
        }
    }


    // ==========================================
    // 3. COLLECT WEBHOOK EVENTS
    // ==========================================

    private Set<Long> collectEventIds() {

        Set<Long> eventIds =
                new LinkedHashSet<>();

        // Retrieve received events awaiting processing.

        eventIds.addAll(
                webhookTransactionService
                        .getUnprocessedEventIds()
        );

        // Retrieve failed events eligible for retry.

        eventIds.addAll(
                webhookTransactionService
                        .getRetryableEventIds()
        );

        return eventIds;
    }


    // ==========================================
    // 4. PROCESS INDIVIDUAL WEBHOOK EVENT
    // ==========================================

    private void processEvent(Long eventId) {

        try {

            stripeWebhookService
                    .processRegisteredEvent(eventId);

        } catch (Exception exception) {

            logger.warn(
                    "Webhook processing attempt failed. "
                            + "Event ID: {}, Error type: {}",

                    eventId,

                    exception.getClass().getSimpleName()
            );
        }
    }


    // ==========================================
    // 5. WEBHOOK RETRY SCHEDULER
    // ==========================================

    @Scheduled(

            fixedDelayString =
                    "${payment.webhook.scheduler-delay:60000}",

            initialDelayString =
                    "${payment.webhook.initial-delay:60000}"

    )
    public void retryWebhookEvents() {

        // Skip processing if Stripe is disabled.

        if (!paymentGatewayService.isEnabled()) {

            return;
        }

        // Recover events stuck in processing.

        recoverStuckEvents();

        // Collect received and retryable failed events.

        Set<Long> eventIds =
                collectEventIds();

        if (eventIds.isEmpty()) {

            return;
        }

        logger.info(
                "Found {} webhook events awaiting processing",
                eventIds.size()
        );

        // Process each event independently.

        for (Long eventId : eventIds) {

            processEvent(eventId);
        }
    }

}