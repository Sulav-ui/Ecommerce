package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Notification;
import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationStatus;
import com.ecommerce.enums.NotificationPriority;

import jakarta.persistence.LockModeType;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // ==========================================
    // 1. GET ALL RECIPIENT NOTIFICATIONS
    // ==========================================

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
	    SELECT n
	    FROM Notification n
	    WHERE n.recipient.id = :recipientId
	      AND n.eventKey = :eventKey
	    """)
	Optional<Notification> findByRecipientIdAndEventKeyForUpdate(
	        @Param("recipientId") Long recipientId,
	        @Param("eventKey") String eventKey);
	
    Page<Notification> findByRecipientIdAndDeletedFalse(
            Long recipientId,
            Pageable pageable);


    // ==========================================
    // 2. GET NOTIFICATION BY ID AND RECIPIENT
    // ==========================================

    Optional<Notification>
            findByIdAndRecipientIdAndDeletedFalse(
                    Long id,
                    Long recipientId);


    // ==========================================
    // 3. FILTER NOTIFICATIONS BY STATUS
    // ==========================================

    Page<Notification>
            findByRecipientIdAndNotificationStatusAndDeletedFalse(
                    Long recipientId,
                    NotificationStatus notificationStatus,
                    Pageable pageable);


    // ==========================================
    // 4. FILTER NOTIFICATIONS BY TYPE
    // ==========================================

    Page<Notification>
            findByRecipientIdAndNotificationTypeAndDeletedFalse(
                    Long recipientId,
                    NotificationType notificationType,
                    Pageable pageable);


    // ==========================================
    // 5. FILTER NOTIFICATIONS BY PRIORITY
    // ==========================================

    Page<Notification>
            findByRecipientIdAndPriorityAndDeletedFalse(
                    Long recipientId,
                    NotificationPriority priority,
                    Pageable pageable);


    // ==========================================
    // 6. FILTER NOTIFICATIONS BY STATUS AND TYPE
    // ==========================================

    Page<Notification>
            findByRecipientIdAndNotificationStatusAndNotificationTypeAndDeletedFalse(
                    Long recipientId,
                    NotificationStatus notificationStatus,
                    NotificationType notificationType,
                    Pageable pageable);


    // ==========================================
    // 7. DYNAMIC NOTIFICATION FILTERING
    // ==========================================

    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.recipient.id = :recipientId
          AND n.deleted = false
          AND (
                :notificationStatus IS NULL
                OR n.notificationStatus = :notificationStatus
          )
          AND (
                :notificationType IS NULL
                OR n.notificationType = :notificationType
          )
          AND (
                :priority IS NULL
                OR n.priority = :priority
          )
        """)
    Page<Notification> findFilteredNotifications(
            @Param("recipientId")
            Long recipientId,

            @Param("notificationStatus")
            NotificationStatus notificationStatus,

            @Param("notificationType")
            NotificationType notificationType,

            @Param("priority")
            NotificationPriority priority,

            Pageable pageable);


    // ==========================================
    // 8. COUNT TOTAL RECIPIENT NOTIFICATIONS
    // ==========================================

    long countByRecipientIdAndDeletedFalse(
            Long recipientId);


    // ==========================================
    // 9. COUNT NOTIFICATIONS BY STATUS
    // ==========================================

    long countByRecipientIdAndNotificationStatusAndDeletedFalse(
            Long recipientId,
            NotificationStatus notificationStatus);


    // ==========================================
    // 10. COUNT NOTIFICATIONS BY TYPE
    // ==========================================

    long countByRecipientIdAndNotificationTypeAndDeletedFalse(
            Long recipientId,
            NotificationType notificationType);


    // ==========================================
    // 11. COUNT NOTIFICATIONS BY PRIORITY
    // ==========================================

    long countByRecipientIdAndPriorityAndDeletedFalse(
            Long recipientId,
            NotificationPriority priority);


    // ==========================================
    // 12. CHECK NOTIFICATION OWNERSHIP
    // ==========================================

    boolean existsByIdAndRecipientIdAndDeletedFalse(
            Long id,
            Long recipientId);


    // ==========================================
    // 13. CHECK DUPLICATE EVENT
    // ==========================================

    boolean existsByRecipientIdAndEventKey(
            Long recipientId,
            String eventKey);


    // ==========================================
    // 14. FIND NOTIFICATION BY EVENT KEY
    // ==========================================

    Optional<Notification> findByRecipientIdAndEventKey(
            Long recipientId,
            String eventKey);


    // ==========================================
    // 15. FIND NOTIFICATIONS BY BUSINESS REFERENCE
    // ==========================================

    Page<Notification>
            findByRecipientIdAndReferenceTypeAndReferenceIdAndDeletedFalse(
                    Long recipientId,
                    String referenceType,
                    Long referenceId,
                    Pageable pageable);


    // ==========================================
    // 16. FIND NOTIFICATION WITH DATABASE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.id = :notificationId
          AND n.recipient.id = :recipientId
          AND n.deleted = false
        """)
    Optional<Notification> findOwnedNotificationForUpdate(
            @Param("notificationId")
            Long notificationId,

            @Param("recipientId")
            Long recipientId);


    // ==========================================
    // 17. FIND UNREAD NOTIFICATIONS WITH LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.recipient.id = :recipientId
          AND n.notificationStatus = :notificationStatus
          AND n.deleted = false
        ORDER BY n.id ASC
        """)
    List<Notification> findNotificationsByStatusForUpdate(
            @Param("recipientId")
            Long recipientId,

            @Param("notificationStatus")
            NotificationStatus notificationStatus,

            Pageable pageable);


    // ==========================================
    // 18. FIND ALL ACTIVE NOTIFICATIONS WITH LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.recipient.id = :recipientId
          AND n.deleted = false
        ORDER BY n.id ASC
        """)
    List<Notification> findRecipientNotificationsForUpdate(
            @Param("recipientId")
            Long recipientId,

            Pageable pageable);


    // ==========================================
    // 19. COUNT ALL NOTIFICATIONS BY TYPE
    // ==========================================

    long countByNotificationTypeAndDeletedFalse(
            NotificationType notificationType);


    // ==========================================
    // 20. COUNT ALL NON-DELETED NOTIFICATIONS
    // ==========================================

    long countByDeletedFalse();


    // ==========================================
    // 21. COUNT SOFT-DELETED NOTIFICATIONS
    // ==========================================

    long countByDeletedTrue();
    
 // ==========================================
 // 22. COUNT NOTIFICATIONS BY STATUS AND PRIORITY
 // ==========================================

 long countByRecipientIdAndNotificationStatusAndPriorityAndDeletedFalse(
         Long recipientId,
         NotificationStatus notificationStatus,
         NotificationPriority priority);

}


