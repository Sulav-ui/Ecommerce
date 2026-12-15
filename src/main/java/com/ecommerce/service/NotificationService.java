package com.ecommerce.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.NotificationRequest;
import com.ecommerce.dto.NotificationResponse;
import com.ecommerce.dto.NotificationCountResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Notification;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationStatus;
import com.ecommerce.enums.NotificationPriority;

import com.ecommerce.exception.NotificationNotFoundException;
import com.ecommerce.exception.InvalidNotificationException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.NotificationRepository;

import com.ecommerce.util.NotificationPagination;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    private final CustomerRepository customerRepository;

    private final Validator validator;


    // ==========================================
    // CONSTANTS
    // ==========================================

    private static final int BATCH_SIZE = 100;


    // ==========================================
    // 1. GET RECIPIENT BY EMAIL
    // ==========================================

    private Customer getRecipientByEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidNotificationException(
                    "Recipient email is required");
        }

        Customer recipient = customerRepository
                .findByEmail(
                        email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() ->
                        new InvalidNotificationException(
                                "Recipient account not found"));

        if (!recipient.isActive()) {

            throw new InvalidNotificationException(
                    "Recipient account is inactive");
        }

        return recipient;
    }


    // ==========================================
    // 2. GET RECIPIENT BY ID
    // ==========================================

    private Customer getRecipientById(Long recipientId) {

        if (recipientId == null || recipientId <= 0) {

            throw new InvalidNotificationException(
                    "Invalid recipient ID");
        }

        Customer recipient = customerRepository
                .findById(recipientId)
                .orElseThrow(() ->
                        new InvalidNotificationException(
                                "Recipient account not found"));

        if (!recipient.isActive()) {

            throw new InvalidNotificationException(
                    "Recipient account is inactive");
        }

        return recipient;
    }


    // ==========================================
    // 3. GET RECIPIENT WITH DATABASE LOCK
    // ==========================================

    private Customer getRecipientForUpdate(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidNotificationException(
                    "Recipient email is required");
        }

        Customer recipient = customerRepository
                .findByEmailForUpdate(
                        email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() ->
                        new InvalidNotificationException(
                                "Recipient account not found"));

        if (!recipient.isActive()) {

            throw new InvalidNotificationException(
                    "Recipient account is inactive");
        }

        return recipient;
    }


    // ==========================================
    // 4. VALIDATE NOTIFICATION REQUEST
    // ==========================================

    private void validateNotificationRequest(
            NotificationRequest request) {

        if (request == null) {

            throw new InvalidNotificationException(
                    "Notification request is required");
        }

        Set<ConstraintViolation<NotificationRequest>>
                violations = validator.validate(request);

        if (!violations.isEmpty()) {

            String message = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .findFirst()
                    .orElse("Invalid notification request");

            throw new InvalidNotificationException(message);
        }
    }


    // ==========================================
    // 5. NORMALIZE REFERENCE TYPE
    // ==========================================

    private String normalizeReferenceType(
            String referenceType) {

        if (referenceType == null) {

            return null;
        }

        return referenceType
                .trim()
                .toUpperCase(Locale.ROOT);
    }


    // ==========================================
    // 6. NORMALIZE EVENT KEY
    // ==========================================

    private String normalizeEventKey(String eventKey) {

        if (eventKey == null || eventKey.isBlank()) {

            throw new InvalidNotificationException(
                    "Notification event key is required");
        }

        String normalizedEventKey = eventKey
                .trim()
                .toUpperCase(Locale.ROOT);

        if (normalizedEventKey.length() > 150) {

            throw new InvalidNotificationException(
                    "Event key must not exceed 150 characters");
        }

        return normalizedEventKey;
    }


    // ==========================================
    // 7. FIND OWNED NOTIFICATION
    // ==========================================

    private Notification findOwnedNotification(
            Long notificationId,
            Long recipientId) {

        return notificationRepository
                .findByIdAndRecipientIdAndDeletedFalse(
                        notificationId,
                        recipientId)
                .orElseThrow(() ->
                        new NotificationNotFoundException(
                                "Notification not found"));
    }


    // ==========================================
    // 8. FIND OWNED NOTIFICATION WITH LOCK
    // ==========================================

    private Notification findOwnedNotificationForUpdate(
            Long notificationId,
            Long recipientId) {

        return notificationRepository
                .findOwnedNotificationForUpdate(
                        notificationId,
                        recipientId)
                .orElseThrow(() ->
                        new NotificationNotFoundException(
                                "Notification not found"));
    }


    // ==========================================
    // 9. CREATE PAGEABLE
    // ==========================================

    private Pageable createPageable(
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        return NotificationPagination.createPageable(
                page,
                size,
                sortBy,
                sortDirection);
    }


    // ==========================================
    // 10. MAP ENTITY TO RESPONSE
    // ==========================================

    private NotificationResponse mapToResponse(
            Notification notification) {

        NotificationResponse response =
                new NotificationResponse();

        response.setId(notification.getId());

        response.setRecipientId(
                notification.getRecipient().getId());

        response.setTitle(notification.getTitle());

        response.setMessage(notification.getMessage());

        response.setNotificationType(
                notification.getNotificationType());

        response.setNotificationStatus(
                notification.getNotificationStatus());

        response.setPriority(
                notification.getPriority());

        response.setReferenceType(
                notification.getReferenceType());

        response.setReferenceId(
                notification.getReferenceId());

        response.setRead(notification.isRead());

        response.setReadAt(notification.getReadAt());

        response.setCreatedAt(
                notification.getCreatedAt());

        response.setUpdatedAt(
                notification.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 11. CREATE NOTIFICATION
    // ==========================================

    @Transactional
    public NotificationResponse createNotification(
            NotificationRequest request) {

        validateNotificationRequest(request);

        Customer recipient = getRecipientById(
                request.getRecipientId());

        recipient = getRecipientForUpdate(
                recipient.getEmail());

        String eventKey = normalizeEventKey(
                request.getEventKey());

        Notification existingNotification =
                notificationRepository
                        .findByRecipientIdAndEventKeyForUpdate(
                                recipient.getId(),
                                eventKey)
                        .orElse(null);

        // Prevent duplicate notifications
        // when the same event is processed again.

        if (existingNotification != null) {

            return mapToResponse(existingNotification);
        }

        Notification notification = new Notification();

        notification.setRecipient(recipient);

        notification.setTitle(
                request.getTitle().trim());

        notification.setMessage(
                request.getMessage().trim());

        notification.setNotificationType(
                request.getNotificationType());

        notification.setNotificationStatus(
                NotificationStatus.UNREAD);

        notification.setPriority(
                request.getPriority());

        notification.setReferenceType(
                normalizeReferenceType(
                        request.getReferenceType()));

        notification.setReferenceId(
                request.getReferenceId());

        notification.setEventKey(eventKey);

        notification.setDeleted(false);

        Notification savedNotification =
                notificationRepository.saveAndFlush(
                        notification);

        return mapToResponse(savedNotification);
    }


    // ==========================================
    // 12. CREATE BUSINESS NOTIFICATION
    // ==========================================

    @Transactional
    public NotificationResponse createNotification(
            Long recipientId,
            String title,
            String message,
            NotificationType notificationType,
            NotificationPriority priority,
            String referenceType,
            Long referenceId,
            String eventKey) {

        NotificationRequest request =
                new NotificationRequest();

        request.setRecipientId(recipientId);

        request.setTitle(title);

        request.setMessage(message);

        request.setNotificationType(notificationType);

        request.setPriority(priority);

        request.setReferenceType(referenceType);

        request.setReferenceId(referenceId);

        request.setEventKey(eventKey);

        return createNotification(request);
    }


    // ==========================================
    // 13. GET RECIPIENT NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse>
            getNotifications(
                    String email,
                    NotificationStatus status,
                    NotificationType type,
                    NotificationPriority priority,
                    int page,
                    int size,
                    String sortBy,
                    String sortDirection) {

        Customer recipient = getRecipientByEmail(email);

        Pageable pageable = createPageable(
                page,
                size,
                sortBy,
                sortDirection);

        Page<Notification> notifications =
                notificationRepository
                        .findFilteredNotifications(
                                recipient.getId(),
                                status,
                                type,
                                priority,
                                pageable);

        Page<NotificationResponse> responsePage =
                notifications.map(this::mapToResponse);

        return new PageResponse<>(responsePage);
    }


    // ==========================================
    // 14. GET NOTIFICATION BY ID
    // ==========================================

    @Transactional(readOnly = true)
    public NotificationResponse getNotificationById(
            String email,
            Long notificationId) {

        Customer recipient = getRecipientByEmail(email);

        Notification notification =
                findOwnedNotification(
                        notificationId,
                        recipient.getId());

        return mapToResponse(notification);
    }


    // ==========================================
    // 15. GET UNREAD NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse>
            getUnreadNotifications(
                    String email,
                    int page,
                    int size) {

        return getNotifications(
                email,
                NotificationStatus.UNREAD,
                null,
                null,
                page,
                size,
                "createdAt",
                "desc");
    }


    // ==========================================
    // 16. GET READ NOTIFICATIONS
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse>
            getReadNotifications(
                    String email,
                    int page,
                    int size) {

        return getNotifications(
                email,
                NotificationStatus.READ,
                null,
                null,
                page,
                size,
                "createdAt",
                "desc");
    }


    // ==========================================
    // 17. GET NOTIFICATION COUNTS
    // ==========================================

    @Transactional(readOnly = true)
    public NotificationCountResponse getNotificationCounts(
            String email) {

        Customer recipient = getRecipientByEmail(email);

        Long recipientId = recipient.getId();

        long totalNotifications =
                notificationRepository
                        .countByRecipientIdAndDeletedFalse(
                                recipientId);

        long readNotifications =
                notificationRepository
                        .countByRecipientIdAndNotificationStatusAndDeletedFalse(
                                recipientId,
                                NotificationStatus.READ);

        long unreadNotifications =
                notificationRepository
                        .countByRecipientIdAndNotificationStatusAndDeletedFalse(
                                recipientId,
                                NotificationStatus.UNREAD);

        long highPriorityUnreadNotifications =
                notificationRepository
                        .countByRecipientIdAndNotificationStatusAndPriorityAndDeletedFalse(
                                recipientId,
                                NotificationStatus.UNREAD,
                                NotificationPriority.HIGH);

        long urgentUnreadNotifications =
                notificationRepository
                        .countByRecipientIdAndNotificationStatusAndPriorityAndDeletedFalse(
                                recipientId,
                                NotificationStatus.UNREAD,
                                NotificationPriority.URGENT);

        NotificationCountResponse response =
                new NotificationCountResponse();

        response.setRecipientId(recipientId);

        response.setTotalNotifications(
                totalNotifications);

        response.setReadNotifications(
                readNotifications);

        response.setUnreadNotifications(
                unreadNotifications);

        response.setHighPriorityUnreadNotifications(
                highPriorityUnreadNotifications);

        response.setUrgentUnreadNotifications(
                urgentUnreadNotifications);

        response.setHasUnreadNotifications(
                unreadNotifications > 0);

        return response;
    }


    // ==========================================
    // 18. GET UNREAD NOTIFICATION COUNT
    // ==========================================

    @Transactional(readOnly = true)
    public long getUnreadCount(String email) {

        Customer recipient = getRecipientByEmail(email);

        return notificationRepository
                .countByRecipientIdAndNotificationStatusAndDeletedFalse(
                        recipient.getId(),
                        NotificationStatus.UNREAD);
    }


    // ==========================================
    // 19. MARK NOTIFICATION AS READ
    // ==========================================

    @Transactional
    public NotificationResponse markAsRead(
            String email,
            Long notificationId) {

        Customer recipient = getRecipientForUpdate(email);

        Notification notification =
                findOwnedNotificationForUpdate(
                        notificationId,
                        recipient.getId());

        notification.markAsRead();

        Notification savedNotification =
                notificationRepository.saveAndFlush(
                        notification);

        return mapToResponse(savedNotification);
    }


    // ==========================================
    // 20. MARK NOTIFICATION AS UNREAD
    // ==========================================

    @Transactional
    public NotificationResponse markAsUnread(
            String email,
            Long notificationId) {

        Customer recipient = getRecipientForUpdate(email);

        Notification notification =
                findOwnedNotificationForUpdate(
                        notificationId,
                        recipient.getId());

        notification.markAsUnread();

        Notification savedNotification =
                notificationRepository.saveAndFlush(
                        notification);

        return mapToResponse(savedNotification);
    }


    // ==========================================
    // 21. MARK ALL NOTIFICATIONS AS READ
    // ==========================================

    @Transactional
    public long markAllAsRead(String email) {

        Customer recipient = getRecipientForUpdate(email);

        long updatedCount = 0;

        Pageable pageable =
                PageRequest.of(0, BATCH_SIZE);

        while (true) {

            List<Notification> notifications =
                    notificationRepository
                            .findNotificationsByStatusForUpdate(
                                    recipient.getId(),
                                    NotificationStatus.UNREAD,
                                    pageable);

            if (notifications.isEmpty()) {

                break;
            }

            for (Notification notification : notifications) {

                notification.markAsRead();

                updatedCount++;
            }

            notificationRepository.flush();
        }

        return updatedCount;
    }


    // ==========================================
    // 22. DELETE SINGLE NOTIFICATION
    // ==========================================

    @Transactional
    public void deleteNotification(
            String email,
            Long notificationId) {

        Customer recipient = getRecipientForUpdate(email);

        Notification notification =
                findOwnedNotificationForUpdate(
                        notificationId,
                        recipient.getId());

        notification.softDelete();

        notificationRepository.save(notification);
    }


    // ==========================================
    // 23. CLEAR ALL NOTIFICATIONS
    // ==========================================

    @Transactional
    public long clearNotifications(String email) {

        Customer recipient = getRecipientForUpdate(email);

        long deletedCount = 0;

        Pageable pageable =
                PageRequest.of(0, BATCH_SIZE);

        while (true) {

            List<Notification> notifications =
                    notificationRepository
                            .findRecipientNotificationsForUpdate(
                                    recipient.getId(),
                                    pageable);

            if (notifications.isEmpty()) {

                break;
            }

            for (Notification notification : notifications) {

                notification.softDelete();

                deletedCount++;
            }

            notificationRepository.flush();
        }

        return deletedCount;
    }


    // ==========================================
    // 24. CLEAR READ NOTIFICATIONS
    // ==========================================

    @Transactional
    public long clearReadNotifications(String email) {

        Customer recipient = getRecipientForUpdate(email);

        long deletedCount = 0;

        Pageable pageable =
                PageRequest.of(0, BATCH_SIZE);

        while (true) {

            List<Notification> notifications =
                    notificationRepository
                            .findNotificationsByStatusForUpdate(
                                    recipient.getId(),
                                    NotificationStatus.READ,
                                    pageable);

            if (notifications.isEmpty()) {

                break;
            }

            for (Notification notification : notifications) {

                notification.softDelete();

                deletedCount++;
            }

            notificationRepository.flush();
        }

        return deletedCount;
    }


    // ==========================================
    // 25. GET NOTIFICATIONS BY BUSINESS REFERENCE
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse>
            getNotificationsByReference(
                    String email,
                    String referenceType,
                    Long referenceId,
                    int page,
                    int size) {

        Customer recipient = getRecipientByEmail(email);

        if (referenceType == null
                || referenceType.isBlank()) {

            throw new InvalidNotificationException(
                    "Reference type is required");
        }

        if (referenceId == null || referenceId <= 0) {

            throw new InvalidNotificationException(
                    "Invalid reference ID");
        }

        Pageable pageable = createPageable(
                page,
                size,
                "createdAt",
                "desc");

        Page<Notification> notifications =
                notificationRepository
                        .findByRecipientIdAndReferenceTypeAndReferenceIdAndDeletedFalse(
                                recipient.getId(),
                                normalizeReferenceType(
                                        referenceType),
                                referenceId,
                                pageable);

        return new PageResponse<>(
                notifications.map(this::mapToResponse));
    }


    // ==========================================
    // 26. CHECK IF NOTIFICATION EVENT EXISTS
    // ==========================================

    @Transactional(readOnly = true)
    public boolean notificationExists(
            Long recipientId,
            String eventKey) {

        if (recipientId == null || recipientId <= 0) {

            throw new InvalidNotificationException(
                    "Invalid recipient ID");
        }

        return notificationRepository
                .existsByRecipientIdAndEventKey(
                        recipientId,
                        normalizeEventKey(eventKey));
    }

}