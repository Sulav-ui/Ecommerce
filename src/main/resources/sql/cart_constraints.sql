USE ecommerce_db;

-- ==========================================
-- CART DATABASE CONSTRAINTS
-- ==========================================

-- 1. Cart item quantity must be positive

ALTER TABLE cart_items
ADD CONSTRAINT chk_cart_item_quantity
CHECK (quantity > 0);