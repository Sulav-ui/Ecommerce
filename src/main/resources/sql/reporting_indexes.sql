-- =============================================
-- E-COMMERCE MANAGEMENT SYSTEM
-- REPORTING AND ANALYTICS INDEXES
-- Database: MySQL 8
--
-- Proposed indexes.
-- Review existing indexes before execution.
-- =============================================

USE ecommerce_db;


-- =============================================
-- 1. ORDER REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_orders_created_status
ON orders (
    created_at,
    order_status
);


CREATE INDEX idx_rpt_orders_placed_at
ON orders (
    placed_at
);


CREATE INDEX idx_rpt_orders_customer_placed
ON orders (
    customer_id,
    placed_at
);


CREATE INDEX idx_rpt_orders_delivered_at
ON orders (
    delivered_at
);


CREATE INDEX idx_rpt_orders_cancelled_at
ON orders (
    cancelled_at
);


CREATE INDEX idx_rpt_orders_shipped_at
ON orders (
    shipped_at
);


-- =============================================
-- 2. ORDER ITEM REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_order_items_product_order
ON order_items (
    product_id,
    order_id
);


-- =============================================
-- 3. PAYMENT REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_payments_currency_created
ON payments (
    currency,
    created_at,
    payment_status
);


-- =============================================
-- 4. PAYMENT TRANSACTION REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_transactions_currency_created
ON payment_transactions (
    currency,
    created_at,
    transaction_status
);


-- =============================================
-- 5. REFUND REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_refunds_currency_status_updated
ON payment_refunds (
    currency,
    refund_status,
    updated_at
);


CREATE INDEX idx_rpt_refunds_currency_created
ON payment_refunds (
    currency,
    created_at,
    refund_status
);


-- =============================================
-- 6. PRODUCT REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_products_deleted_active
ON products (
    is_deleted,
    active
);


CREATE INDEX idx_rpt_products_category_status
ON products (
    category_id,
    is_deleted,
    active
);


-- =============================================
-- 7. CUSTOMER REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_customers_role_created
ON customers (
    role,
    created_at
);


CREATE INDEX idx_rpt_customers_role_active
ON customers (
    role,
    active
);


-- =============================================
-- 8. COUPON REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_coupons_deleted_end
ON coupons (
    is_deleted,
    end_date
);


CREATE INDEX idx_rpt_coupons_deleted_start
ON coupons (
    is_deleted,
    start_date
);


-- =============================================
-- 9. COUPON USAGE REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_coupon_usage_created_status
ON coupon_usages (
    created_at,
    usage_status
);


CREATE INDEX idx_rpt_coupon_usage_status_redeemed
ON coupon_usages (
    usage_status,
    redeemed_at
);


CREATE INDEX idx_rpt_coupon_usage_status_released
ON coupon_usages (
    usage_status,
    released_at
);


-- =============================================
-- 10. REVIEW REPORTING INDEXES
-- =============================================

CREATE INDEX idx_rpt_reviews_status_deleted
ON reviews (
    review_status,
    is_deleted
);


-- =============================================
-- END OF REPORTING INDEXES
-- =============================================