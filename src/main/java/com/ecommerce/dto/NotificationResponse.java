package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationStatus;
import com.ecommerce.enums.NotificationPriority;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {

    // ==========================================
    // NOTIFICATION IDENTIFICATION
    // ==========================================

    private Long id;

    private Long recipientId;


    // ==========================================
    // NOTIFICATION CONTENT
    // ==========================================

    private String title;

    private String message;


    // ==========================================
    // NOTIFICATION CLASSIFICATION
    // ==========================================

    private NotificationType notificationType;

    private NotificationStatus notificationStatus;

    private NotificationPriority priority;


    // ==========================================
    // BUSINESS REFERENCE
    // ==========================================

    private String referenceType;

    private Long referenceId;


    // ==========================================
    // READ INFORMATION
    // ==========================================

    private boolean read;

    private LocalDateTime readAt;


    // ==========================================
    // AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}