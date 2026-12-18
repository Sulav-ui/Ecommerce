package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.OrderCancellation;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface OrderCancellationRepository
        extends JpaRepository<OrderCancellation, Long>,
                JpaSpecificationExecutor<OrderCancellation> {


    // ==========================================
    // 1. FIND CANCELLATION BY ORDER ID
    // ==========================================

    Optional<OrderCancellation> findByOrderId(
            Long orderId
    );


    // ==========================================
    // 2. FIND BY CANCELLATION NUMBER
    // ==========================================

    Optional<OrderCancellation> findByCancellationNumber(
            String cancellationNumber
    );


    // ==========================================
    // 3. FIND BY IDEMPOTENCY KEY
    // ==========================================

    Optional<OrderCancellation> findByIdempotencyKey(
            String idempotencyKey
    );


    // ==========================================
    // 4. CHECK EXISTING CANCELLATION
    // ==========================================

    boolean existsByOrderId(
            Long orderId
    );


    // ==========================================
    // 5. CHECK CANCELLATION NUMBER
    // ==========================================

    boolean existsByCancellationNumber(
            String cancellationNumber
    );


    // ==========================================
    // 6. CHECK IDEMPOTENCY KEY
    // ==========================================

    boolean existsByIdempotencyKey(
            String idempotencyKey
    );


    // ==========================================
    // 7. FIND CANCELLATION BY PAYMENT ID
    // ==========================================

    Optional<OrderCancellation> findByPaymentId(
            Long paymentId
    );


    // ==========================================
    // 8. FIND BY PAYMENT REFUND ID
    // ==========================================

    Optional<OrderCancellation> findByPaymentRefundId(
            Long paymentRefundId
    );


    // ==========================================
    // 9. FIND BY REFUND IDEMPOTENCY KEY
    // ==========================================

    Optional<OrderCancellation> findByRefundIdempotencyKey(
            String refundIdempotencyKey
    );


    // ==========================================
    // 10. GET CUSTOMER CANCELLATIONS
    // ==========================================

    Page<OrderCancellation> findByOrderCustomerId(
            Long customerId,
            Pageable pageable
    );


    // ==========================================
    // 11. GET CUSTOMER CANCELLATIONS BY STATUS
    // ==========================================

    Page<OrderCancellation>
            findByOrderCustomerIdAndCancellationStatus(
                    Long customerId,
                    OrderCancellationStatus cancellationStatus,
                    Pageable pageable
            );


    // ==========================================
    // 12. FIND CUSTOMER-OWNED CANCELLATION
    // ==========================================

    Optional<OrderCancellation> findByIdAndOrderCustomerId(
            Long cancellationId,
            Long customerId
    );


    // ==========================================
    // 13. FIND CUSTOMER CANCELLATION BY ORDER
    // ==========================================

    Optional<OrderCancellation>
            findByOrderIdAndOrderCustomerId(
                    Long orderId,
                    Long customerId
            );


    // ==========================================
    // 14. FIND CUSTOMER CANCELLATION BY NUMBER
    // ==========================================

    Optional<OrderCancellation>
            findByCancellationNumberAndOrderCustomerId(
                    String cancellationNumber,
                    Long customerId
            );


    // ==========================================
    // 15. FIND CUSTOMER CANCELLATION BY KEY
    // ==========================================

    Optional<OrderCancellation>
            findByIdempotencyKeyAndOrderCustomerId(
                    String idempotencyKey,
                    Long customerId
            );


    // ==========================================
    // 16. GET CANCELLATIONS BY STATUS
    // ==========================================

    Page<OrderCancellation> findByCancellationStatus(
            OrderCancellationStatus cancellationStatus,
            Pageable pageable
    );


    // ==========================================
    // 17. GET CANCELLATIONS BY MULTIPLE STATUSES
    // ==========================================

    Page<OrderCancellation> findByCancellationStatusIn(
            Collection<OrderCancellationStatus> statuses,
            Pageable pageable
    );


    // ==========================================
    // 18. GET CANCELLATIONS BY REQUESTER TYPE
    // ==========================================

    Page<OrderCancellation> findByRequestedByType(
            CancellationRequestedBy requestedByType,
            Pageable pageable
    );


    // ==========================================
    // 19. GET CANCELLATIONS BY REASON
    // ==========================================

    Page<OrderCancellation> findByCancellationReason(
            CancellationReason cancellationReason,
            Pageable pageable
    );


    // ==========================================
    // 20. GET CANCELLATIONS BY REQUESTER ID
    // ==========================================

    Page<OrderCancellation> findByRequestedById(
            Long requesterId,
            Pageable pageable
    );


    // ==========================================
    // 21. GET CANCELLATIONS BY DATE RANGE
    // ==========================================

    Page<OrderCancellation>
            findByRequestedAtGreaterThanEqualAndRequestedAtLessThan(
                    LocalDateTime startDate,
                    LocalDateTime endDate,
                    Pageable pageable
            );


    // ==========================================
    // 22. SEARCH ADMIN CANCELLATIONS
    // ==========================================

    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE (
                :status IS NULL
                OR c.cancellationStatus = :status
            )
            AND (
                :requesterType IS NULL
                OR c.requestedByType = :requesterType
            )
            AND (
                :reason IS NULL
                OR c.cancellationReason = :reason
            )
            AND (
                :keyword IS NULL
                OR LOWER(c.cancellationNumber)
                    LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(c.order.orderNumber)
                    LIKE LOWER(CONCAT('%', :keyword, '%'))
                OR LOWER(c.order.customerEmail)
                    LIKE LOWER(CONCAT('%', :keyword, '%'))
            )
            """)
    Page<OrderCancellation> searchCancellations(

            @Param("status")
            OrderCancellationStatus status,

            @Param("requesterType")
            CancellationRequestedBy requesterType,

            @Param("reason")
            CancellationReason reason,

            @Param("keyword")
            String keyword,

            Pageable pageable
    );


    // ==========================================
    // 23. CHECK WHETHER DISPATCH IS BLOCKED
    // ==========================================

    boolean existsByOrderIdAndDispatchBlockedTrue(
            Long orderId
    );


    // ==========================================
    // 24. CHECK ACTIVE CANCELLATION STATUSES
    // ==========================================

    boolean existsByOrderIdAndCancellationStatusIn(
            Long orderId,
            Collection<OrderCancellationStatus> statuses
    );


    // ==========================================
    // 25. FIND MANUAL REVIEW CANCELLATIONS
    // ==========================================

    Page<OrderCancellation> findByManualReviewRequiredTrue(
            Pageable pageable
    );


    // ==========================================
    // 26. FIND INCOMPLETE INVENTORY RESTORATION
    // ==========================================

    Page<OrderCancellation>
            findByCancellationStatusAndInventoryRestoredFalse(
                    OrderCancellationStatus cancellationStatus,
                    Pageable pageable
            );


    // ==========================================
    // 27. FIND PENDING REFUND CONFIRMATIONS
    // ==========================================

    Page<OrderCancellation>
            findByCancellationStatusAndRefundConfirmedFalse(
                    OrderCancellationStatus cancellationStatus,
                    Pageable pageable
            );


    // ==========================================
    // 28. FIND FAILED CANCELLATIONS DUE FOR RETRY
    // ==========================================

    @Query("""
            SELECT c.id
            FROM OrderCancellation c
            WHERE c.cancellationStatus = :status
            AND c.manualReviewRequired = false
            AND c.dispatchBlocked = true
            AND c.retryCount < :maxRetries
            AND c.nextRetryAt IS NOT NULL
            AND c.nextRetryAt <= :currentTime
            ORDER BY c.nextRetryAt ASC, c.id ASC
            """)
    List<Long> findRetryDueCancellationIds(

            @Param("status")
            OrderCancellationStatus status,

            @Param("currentTime")
            LocalDateTime currentTime,

            @Param("maxRetries")
            int maxRetries,

            Pageable pageable
    );


    // ==========================================
    // 29. FIND CANCELLATIONS FOR RECONCILIATION
    // ==========================================

    @Query("""
            SELECT c.id
            FROM OrderCancellation c
            WHERE c.cancellationStatus IN :statuses
            AND c.manualReviewRequired = false
            AND c.dispatchBlocked = true
            AND (
                c.nextRetryAt IS NULL
                OR c.nextRetryAt <= :currentTime
            )
            AND (
                c.lastReconciledAt IS NULL
                OR c.lastReconciledAt <= :reconciliationCutoff
            )
            ORDER BY c.requestedAt ASC, c.id ASC
            """)
    List<Long> findReconciliationCandidateIds(

            @Param("statuses")
            Collection<OrderCancellationStatus> statuses,

            @Param("currentTime")
            LocalDateTime currentTime,

            @Param("reconciliationCutoff")
            LocalDateTime reconciliationCutoff,

            Pageable pageable
    );


    // ==========================================
    // 30. FIND INTERRUPTED PROCESSING
    // ==========================================

    @Query("""
            SELECT c.id
            FROM OrderCancellation c
            WHERE c.cancellationStatus = :status
            AND c.dispatchBlocked = true
            AND c.manualReviewRequired = false
            AND c.processingStartedAt IS NOT NULL
            AND c.processingStartedAt <= :cutoffTime
            ORDER BY c.processingStartedAt ASC, c.id ASC
            """)
    List<Long> findInterruptedProcessingIds(

            @Param("status")
            OrderCancellationStatus status,

            @Param("cutoffTime")
            LocalDateTime cutoffTime,

            Pageable pageable
    );


    // ==========================================
    // 31. FIND CANCELLATION ORDER ID
    // ==========================================

    @Query("""
            SELECT c.order.id
            FROM OrderCancellation c
            WHERE c.id = :cancellationId
            """)
    Optional<Long> findOrderIdByCancellationId(

            @Param("cancellationId")
            Long cancellationId
    );


    // ==========================================
    // 32. LOCK CANCELLATION BY ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE c.id = :cancellationId
            """)
    Optional<OrderCancellation> findByIdForUpdate(

            @Param("cancellationId")
            Long cancellationId
    );


    // ==========================================
    // 33. LOCK CANCELLATION BY ORDER ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE c.order.id = :orderId
            """)
    Optional<OrderCancellation> findByOrderIdForUpdate(

            @Param("orderId")
            Long orderId
    );


    // ==========================================
    // 34. LOCK CANCELLATION BY IDEMPOTENCY KEY
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE c.idempotencyKey = :idempotencyKey
            """)
    Optional<OrderCancellation> findByIdempotencyKeyForUpdate(

            @Param("idempotencyKey")
            String idempotencyKey
    );


    // ==========================================
    // 35. LOCK CANCELLATION BY REFUND ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE c.paymentRefund.id = :paymentRefundId
            """)
    Optional<OrderCancellation> findByPaymentRefundIdForUpdate(

            @Param("paymentRefundId")
            Long paymentRefundId
    );


    // ==========================================
    // 36. LOCK CUSTOMER-OWNED CANCELLATION
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM OrderCancellation c
            WHERE c.id = :cancellationId
            AND c.order.customer.id = :customerId
            """)
    Optional<OrderCancellation> findByIdAndCustomerIdForUpdate(

            @Param("cancellationId")
            Long cancellationId,

            @Param("customerId")
            Long customerId
    );


    // ==========================================
    // 37. COUNT CANCELLATIONS BY STATUS
    // ==========================================

    long countByCancellationStatus(
            OrderCancellationStatus cancellationStatus
    );


    // ==========================================
    // 38. COUNT CUSTOMER CANCELLATIONS
    // ==========================================

    long countByOrderCustomerId(
            Long customerId
    );


    // ==========================================
    // 39. COUNT CUSTOMER CANCELLATIONS BY STATUS
    // ==========================================

    long countByOrderCustomerIdAndCancellationStatus(
            Long customerId,
            OrderCancellationStatus cancellationStatus
    );


    // ==========================================
    // 40. COUNT CANCELLATIONS BY REASON
    // ==========================================

    long countByCancellationReason(
            CancellationReason cancellationReason
    );


    // ==========================================
    // 41. COUNT CANCELLATIONS BY REQUESTER TYPE
    // ==========================================

    long countByRequestedByType(
            CancellationRequestedBy requestedByType
    );


    // ==========================================
    // 42. COUNT MANUAL REVIEW CANCELLATIONS
    // ==========================================

    long countByManualReviewRequiredTrue();


    // ==========================================
    // 43. COUNT DISPATCH-BLOCKED CANCELLATIONS
    // ==========================================

    long countByDispatchBlockedTrue();


    // ==========================================
    // 44. COUNT CANCELLATIONS BY DATE RANGE
    // ==========================================

    long countByRequestedAtGreaterThanEqualAndRequestedAtLessThan(
            LocalDateTime startDate,
            LocalDateTime endDate
    );

}