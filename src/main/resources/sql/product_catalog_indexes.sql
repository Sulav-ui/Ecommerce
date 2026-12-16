-- ============================================
-- PRODUCT CATALOG INDEXES
-- Database: ecommerce_db
-- MySQL 8.0+
-- ============================================

USE ecommerce_db;


-- ============================================
-- 1. PUBLIC PRODUCT CATALOG
-- ============================================

CREATE INDEX idx_product_catalog_visibility
ON products (
    is_deleted,
    active,
    id
);


-- ============================================
-- 2. PRODUCT CATEGORY FILTERING
-- ============================================

CREATE INDEX idx_product_category_visibility
ON products (
    category_id,
    is_deleted,
    active,
    id
);


-- ============================================
-- 3. PRODUCT BRAND FILTERING
-- ============================================

CREATE INDEX idx_product_brand_visibility
ON products (
    brand,
    is_deleted,
    active
);


-- ============================================
-- 4. PRODUCT PRICE FILTERING
-- ============================================

CREATE INDEX idx_product_catalog_price
ON products (
    is_deleted,
    active,
    price,
    id
);


-- ============================================
-- 5. PRODUCT DISCOUNT FILTERING
-- ============================================

CREATE INDEX idx_product_discount_visibility
ON products (
    is_deleted,
    active,
    discount_active,
    discount_percentage
);


-- ============================================
-- 6. PRODUCT CREATION DATE SORTING
-- ============================================

CREATE INDEX idx_product_catalog_created
ON products (
    is_deleted,
    active,
    created_at,
    id
);


-- ============================================
-- 7. PRODUCT NAME SORTING
-- ============================================

CREATE INDEX idx_product_catalog_name
ON products (
    is_deleted,
    active,
    name,
    id
);


-- ============================================
-- 8. PRODUCT IMAGE DISPLAY ORDER
-- ============================================

CREATE INDEX idx_product_image_display
ON product_images (
    product_id,
    display_order,
    id
);


-- ============================================
-- 9. PRODUCT PRIMARY IMAGE LOOKUP
-- ============================================

CREATE INDEX idx_product_image_primary
ON product_images (
    product_id,
    is_primary
);


-- ============================================
-- 10. CATEGORY VISIBILITY
-- ============================================

CREATE INDEX idx_category_catalog_visibility
ON categories (
    is_deleted,
    active,
    id
);