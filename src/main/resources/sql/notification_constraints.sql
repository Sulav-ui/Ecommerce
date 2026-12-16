-- ==========================================
-- NOTIFICATION DATABASE CONSTRAINTS
-- Database: ecommerce_db
-- MySQL 8+
-- ==========================================

USE ecommerce_db;


-- ==========================================
-- 1. VALID NOTIFICATION STATUS
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_status
CHECK (
    notification_status IN (
        'UNREAD',
        'READ'
    )
);


-- ==========================================
-- 2. VALID NOTIFICATION PRIORITY
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_priority
CHECK (
    priority IN (
        'LOW',
        'NORMAL',
        'HIGH',
        'URGENT'
    )
);


-- ==========================================
-- 3. VALID NOTIFICATION TYPE
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_type
CHECK (
    notification_type IN (
        'ACCOUNT_REGISTERED',
        'PASSWORD_CHANGED',
        'ORDER_PLACED',
        'ORDER_CONFIRMED',
        'ORDER_PROCESSING',
        'ORDER_SHIPPED',
        'ORDER_OUT_FOR_DELIVERY',
        'ORDER_DELIVERED',
        'ORDER_CANCELLED',
        'PAYMENT_SUCCESS',
        'PAYMENT_FAILED',
        'PAYMENT_CANCELLED',
        'REFUND_INITIATED',
        'REFUND_SUCCESS',
        'REFUND_FAILED',
        'LOW_STOCK',
        'OUT_OF_STOCK',
        'PROMOTION',
        'COUPON_AVAILABLE',
        'SYSTEM_NOTIFICATION'
    )
);


-- ==========================================
-- 4. VALID NOTIFICATION TITLE
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_title
CHECK (
    title IS NOT NULL
    AND CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 200
);


-- ==========================================
-- 5. VALID NOTIFICATION MESSAGE
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_message
CHECK (
    message IS NOT NULL
    AND CHAR_LENGTH(TRIM(message)) BETWEEN 1 AND 2000
);


-- ==========================================
-- 6. VALID EVENT KEY
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_event_key
CHECK (
    event_key IS NOT NULL
    AND CHAR_LENGTH(TRIM(event_key)) BETWEEN 1 AND 150
);


-- ==========================================
-- 7. VALID READ STATUS
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_read_state
CHECK (
    (
        notification_status = 'UNREAD'
        AND read_at IS NULL
    )
    OR
    (
        notification_status = 'READ'
        AND read_at IS NOT NULL
    )
);


-- ==========================================
-- 8. VALID SOFT DELETE STATE
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_delete_state
CHECK (
    (
        is_deleted = FALSE
        AND deleted_at IS NULL
    )
    OR
    (
        is_deleted = TRUE
        AND deleted_at IS NOT NULL
    )
);


-- ==========================================
-- 9. VALID REFERENCE ASSOCIATION
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_reference
CHECK (
    (
        reference_type IS NULL
        AND reference_id IS NULL
    )
    OR
    (
        reference_type IS NOT NULL
        AND CHAR_LENGTH(TRIM(reference_type))
            BETWEEN 1 AND 50
        AND reference_id IS NOT NULL
        AND reference_id > 0
    )
);


-- ==========================================
-- 10. VALID READ TIMESTAMP
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_read_timestamp
CHECK (
    read_at IS NULL
    OR read_at >= created_at
);


-- ==========================================
-- 11. VALID DELETE TIMESTAMP
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_delete_timestamp
CHECK (
    deleted_at IS NULL
    OR deleted_at >= created_at
);


-- ==========================================
-- 12. VALID UPDATE TIMESTAMP
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_update_timestamp
CHECK (
    updated_at >= created_at
);


-- ==========================================
-- 13. VALID ENTITY VERSION
-- ==========================================

ALTER TABLE notifications
ADD CONSTRAINT chk_notification_version
CHECK (
    version >= 0
);