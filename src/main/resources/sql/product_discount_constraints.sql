-- ============================================
-- PRODUCT DISCOUNT CONSTRAINTS
-- Database: ecommerce_db
-- MySQL 8.0.16+
-- ============================================

USE ecommerce_db;


-- ============================================
-- 1. VALID PRODUCT PRICE
-- ============================================

ALTER TABLE products
ADD CONSTRAINT chk_product_price_positive
CHECK (
    price IS NOT NULL
    AND price >= 0.01
);


-- ============================================
-- 2. VALID DISCOUNT PERCENTAGE
-- ============================================

ALTER TABLE products
ADD CONSTRAINT chk_product_discount_percentage
CHECK (
    discount_percentage IS NOT NULL
    AND discount_percentage >= 0
    AND discount_percentage <= 90
);


-- ============================================
-- 3. VALID DISCOUNT ACTIVE FLAG
-- ============================================

ALTER TABLE products
ADD CONSTRAINT chk_product_discount_active
CHECK (
    discount_active IS NOT NULL
    AND discount_active IN (0, 1)
);


-- ============================================
-- 4. ACTIVE DISCOUNT MUST BE POSITIVE
-- ============================================

ALTER TABLE products
ADD CONSTRAINT chk_product_active_discount_value
CHECK (
    discount_active = 0
    OR discount_percentage > 0
);


-- ============================================
-- 5. VALID DISCOUNT DATE RANGE
-- ============================================

ALTER TABLE products
ADD CONSTRAINT chk_product_discount_dates
CHECK (
    discount_start_date IS NULL
    OR discount_end_date IS NULL
    OR discount_end_date > discount_start_date
);