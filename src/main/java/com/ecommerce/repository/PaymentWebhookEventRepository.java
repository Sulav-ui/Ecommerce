package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.PaymentWebhookEvent;
import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.WebhookEventStatus;

import jakarta.persistence.LockModeType;

public interface PaymentWebhookEventRepository
        extends JpaRepository<PaymentWebhookEvent, Long> {

    // 1. Find webhook event by gateway and event ID

    Optional<PaymentWebhookEvent>
            findByPaymentGatewayAndGatewayEventId(
                    PaymentGateway paymentGateway,
                    String gatewayEventId);


    // 2. Check whether webhook event already exists

    boolean existsByPaymentGatewayAndGatewayEventId(
            PaymentGateway paymentGateway,
            String gatewayEventId);


    // 3. Find webhook events by status

    Page<PaymentWebhookEvent> findByEventStatus(
            WebhookEventStatus eventStatus,
            Pageable pageable);


    // 4. Find webhook events by event type

    Page<PaymentWebhookEvent> findByEventType(
            String eventType,
            Pageable pageable);


    // 5. Find events associated with a gateway object

    List<PaymentWebhookEvent>
            findByPaymentGatewayAndGatewayObjectIdOrderByIdAsc(
                    PaymentGateway paymentGateway,
                    String gatewayObjectId);


    // 6. Count webhook events by status

    long countByEventStatus(
            WebhookEventStatus eventStatus);


    // 7. Lock webhook event by ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT we FROM PaymentWebhookEvent we
        WHERE we.id = :eventId
        """)
    Optional<PaymentWebhookEvent> findByIdForUpdate(
            @Param("eventId") Long eventId);


    // 8. Lock webhook event by gateway and event ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT we FROM PaymentWebhookEvent we
        WHERE we.paymentGateway = :gateway
        AND we.gatewayEventId = :gatewayEventId
        """)
    Optional<PaymentWebhookEvent>
            findByGatewayAndEventIdForUpdate(
                    @Param("gateway") PaymentGateway gateway,
                    @Param("gatewayEventId") String gatewayEventId);


    // 9. Find failed webhook events eligible for retry

    @Query("""
        SELECT we.id FROM PaymentWebhookEvent we
        WHERE we.eventStatus = :status
        AND we.nextRetryAt <= :currentTime
        AND we.processingAttempts < :maxAttempts
        ORDER BY we.nextRetryAt ASC, we.id ASC
        """)
    List<Long> findRetryableEventIds(
            @Param("status") WebhookEventStatus status,
            @Param("currentTime") LocalDateTime currentTime,
            @Param("maxAttempts") int maxAttempts,
            Pageable pageable);


    // 10. Find webhook events stuck in processing

    @Query("""
        SELECT we.id FROM PaymentWebhookEvent we
        WHERE we.eventStatus = :status
        AND we.processingStartedAt <= :cutoffTime
        ORDER BY we.processingStartedAt ASC, we.id ASC
        """)
    List<Long> findStuckProcessingEventIds(
            @Param("status") WebhookEventStatus status,
            @Param("cutoffTime") LocalDateTime cutoffTime,
            Pageable pageable);


    // 11. Find received events awaiting processing

    @Query("""
        SELECT we.id FROM PaymentWebhookEvent we
        WHERE we.eventStatus = :status
        ORDER BY we.createdAt ASC, we.id ASC
        """)
    List<Long> findUnprocessedEventIds(
            @Param("status") WebhookEventStatus status,
            Pageable pageable);

}