-- ============================================
-- PRODUCT IMAGE CONSTRAINTS
-- Database: ecommerce_db
-- MySQL 8.0.16+
-- ============================================

USE ecommerce_db;


-- ============================================
-- 1. VALID PRODUCT ASSOCIATION
-- ============================================

ALTER TABLE product_images
ADD CONSTRAINT chk_product_image_product
CHECK (
    product_id IS NOT NULL
);


-- ============================================
-- 2. VALID IMAGE URL
-- ============================================

ALTER TABLE product_images
ADD CONSTRAINT chk_product_image_url
CHECK (
    image_url IS NOT NULL
    AND CHAR_LENGTH(TRIM(image_url)) > 0
);


-- ============================================
-- 3. VALID DISPLAY ORDER
-- ============================================

ALTER TABLE product_images
ADD CONSTRAINT chk_product_image_display_order
CHECK (
    display_order IS NOT NULL
    AND display_order >= 0
);


-- ============================================
-- 4. VALID PRIMARY IMAGE FLAG
-- ============================================

ALTER TABLE product_images
ADD CONSTRAINT chk_product_image_primary
CHECK (
    is_primary IS NOT NULL
    AND is_primary IN (0, 1)
);