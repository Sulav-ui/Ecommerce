package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationStatus;
import com.ecommerce.enums.NotificationPriority;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "notifications",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_notification_recipient_event",
            columnNames = {
                "recipient_id",
                "event_key"
            }
        )
    },
    indexes = {
        @Index(
            name = "idx_notification_recipient_status",
            columnList = "recipient_id, notification_status, is_deleted"
        ),
        @Index(
            name = "idx_notification_recipient_created",
            columnList = "recipient_id, created_at"
        ),
        @Index(
            name = "idx_notification_type",
            columnList = "notification_type"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Notification {

    // ==========================================
    // PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // RECIPIENT RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "recipient_id",
        nullable = false,
        updatable = false
    )
    private Customer recipient;


    // ==========================================
    // NOTIFICATION CONTENT
    // ==========================================

    @Column(
        nullable = false,
        length = 200
    )
    private String title;

    @Column(
        nullable = false,
        length = 2000
    )
    private String message;


    // ==========================================
    // NOTIFICATION TYPE
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "notification_type",
        nullable = false,
        length = 50,
        updatable = false
    )
    private NotificationType notificationType;


    // ==========================================
    // NOTIFICATION STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "notification_status",
        nullable = false,
        length = 20
    )
    private NotificationStatus notificationStatus =
            NotificationStatus.UNREAD;


    // ==========================================
    // NOTIFICATION PRIORITY
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        nullable = false,
        length = 20
    )
    private NotificationPriority priority =
            NotificationPriority.NORMAL;


    // ==========================================
    // BUSINESS REFERENCE
    // ==========================================

    @Column(
        name = "reference_type",
        length = 50,
        updatable = false
    )
    private String referenceType;

    @Column(
        name = "reference_id",
        updatable = false
    )
    private Long referenceId;


    // ==========================================
    // DUPLICATE EVENT PROTECTION
    // ==========================================

    @Column(
        name = "event_key",
        nullable = false,
        length = 150,
        updatable = false
    )
    private String eventKey;


    // ==========================================
    // READ INFORMATION
    // ==========================================

    private LocalDateTime readAt;


    // ==========================================
    // SOFT DELETE INFORMATION
    // ==========================================

    @Column(
        name = "is_deleted",
        nullable = false
    )
    private boolean deleted = false;

    private LocalDateTime deletedAt;


    // ==========================================
    // AUDIT TIMESTAMPS
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;


    // ==========================================
    // OPTIMISTIC LOCKING
    // ==========================================

    @Version
    private Long version;


    // ==========================================
    // CHECK IF NOTIFICATION IS READ
    // ==========================================

    public boolean isRead() {

        return notificationStatus ==
                NotificationStatus.READ;
    }


    // ==========================================
    // CHECK IF NOTIFICATION IS UNREAD
    // ==========================================

    public boolean isUnread() {

        return notificationStatus ==
                NotificationStatus.UNREAD;
    }


    // ==========================================
    // MARK NOTIFICATION AS READ
    // ==========================================

    public void markAsRead() {

        if (deleted) {

            throw new IllegalStateException(
                    "Deleted notification cannot be updated");
        }

        if (isRead()) {

            return;
        }

        this.notificationStatus =
                NotificationStatus.READ;

        this.readAt = LocalDateTime.now();
    }


    // ==========================================
    // MARK NOTIFICATION AS UNREAD
    // ==========================================

    public void markAsUnread() {

        if (deleted) {

            throw new IllegalStateException(
                    "Deleted notification cannot be updated");
        }

        if (isUnread()) {

            return;
        }

        this.notificationStatus =
                NotificationStatus.UNREAD;

        this.readAt = null;
    }


    // ==========================================
    // SOFT DELETE NOTIFICATION
    // ==========================================

    public void softDelete() {

        if (deleted) {

            return;
        }

        this.deleted = true;

        this.deletedAt = LocalDateTime.now();
    }


    // ==========================================
    // ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;
        this.updatedAt = now;

        if (this.notificationStatus == null) {

            this.notificationStatus =
                    NotificationStatus.UNREAD;
        }

        if (this.priority == null) {

            this.priority =
                    NotificationPriority.NORMAL;
        }
    }


    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }
}