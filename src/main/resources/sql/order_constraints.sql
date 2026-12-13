USE ecommerce_db;

-- ==========================================
-- 1. ORDER MONETARY CONSTRAINTS
-- ==========================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_subtotal
CHECK (subtotal >= 0);

ALTER TABLE orders
ADD CONSTRAINT chk_order_discount
CHECK (discount_amount >= 0);

ALTER TABLE orders
ADD CONSTRAINT chk_order_shipping
CHECK (shipping_charge >= 0);

ALTER TABLE orders
ADD CONSTRAINT chk_order_tax
CHECK (tax_amount >= 0);

ALTER TABLE orders
ADD CONSTRAINT chk_order_total
CHECK (total_amount >= 0);


-- ==========================================
-- 2. ORDER PRICING CONSISTENCY
-- ==========================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_discount_limit
CHECK (discount_amount <= subtotal);

ALTER TABLE orders
ADD CONSTRAINT chk_order_total_calculation
CHECK (
    total_amount =
        subtotal
        - discount_amount
        + shipping_charge
        + tax_amount
);


-- ==========================================
-- 3. ORDER ITEM CONSTRAINTS
-- ==========================================

ALTER TABLE order_items
ADD CONSTRAINT chk_order_item_quantity
CHECK (quantity > 0);

ALTER TABLE order_items
ADD CONSTRAINT chk_order_item_unit_price
CHECK (unit_price >= 0);

ALTER TABLE order_items
ADD CONSTRAINT chk_order_item_subtotal
CHECK (subtotal >= 0);

ALTER TABLE order_items
ADD CONSTRAINT chk_order_item_calculation
CHECK (subtotal = unit_price * quantity);


-- ==========================================
-- 4. STOCK RESERVATION CONSTRAINTS
-- ==========================================

ALTER TABLE stock_reservations
ADD CONSTRAINT chk_reservation_quantity
CHECK (quantity > 0);

ALTER TABLE stock_reservations
ADD CONSTRAINT chk_reservation_expiration
CHECK (expires_at > created_at);


-- ==========================================
-- 5. RESERVATION LIFECYCLE CONSTRAINTS
-- ==========================================

ALTER TABLE stock_reservations
ADD CONSTRAINT chk_reservation_lifecycle
CHECK (
    (
        reservation_status = 'RESERVED'
        AND confirmed_at IS NULL
        AND released_at IS NULL
        AND release_reason IS NULL
    )
    OR
    (
        reservation_status = 'CONFIRMED'
        AND confirmed_at IS NOT NULL
        AND released_at IS NULL
        AND release_reason IS NULL
    )
    OR
    (
        reservation_status = 'RELEASED'
        AND released_at IS NOT NULL
        AND confirmed_at IS NULL
        AND release_reason IS NOT NULL
    )
);


-- ==========================================
-- 6. ORDER CANCELLATION CONSTRAINTS
-- ==========================================

ALTER TABLE orders
ADD CONSTRAINT chk_order_cancellation
CHECK (
    (
        order_status = 'CANCELLED'
        AND cancelled_at IS NOT NULL
        AND cancellation_reason IS NOT NULL
    )
    OR
    (
        order_status <> 'CANCELLED'
        AND cancelled_at IS NULL
        AND cancellation_reason IS NULL
    )
);