package com.ecommerce.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.NotificationResponse;
import com.ecommerce.dto.NotificationCountResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.NotificationStatus;
import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

import com.ecommerce.service.NotificationService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/notifications")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminNotificationController {

    private final NotificationService notificationService;


    // ==========================================
    // 1. GET ALL ADMIN NOTIFICATIONS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<NotificationResponse>>
            getNotifications(

                    Authentication authentication,

                    @RequestParam(required = false)
                    NotificationStatus status,

                    @RequestParam(required = false)
                    NotificationType type,

                    @RequestParam(required = false)
                    NotificationPriority priority,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection) {

        PageResponse<NotificationResponse> response =
                notificationService.getNotifications(
                        authentication.getName(),
                        status,
                        type,
                        priority,
                        page,
                        size,
                        sortBy,
                        sortDirection);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 2. GET NOTIFICATION BY ID
    // ==========================================

    @GetMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse>
            getNotificationById(

                    Authentication authentication,

                    @PathVariable Long notificationId) {

        NotificationResponse response =
                notificationService.getNotificationById(
                        authentication.getName(),
                        notificationId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET UNREAD NOTIFICATIONS
    // ==========================================

    @GetMapping("/unread")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getUnreadNotifications(

                    Authentication authentication,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getUnreadNotifications(
                        authentication.getName(),
                        page,
                        size);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET READ NOTIFICATIONS
    // ==========================================

    @GetMapping("/read")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getReadNotifications(

                    Authentication authentication,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getReadNotifications(
                        authentication.getName(),
                        page,
                        size);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET NOTIFICATION COUNTS
    // ==========================================

    @GetMapping("/count")
    public ResponseEntity<NotificationCountResponse>
            getNotificationCounts(
                    Authentication authentication) {

        NotificationCountResponse response =
                notificationService.getNotificationCounts(
                        authentication.getName());

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. GET UNREAD NOTIFICATION COUNT
    // ==========================================

    @GetMapping("/unread/count")
    public ResponseEntity<Map<String, Long>>
            getUnreadCount(
                    Authentication authentication) {

        long unreadCount =
                notificationService.getUnreadCount(
                        authentication.getName());

        return ResponseEntity.ok(
                Map.of("unreadCount", unreadCount));
    }


    // ==========================================
    // 7. GET INVENTORY LOW STOCK NOTIFICATIONS
    // ==========================================

    @GetMapping("/low-stock")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getLowStockNotifications(

                    Authentication authentication,

                    @RequestParam(required = false)
                    NotificationStatus status,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getNotifications(
                        authentication.getName(),
                        status,
                        NotificationType.LOW_STOCK,
                        null,
                        page,
                        size,
                        "createdAt",
                        "desc");

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. GET OUT OF STOCK NOTIFICATIONS
    // ==========================================

    @GetMapping("/out-of-stock")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getOutOfStockNotifications(

                    Authentication authentication,

                    @RequestParam(required = false)
                    NotificationStatus status,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getNotifications(
                        authentication.getName(),
                        status,
                        NotificationType.OUT_OF_STOCK,
                        null,
                        page,
                        size,
                        "createdAt",
                        "desc");

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 9. GET URGENT NOTIFICATIONS
    // ==========================================

    @GetMapping("/urgent")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getUrgentNotifications(

                    Authentication authentication,

                    @RequestParam(required = false)
                    NotificationStatus status,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getNotifications(
                        authentication.getName(),
                        status,
                        null,
                        NotificationPriority.URGENT,
                        page,
                        size,
                        "createdAt",
                        "desc");

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 10. MARK NOTIFICATION AS READ
    // ==========================================

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse>
            markAsRead(

                    Authentication authentication,

                    @PathVariable Long notificationId) {

        NotificationResponse response =
                notificationService.markAsRead(
                        authentication.getName(),
                        notificationId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 11. MARK NOTIFICATION AS UNREAD
    // ==========================================

    @PatchMapping("/{notificationId}/unread")
    public ResponseEntity<NotificationResponse>
            markAsUnread(

                    Authentication authentication,

                    @PathVariable Long notificationId) {

        NotificationResponse response =
                notificationService.markAsUnread(
                        authentication.getName(),
                        notificationId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 12. MARK ALL NOTIFICATIONS AS READ
    // ==========================================

    @PatchMapping("/read-all")
    public ResponseEntity<Map<String, Object>>
            markAllAsRead(
                    Authentication authentication) {

        long updatedCount =
                notificationService.markAllAsRead(
                        authentication.getName());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "All notifications marked as read",

                        "updatedCount",
                        updatedCount
                ));
    }


    // ==========================================
    // 13. DELETE SINGLE NOTIFICATION
    // ==========================================

    @DeleteMapping("/{notificationId}")
    public ResponseEntity<Void> deleteNotification(

            Authentication authentication,

            @PathVariable Long notificationId) {

        notificationService.deleteNotification(
                authentication.getName(),
                notificationId);

        return ResponseEntity.noContent().build();
    }


    // ==========================================
    // 14. CLEAR ALL NOTIFICATIONS
    // ==========================================

    @DeleteMapping
    public ResponseEntity<Map<String, Object>>
            clearNotifications(
                    Authentication authentication) {

        long deletedCount =
                notificationService.clearNotifications(
                        authentication.getName());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "All notifications cleared successfully",

                        "deletedCount",
                        deletedCount
                ));
    }


    // ==========================================
    // 15. CLEAR READ NOTIFICATIONS
    // ==========================================

    @DeleteMapping("/read")
    public ResponseEntity<Map<String, Object>>
            clearReadNotifications(
                    Authentication authentication) {

        long deletedCount =
                notificationService.clearReadNotifications(
                        authentication.getName());

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Read notifications cleared successfully",

                        "deletedCount",
                        deletedCount
                ));
    }


    // ==========================================
    // 16. GET NOTIFICATIONS BY BUSINESS REFERENCE
    // ==========================================

    @GetMapping("/reference/{referenceType}/{referenceId}")
    public ResponseEntity<PageResponse<NotificationResponse>>
            getNotificationsByReference(

                    Authentication authentication,

                    @PathVariable String referenceType,

                    @PathVariable Long referenceId,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size) {

        PageResponse<NotificationResponse> response =
                notificationService.getNotificationsByReference(
                        authentication.getName(),
                        referenceType,
                        referenceId,
                        page,
                        size);

        return ResponseEntity.ok(response);
    }

}