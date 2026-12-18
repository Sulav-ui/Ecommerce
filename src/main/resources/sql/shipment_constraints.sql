-- ============================================================
-- E-COMMERCE MANAGEMENT SYSTEM
-- SHIPMENT DATABASE CONSTRAINTS AND INDEXES
-- Database: MySQL 8
-- ============================================================
--
-- IMPORTANT:
-- This script is prepared for future database migration.
-- Do not execute automatically during application startup.
-- Review existing constraints and indexes before execution.
--
-- ============================================================

USE ecommerce_db;


-- ============================================================
-- 1. SHIPMENT DELIVERY ATTEMPTS
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_delivery_attempts
CHECK (delivery_attempts >= 0);


-- ============================================================
-- 2. SHIPMENT NUMBER VALIDATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_number
CHECK (
    shipment_number IS NOT NULL
    AND CHAR_LENGTH(TRIM(shipment_number)) > 0
);


-- ============================================================
-- 3. SHIPMENT STATUS VALIDATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_status
CHECK (
    shipment_status IN (
        'PENDING',
        'PACKED',
        'SHIPPED',
        'IN_TRANSIT',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELIVERY_FAILED',
        'CANCELLED'
    )
);


-- ============================================================
-- 4. SHIPPING CARRIER VALIDATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_carrier
CHECK (
    shipping_carrier IS NULL
    OR shipping_carrier IN (
        'UPS',
        'FEDEX',
        'USPS',
        'DHL',
        'AMAZON_LOGISTICS',
        'OTHER'
    )
);


-- ============================================================
-- 5. CUSTOM CARRIER NAME VALIDATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_custom_carrier
CHECK (
    (
        shipping_carrier = 'OTHER'
        AND carrier_name IS NOT NULL
        AND CHAR_LENGTH(TRIM(carrier_name)) > 0
    )
    OR
    (
        (
            shipping_carrier IS NULL
            OR shipping_carrier <> 'OTHER'
        )
        AND carrier_name IS NULL
    )
);


-- ============================================================
-- 6. TRACKING NUMBER REQUIRES CARRIER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_tracking_carrier
CHECK (
    tracking_number IS NULL
    OR (
        shipping_carrier IS NOT NULL
        AND CHAR_LENGTH(TRIM(tracking_number)) > 0
    )
);


-- ============================================================
-- 7. TRACKING URL REQUIRES TRACKING NUMBER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_tracking_url
CHECK (
    tracking_url IS NULL
    OR (
        tracking_number IS NOT NULL
        AND tracking_url LIKE 'https://%'
    )
);


-- ============================================================
-- 8. DISPATCHED SHIPMENT TRACKING INFORMATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_dispatch_information
CHECK (
    shipment_status NOT IN (
        'SHIPPED',
        'IN_TRANSIT',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELIVERY_FAILED'
    )
    OR (
        shipping_carrier IS NOT NULL
        AND tracking_number IS NOT NULL
        AND CHAR_LENGTH(TRIM(tracking_number)) > 0
        AND shipped_at IS NOT NULL
    )
);


-- ============================================================
-- 9. PACKED SHIPMENT TIMESTAMP
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_packed_timestamp
CHECK (
    shipment_status NOT IN (
        'PACKED',
        'SHIPPED',
        'IN_TRANSIT',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELIVERY_FAILED'
    )
    OR packed_at IS NOT NULL
);


-- ============================================================
-- 10. IN-TRANSIT TIMESTAMP
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_transit_timestamp
CHECK (
    shipment_status <> 'IN_TRANSIT'
    OR in_transit_at IS NOT NULL
);


-- ============================================================
-- 11. OUT-FOR-DELIVERY TIMESTAMP
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_out_for_delivery
CHECK (
    shipment_status NOT IN (
        'OUT_FOR_DELIVERY',
        'DELIVERY_FAILED',
        'DELIVERED'
    )
    OR (
        out_for_delivery_at IS NOT NULL
        AND delivery_attempts >= 1
    )
);


-- ============================================================
-- 12. DELIVERED SHIPMENT TIMESTAMP
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_delivered_timestamp
CHECK (
    shipment_status <> 'DELIVERED'
    OR delivered_at IS NOT NULL
);


-- ============================================================
-- 13. DELIVERY FAILURE INFORMATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_failure_information
CHECK (
    shipment_status <> 'DELIVERY_FAILED'
    OR (
        delivery_failed_at IS NOT NULL
        AND delivery_failure_reason IS NOT NULL
        AND CHAR_LENGTH(
            TRIM(delivery_failure_reason)
        ) > 0
        AND delivery_attempts >= 1
    )
);


-- ============================================================
-- 14. SHIPMENT CANCELLATION INFORMATION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_cancellation
CHECK (
    shipment_status <> 'CANCELLED'
    OR (
        cancelled_at IS NOT NULL
        AND cancellation_reason IS NOT NULL
        AND CHAR_LENGTH(
            TRIM(cancellation_reason)
        ) >= 3
        AND shipped_at IS NULL
    )
);


-- ============================================================
-- 15. PACKING AND SHIPPING TIMESTAMP ORDER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_packing_shipping_time
CHECK (
    shipped_at IS NULL
    OR (
        packed_at IS NOT NULL
        AND shipped_at >= packed_at
    )
);


-- ============================================================
-- 16. SHIPPING AND TRANSIT TIMESTAMP ORDER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_shipping_transit_time
CHECK (
    in_transit_at IS NULL
    OR (
        shipped_at IS NOT NULL
        AND in_transit_at >= shipped_at
    )
);


-- ============================================================
-- 17. SHIPPING AND OUT-FOR-DELIVERY TIMESTAMP ORDER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_shipping_delivery_time
CHECK (
    out_for_delivery_at IS NULL
    OR (
        shipped_at IS NOT NULL
        AND out_for_delivery_at >= shipped_at
    )
);


-- ============================================================
-- 18. FINAL DELIVERY TIMESTAMP ORDER
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_final_delivery_time
CHECK (
    delivered_at IS NULL
    OR (
        out_for_delivery_at IS NOT NULL
        AND delivered_at >= out_for_delivery_at
    )
);


-- ============================================================
-- 19. SHIPMENT AUDIT TIMESTAMPS
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_audit_timestamps
CHECK (
    updated_at >= created_at
);


-- ============================================================
-- 20. OPTIMISTIC LOCKING VERSION
-- ============================================================

ALTER TABLE shipments
ADD CONSTRAINT chk_shipment_version
CHECK (
    version IS NOT NULL
    AND version >= 0
);


-- ============================================================
-- SHIPMENT TRACKING HISTORY CONSTRAINTS
-- ============================================================


-- ============================================================
-- 21. TRACKING HISTORY DELIVERY ATTEMPT
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_delivery_attempt
CHECK (
    delivery_attempt >= 0
);


-- ============================================================
-- 22. TRACKING HISTORY DESCRIPTION
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_description
CHECK (
    description IS NOT NULL
    AND CHAR_LENGTH(TRIM(description)) > 0
);


-- ============================================================
-- 23. TRACKING HISTORY OPERATOR
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_updated_by
CHECK (
    updated_by IS NOT NULL
    AND CHAR_LENGTH(TRIM(updated_by)) > 0
);


-- ============================================================
-- 24. TRACKING HISTORY STATUS
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_shipment_status
CHECK (
    shipment_status IN (
        'PENDING',
        'PACKED',
        'SHIPPED',
        'IN_TRANSIT',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELIVERY_FAILED',
        'CANCELLED'
    )
);


-- ============================================================
-- 25. TRACKING HISTORY PREVIOUS STATUS
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_previous_status
CHECK (
    previous_status IS NULL
    OR previous_status IN (
        'PENDING',
        'PACKED',
        'SHIPPED',
        'IN_TRANSIT',
        'OUT_FOR_DELIVERY',
        'DELIVERED',
        'DELIVERY_FAILED',
        'CANCELLED'
    )
);


-- ============================================================
-- 26. TRACKING HISTORY DELIVERY FAILURE REASON
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_failure_reason
CHECK (
    shipment_status <> 'DELIVERY_FAILED'
    OR (
        failure_reason IS NOT NULL
        AND CHAR_LENGTH(TRIM(failure_reason)) > 0
    )
);


-- ============================================================
-- 27. TRACKING HISTORY CANCELLATION REASON
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_cancellation_reason
CHECK (
    shipment_status <> 'CANCELLED'
    OR (
        cancellation_reason IS NOT NULL
        AND CHAR_LENGTH(TRIM(cancellation_reason)) > 0
    )
);


-- ============================================================
-- 28. TRACKING HISTORY CUSTOMER VISIBILITY
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_customer_visibility
CHECK (
    customer_visible IS NOT NULL
    AND customer_visible IN (0, 1)
);


-- ============================================================
-- 29. TRACKING HISTORY EVENT TIMESTAMPS
-- ============================================================

ALTER TABLE shipment_tracking_history
ADD CONSTRAINT chk_tracking_event_timestamp
CHECK (
    event_time IS NOT NULL
    AND created_at IS NOT NULL
    AND created_at >= event_time
);


-- ============================================================
-- SHIPMENT PERFORMANCE INDEXES
-- ============================================================


-- ============================================================
-- 30. SHIPMENT STATUS AND CARRIER
-- ============================================================

CREATE INDEX idx_shipment_status_carrier
ON shipments (
    shipment_status,
    shipping_carrier
);


-- ============================================================
-- 31. SHIPMENT STATUS AND ESTIMATED DELIVERY
-- ============================================================

CREATE INDEX idx_shipment_status_estimated_delivery
ON shipments (
    shipment_status,
    estimated_delivery_date
);


-- ============================================================
-- 32. SHIPMENT STATUS AND CREATION DATE
-- ============================================================

CREATE INDEX idx_shipment_status_created
ON shipments (
    shipment_status,
    created_at
);


-- ============================================================
-- 33. SHIPMENT DELIVERY REPORTING
-- ============================================================

CREATE INDEX idx_shipment_delivered_at
ON shipments (
    delivered_at
);


-- ============================================================
-- 34. SHIPMENT DISPATCH REPORTING
-- ============================================================

CREATE INDEX idx_shipment_shipped_at
ON shipments (
    shipped_at
);


-- ============================================================
-- 35. SHIPMENT DELIVERY ATTEMPTS
-- ============================================================

CREATE INDEX idx_shipment_delivery_attempts
ON shipments (
    delivery_attempts
);


-- ============================================================
-- TRACKING HISTORY PERFORMANCE INDEXES
-- ============================================================


-- ============================================================
-- 36. COMPLETE SHIPMENT TRACKING HISTORY
-- ============================================================

CREATE INDEX idx_tracking_shipment_event_time
ON shipment_tracking_history (
    shipment_id,
    event_time DESC,
    id DESC
);


-- ============================================================
-- 37. CUSTOMER-VISIBLE TRACKING HISTORY
-- ============================================================

CREATE INDEX idx_tracking_customer_visible_event
ON shipment_tracking_history (
    shipment_id,
    customer_visible,
    event_time DESC,
    id DESC
);


-- ============================================================
-- 38. SHIPMENT STATUS HISTORY
-- ============================================================

CREATE INDEX idx_tracking_shipment_status_event
ON shipment_tracking_history (
    shipment_id,
    shipment_status,
    event_time DESC,
    id DESC
);


-- ============================================================
-- 39. TRACKING EVENT REPORTING
-- ============================================================

CREATE INDEX idx_tracking_event_time
ON shipment_tracking_history (
    event_time
);


-- ============================================================
-- END OF SHIPMENT DATABASE CONSTRAINTS
-- ============================================================