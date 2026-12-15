package com.ecommerce.dto;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

import jakarta.validation.constraints.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationRequest {

    // ==========================================
    // RECIPIENT INFORMATION
    // ==========================================

    @NotNull(message = "Recipient ID is required")
    @Positive(message = "Recipient ID must be positive")
    private Long recipientId;


    // ==========================================
    // NOTIFICATION CONTENT
    // ==========================================

    @NotBlank(message = "Notification title is required")
    @Size(
        max = 200,
        message = "Title must not exceed 200 characters"
    )
    private String title;

    @NotBlank(message = "Notification message is required")
    @Size(
        max = 2000,
        message = "Message must not exceed 2000 characters"
    )
    private String message;


    // ==========================================
    // NOTIFICATION TYPE
    // ==========================================

    @NotNull(message = "Notification type is required")
    private NotificationType notificationType;


    // ==========================================
    // NOTIFICATION PRIORITY
    // ==========================================

    @NotNull(message = "Notification priority is required")
    private NotificationPriority priority =
            NotificationPriority.NORMAL;


    // ==========================================
    // BUSINESS REFERENCE
    // ==========================================

    @Size(
        max = 50,
        message = "Reference type must not exceed 50 characters"
    )
    private String referenceType;

    @Positive(message = "Reference ID must be positive")
    private Long referenceId;


    // ==========================================
    // DUPLICATE EVENT PROTECTION
    // ==========================================

    @NotBlank(message = "Event key is required")
    @Size(
        max = 150,
        message = "Event key must not exceed 150 characters"
    )
    private String eventKey;


    // ==========================================
    // BUSINESS REFERENCE VALIDATION
    // ==========================================

    @AssertTrue(
        message = "Reference type and reference ID must be provided together"
    )
    public boolean isReferenceValid() {

        if (referenceType == null && referenceId == null) {

            return true;
        }

        return referenceType != null
                && !referenceType.isBlank()
                && referenceId != null
                && referenceId > 0;
    }
}