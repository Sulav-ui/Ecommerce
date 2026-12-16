-- ============================================
-- ORDER PRICING CONSTRAINTS
-- Database: ecommerce_db
-- MySQL 8.0.16+
-- ============================================

USE ecommerce_db;


-- ============================================
-- 1. VALID ORIGINAL SUBTOTAL
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_original_subtotal
CHECK (
    original_subtotal IS NOT NULL
    AND original_subtotal >= 0
);


-- ============================================
-- 2. VALID PRODUCT DISCOUNT
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_product_discount
CHECK (
    product_discount_amount IS NOT NULL
    AND product_discount_amount >= 0
    AND product_discount_amount <= original_subtotal
);


-- ============================================
-- 3. VALID DISCOUNTED SUBTOTAL
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_discounted_subtotal
CHECK (
    subtotal IS NOT NULL
    AND subtotal >= 0
    AND subtotal =
        original_subtotal - product_discount_amount
);


-- ============================================
-- 4. VALID COUPON DISCOUNT
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_coupon_discount
CHECK (
    discount_amount IS NOT NULL
    AND discount_amount >= 0
    AND discount_amount <= subtotal
);


-- ============================================
-- 5. VALID COUPON ASSOCIATION
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_coupon_association
CHECK (
    (
        coupon_code IS NULL
        AND discount_amount = 0
    )
    OR
    (
        coupon_code IS NOT NULL
        AND CHAR_LENGTH(TRIM(coupon_code)) > 0
        AND discount_amount > 0
    )
);


-- ============================================
-- 6. VALID TOTAL SAVINGS
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_total_savings
CHECK (
    total_savings IS NOT NULL
    AND total_savings >= 0
    AND total_savings =
        product_discount_amount + discount_amount
    AND total_savings <= original_subtotal
);


-- ============================================
-- 7. VALID SHIPPING CHARGE
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_shipping_nonnegative
CHECK (
    shipping_charge IS NOT NULL
    AND shipping_charge >= 0
);


-- ============================================
-- 8. VALID TAX AMOUNT
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_tax_nonnegative
CHECK (
    tax_amount IS NOT NULL
    AND tax_amount >= 0
);


-- ============================================
-- 9. VALID FINAL ORDER AMOUNT
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_final_amount
CHECK (
    total_amount IS NOT NULL
    AND total_amount >= 0.50
    AND total_amount =
        subtotal
        - discount_amount
        + shipping_charge
        + tax_amount
);


-- ============================================
-- 10. VALID ORDER CURRENCY
-- ============================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_pricing_currency
CHECK (
    currency IS NOT NULL
    AND currency = 'USD'
);