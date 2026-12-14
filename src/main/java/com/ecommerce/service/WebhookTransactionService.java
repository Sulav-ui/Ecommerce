package com.ecommerce.service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.WebhookEventData;

import com.ecommerce.entity.PaymentWebhookEvent;

import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.WebhookEventStatus;

import com.ecommerce.exception.PaymentProcessingException;

import com.ecommerce.repository.PaymentWebhookEventRepository;

import com.stripe.model.Event;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Value;

@Service
public class WebhookTransactionService {

    private final PaymentWebhookEventRepository
            paymentWebhookEventRepository;

    @Value("${payment.webhook.max-attempts:6}")
    private int maxAttempts;

    @Value("${payment.webhook.batch-size:100}")
    private int batchSize;

    @Value("${payment.webhook.processing-timeout-minutes:5}")
    private long processingTimeoutMinutes;

    private static final Set<String> SUPPORTED_EVENTS =
            Set.of(

                    "payment_intent.succeeded",

                    "payment_intent.payment_failed",

                    "payment_intent.canceled",

                    "payment_intent.processing",

                    "refund.created",

                    "refund.updated",

                    "refund.failed"
            );


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public WebhookTransactionService(
            PaymentWebhookEventRepository
                    paymentWebhookEventRepository) {

        this.paymentWebhookEventRepository =
                paymentWebhookEventRepository;
    }


    // ==========================================
    // 2. FIND WEBHOOK EVENT
    // ==========================================

    private PaymentWebhookEvent findEventForUpdate(
            Long eventId) {

        return paymentWebhookEventRepository
                .findByIdForUpdate(eventId)
                .orElseThrow(() ->
                        new PaymentProcessingException(
                                "Webhook event not found"
                        )
                );
    }


    // ==========================================
    // 3. VALIDATE STRIPE EVENT
    // ==========================================

    private void validateEvent(Event event) {

        if (event == null
                || event.getId() == null
                || event.getType() == null) {

            throw new PaymentProcessingException(
                    "Invalid webhook event"
            );
        }

        if (!Boolean.FALSE.equals(
                event.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid webhook environment"
            );
        }
    }


    // ==========================================
    // 4. CHECK SUPPORTED EVENT
    // ==========================================

    private boolean isSupportedEvent(
            String eventType) {

        return SUPPORTED_EVENTS.contains(eventType);
    }


    // ==========================================
    // 5. MAP WEBHOOK DATA
    // ==========================================

    private WebhookEventData mapToEventData(
            PaymentWebhookEvent event) {

        return new WebhookEventData(

                event.getId(),

                event.getGatewayEventId(),

                event.getEventType(),

                event.getGatewayObjectId(),

                event.getProcessingAttempts()
        );
    }


    // ==========================================
    // 6. REGISTER VERIFIED WEBHOOK EVENT
    // ==========================================

    @Transactional
    public Long registerEvent(
            Event stripeEvent,
            String gatewayObjectId) {

        validateEvent(stripeEvent);

        // Check whether event already exists

        var existingEvent =
                paymentWebhookEventRepository
                        .findByPaymentGatewayAndGatewayEventId(

                                PaymentGateway.STRIPE,

                                stripeEvent.getId()
                        );

        if (existingEvent.isPresent()) {

            return existingEvent.get().getId();
        }

        // Create webhook record

        PaymentWebhookEvent event =
                new PaymentWebhookEvent();

        event.setPaymentGateway(
                PaymentGateway.STRIPE
        );

        event.setGatewayEventId(
                stripeEvent.getId()
        );

        event.setEventType(
                stripeEvent.getType()
        );

        event.setGatewayObjectId(
                gatewayObjectId
        );

        event.setLiveMode(false);

        event.setProcessingAttempts(0);

        // Convert Stripe event creation timestamp

        if (stripeEvent.getCreated() != null) {

            event.setGatewayEventCreatedAt(

                    LocalDateTime.ofInstant(

                            Instant.ofEpochSecond(
                                    stripeEvent.getCreated()
                            ),

                            ZoneOffset.UTC
                    )
            );
        }

        // Ignore unsupported event types

        if (!isSupportedEvent(
                stripeEvent.getType())) {

            event.setEventStatus(
                    WebhookEventStatus.IGNORED
            );

            event.setProcessedAt(
                    LocalDateTime.now()
            );

        } else {

            event.setEventStatus(
                    WebhookEventStatus.RECEIVED
            );
        }

        return paymentWebhookEventRepository
                .saveAndFlush(event)
                .getId();
    }


    // ==========================================
    // 7. CLAIM EVENT FOR PROCESSING
    // ==========================================

    @Transactional
    public Optional<WebhookEventData> claimEvent(
            Long eventId) {

        PaymentWebhookEvent event =
                findEventForUpdate(eventId);

        // Prevent duplicate processing

        if (event.getEventStatus()
                == WebhookEventStatus.PROCESSED

                || event.getEventStatus()
                == WebhookEventStatus.IGNORED

                || event.getEventStatus()
                == WebhookEventStatus.PROCESSING) {

            return Optional.empty();
        }

        // Check maximum retry attempts

        if (event.getProcessingAttempts() >= maxAttempts) {
            return Optional.empty();
        }
        LocalDateTime currentTime =
                LocalDateTime.now();

        // Respect retry schedule

        if (event.getNextRetryAt() != null
                && event.getNextRetryAt()
                        .isAfter(currentTime)) {

            return Optional.empty();
        }

        // Mark event as processing

        event.setEventStatus(
                WebhookEventStatus.PROCESSING
        );

        event.setProcessingAttempts(
                event.getProcessingAttempts() + 1
        );

        event.setProcessingStartedAt(currentTime);

        event.setLastAttemptAt(currentTime);

        event.setNextRetryAt(null);

        event.setErrorMessage(null);

        PaymentWebhookEvent savedEvent =
                paymentWebhookEventRepository
                        .saveAndFlush(event);

        return Optional.of(
                mapToEventData(savedEvent)
        );
    }


    // ==========================================
    // 8. VALIDATE PROCESSING OWNERSHIP
    // ==========================================

    private boolean ownsProcessingAttempt(
            PaymentWebhookEvent event,
            int attemptNumber) {

        return event.getEventStatus()
                == WebhookEventStatus.PROCESSING

                && event.getProcessingAttempts()
                == attemptNumber;
    }


    // ==========================================
    // 9. MARK EVENT AS PROCESSED
    // ==========================================

    @Transactional
    public void markProcessed(
            Long eventId,
            int attemptNumber) {

        PaymentWebhookEvent event =
                findEventForUpdate(eventId);

        if (!ownsProcessingAttempt(
                event,
                attemptNumber)) {

            return;
        }

        event.setEventStatus(
                WebhookEventStatus.PROCESSED
        );

        event.setProcessedAt(
                LocalDateTime.now()
        );

        event.setProcessingStartedAt(null);

        event.setNextRetryAt(null);

        event.setErrorMessage(null);

        paymentWebhookEventRepository
                .saveAndFlush(event);
    }


    // ==========================================
    // 10. CALCULATE RETRY DELAY
    // ==========================================

    private long calculateRetryDelay(
            int processingAttempts) {

        return Math.min(

                30L,

                1L << Math.max(
                        0,
                        processingAttempts - 1
                )
        );
    }


    // ==========================================
    // 11. MARK EVENT AS FAILED
    // ==========================================

 // ==========================================
 // 11. MARK EVENT AS FAILED
 // ==========================================

 @Transactional
 public void markFailed(
         Long eventId,
         int attemptNumber,
         String errorMessage) {

     PaymentWebhookEvent event =
             findEventForUpdate(eventId);

     if (!ownsProcessingAttempt(event, attemptNumber)) {

         return;
     }

     event.setEventStatus(WebhookEventStatus.FAILED);

     event.setProcessingStartedAt(null);

     // Store error message

     String safeMessage =
             errorMessage == null
                     ? "Webhook processing failed"
                     : errorMessage;

     if (safeMessage.length() > 1000) {

         safeMessage = safeMessage.substring(0, 1000);
     }

     event.setErrorMessage(safeMessage);

     // Schedule retry

     if (event.getProcessingAttempts() < maxAttempts) {

         long delayMinutes = calculateRetryDelay(
                 event.getProcessingAttempts()
         );

         event.setNextRetryAt(
                 LocalDateTime.now()
                         .plusMinutes(delayMinutes)
         );

     } else {

         event.setNextRetryAt(null);
     }

     paymentWebhookEventRepository.saveAndFlush(event);
 }
    
    @Transactional(readOnly = true)
    public List<Long> getUnprocessedEventIds() {

        return paymentWebhookEventRepository
                .findUnprocessedEventIds(

                        WebhookEventStatus.RECEIVED,

                        PageRequest.of(0, batchSize)
                );
    }
    
    @Transactional(readOnly = true)
    public List<Long> getRetryableEventIds() {

        return paymentWebhookEventRepository
                .findRetryableEventIds(

                        WebhookEventStatus.FAILED,

                        LocalDateTime.now(),

                        maxAttempts,

                        PageRequest.of(0, batchSize)
                );
    }
    
    @Transactional(readOnly = true)
    public List<Long> getStuckProcessingEventIds() {

        LocalDateTime cutoffTime =
                LocalDateTime.now()
                        .minusMinutes(
                                processingTimeoutMinutes
                        );

        return paymentWebhookEventRepository
                .findStuckProcessingEventIds(

                        WebhookEventStatus.PROCESSING,

                        cutoffTime,

                        PageRequest.of(0, batchSize)
                );
    }
    
    @Transactional
    public boolean recoverStuckEvent(Long eventId) {

        PaymentWebhookEvent event =
                findEventForUpdate(eventId);

        // Verify current status

        if (event.getEventStatus()
                != WebhookEventStatus.PROCESSING) {

            return false;
        }

        LocalDateTime currentTime =
                LocalDateTime.now();

        LocalDateTime cutoffTime =
                currentTime.minusMinutes(
                        processingTimeoutMinutes
                );

        // Verify processing timeout

        if (event.getProcessingStartedAt() == null

                || event.getProcessingStartedAt()
                        .isAfter(cutoffTime)) {

            return false;
        }

        // Mark abandoned event as failed

        event.setEventStatus(
                WebhookEventStatus.FAILED
        );

        event.setProcessingStartedAt(null);

        event.setErrorMessage(
                "Webhook processing timeout"
        );

        // Allow another processing attempt

        if (event.getProcessingAttempts()
                < maxAttempts) {

            event.setNextRetryAt(currentTime);

        } else {

            event.setNextRetryAt(null);
        }

        paymentWebhookEventRepository
                .saveAndFlush(event);

        return true;
    }

}