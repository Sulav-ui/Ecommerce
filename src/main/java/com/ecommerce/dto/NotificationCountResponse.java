package com.ecommerce.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotificationCountResponse {

    // ==========================================
    // RECIPIENT INFORMATION
    // ==========================================

    private Long recipientId;


    // ==========================================
    // NOTIFICATION COUNTS
    // ==========================================

    private long totalNotifications;

    private long readNotifications;

    private long unreadNotifications;


    // ==========================================
    // HIGH PRIORITY UNREAD NOTIFICATIONS
    // ==========================================

    private long highPriorityUnreadNotifications;

    private long urgentUnreadNotifications;


    // ==========================================
    // NOTIFICATION AVAILABILITY
    // ==========================================

    private boolean hasUnreadNotifications;

}