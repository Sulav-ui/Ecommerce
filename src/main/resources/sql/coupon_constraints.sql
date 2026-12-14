USE ecommerce_db;

-- ==========================================
-- 1. COUPON DISCOUNT TYPE
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_discount_type
CHECK (
    discount_type IN (
        'PERCENTAGE',
        'FIXED_AMOUNT'
    )
);


-- ==========================================
-- 2. POSITIVE DISCOUNT VALUE
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_discount_value
CHECK (discount_value > 0);


-- ==========================================
-- 3. PERCENTAGE DISCOUNT LIMIT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_percentage
CHECK (
    discount_type <> 'PERCENTAGE'
    OR discount_value <= 100
);


-- ==========================================
-- 4. MINIMUM ORDER AMOUNT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_minimum_order
CHECK (minimum_order_amount >= 0);


-- ==========================================
-- 5. MAXIMUM DISCOUNT AMOUNT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_maximum_discount
CHECK (
    maximum_discount_amount IS NULL
    OR (
        maximum_discount_amount > 0
        AND discount_type = 'PERCENTAGE'
    )
);


-- ==========================================
-- 6. TOTAL USAGE LIMIT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_usage_limit
CHECK (
    usage_limit IS NULL
    OR usage_limit > 0
);


-- ==========================================
-- 7. PER CUSTOMER LIMIT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_customer_limit
CHECK (
    per_customer_limit IS NULL
    OR per_customer_limit > 0
);


-- ==========================================
-- 8. CUSTOMER LIMIT VS TOTAL LIMIT
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_limit_consistency
CHECK (
    usage_limit IS NULL
    OR per_customer_limit IS NULL
    OR per_customer_limit <= usage_limit
);


-- ==========================================
-- 9. COUPON VALIDITY PERIOD
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_validity_period
CHECK (end_date > start_date);


-- ==========================================
-- 10. COUPON CODE LENGTH
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_code_length
CHECK (
    CHAR_LENGTH(TRIM(code)) BETWEEN 3 AND 50
);


-- ==========================================
-- 11. COUPON SOFT DELETE CONSISTENCY
-- ==========================================

ALTER TABLE coupons
ADD CONSTRAINT chk_coupon_soft_delete
CHECK (
    (
        is_deleted = 0
        AND deleted_at IS NULL
    )
    OR
    (
        is_deleted = 1
        AND active = 0
        AND deleted_at IS NOT NULL
    )
);


-- ==========================================
-- 12. COUPON USAGE STATUS
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_coupon_usage_status
CHECK (
    usage_status IN (
        'RESERVED',
        'REDEEMED',
        'RELEASED'
    )
);


-- ==========================================
-- 13. COUPON USAGE DISCOUNT TYPE
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_discount_type
CHECK (
    discount_type IN (
        'PERCENTAGE',
        'FIXED_AMOUNT'
    )
);


-- ==========================================
-- 14. COUPON USAGE DISCOUNT VALUE
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_discount_value
CHECK (
    discount_value > 0
    AND (
        discount_type <> 'PERCENTAGE'
        OR discount_value <= 100
    )
);


-- ==========================================
-- 15. ORDER SUBTOTAL
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_order_subtotal
CHECK (order_subtotal > 0);


-- ==========================================
-- 16. APPLIED DISCOUNT AMOUNT
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_discount_amount
CHECK (
    discount_amount > 0
    AND discount_amount <= order_subtotal
);


-- ==========================================
-- 17. COUPON USAGE LIFECYCLE
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_lifecycle
CHECK (
    (
        usage_status = 'RESERVED'
        AND redeemed_at IS NULL
        AND released_at IS NULL
        AND release_reason IS NULL
    )
    OR
    (
        usage_status = 'REDEEMED'
        AND redeemed_at IS NOT NULL
        AND released_at IS NULL
        AND release_reason IS NULL
    )
    OR
    (
        usage_status = 'RELEASED'
        AND redeemed_at IS NULL
        AND released_at IS NOT NULL
        AND release_reason IS NOT NULL
        AND CHAR_LENGTH(TRIM(release_reason)) > 0
    )
);


-- ==========================================
-- 18. REDEMPTION TIMESTAMP
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_redemption_time
CHECK (
    redeemed_at IS NULL
    OR redeemed_at >= reserved_at
);


-- ==========================================
-- 19. RELEASE TIMESTAMP
-- ==========================================

ALTER TABLE coupon_usages
ADD CONSTRAINT chk_usage_release_time
CHECK (
    released_at IS NULL
    OR released_at >= reserved_at
);


-- ==========================================
-- 20. ORDER COUPON PRICING CONSISTENCY
-- ==========================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_coupon_discount
CHECK (
    (
        coupon_code IS NULL
        AND discount_amount = 0
    )
    OR
    (
        coupon_code IS NOT NULL
        AND CHAR_LENGTH(TRIM(coupon_code)) BETWEEN 3 AND 50
        AND discount_amount > 0
        AND discount_amount <= subtotal
    )
);