-- ============================================
-- HISTORICAL ORDER PRICING BACKFILL
-- Database: ecommerce_db
-- MySQL 8.0+
-- ============================================

USE ecommerce_db;

START TRANSACTION;


-- ============================================
-- 1. BACKFILL HISTORICAL ORDER ITEMS
-- ============================================

UPDATE order_items
SET
    original_unit_price = unit_price,
    discount_percentage = 0.00,
    discount_amount = 0.00,
    original_subtotal = subtotal,
    total_savings = 0.00
WHERE
    original_unit_price IS NULL
    AND discount_percentage IS NULL
    AND discount_amount IS NULL
    AND original_subtotal IS NULL
    AND total_savings IS NULL;


-- ============================================
-- 2. BACKFILL HISTORICAL ORDERS
-- ============================================

UPDATE orders
SET
    original_subtotal = subtotal,
    product_discount_amount = 0.00,
    total_savings = COALESCE(discount_amount, 0.00)
WHERE
    original_subtotal IS NULL
    AND product_discount_amount IS NULL
    AND total_savings IS NULL;


COMMIT;