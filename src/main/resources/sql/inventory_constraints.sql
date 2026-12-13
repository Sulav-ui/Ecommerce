USE ecommerce_db;

-- ==========================================
-- INVENTORY DATABASE CONSTRAINTS
-- ==========================================

-- 1. Total quantity cannot be negative

ALTER TABLE inventory
ADD CONSTRAINT chk_inventory_total_quantity
CHECK (total_quantity >= 0);


-- 2. Reserved quantity cannot be negative

ALTER TABLE inventory
ADD CONSTRAINT chk_inventory_reserved_quantity
CHECK (reserved_quantity >= 0);


-- 3. Reserved quantity cannot exceed total quantity

ALTER TABLE inventory
ADD CONSTRAINT chk_inventory_reserved_limit
CHECK (reserved_quantity <= total_quantity);


-- 4. Low stock threshold cannot be negative

ALTER TABLE inventory
ADD CONSTRAINT chk_inventory_low_stock_threshold
CHECK (low_stock_threshold >= 0);