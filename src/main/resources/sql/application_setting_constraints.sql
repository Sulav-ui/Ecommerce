-- =====================================================
-- E-COMMERCE MANAGEMENT SYSTEM
-- APPLICATION CONFIGURATION CONSTRAINTS
-- Database: ecommerce_db
-- MySQL 8+
-- =====================================================

USE ecommerce_db;


-- =====================================================
-- 1. VALIDATE SETTING KEY
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_key
CHECK (
    setting_key IS NOT NULL
    AND CHAR_LENGTH(TRIM(setting_key)) > 0
);


-- =====================================================
-- 2. VALIDATE SETTING VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_value
CHECK (
    setting_value IS NOT NULL
    AND CHAR_LENGTH(TRIM(setting_value)) > 0
);


-- =====================================================
-- 3. VALIDATE DEFAULT VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_default_value
CHECK (
    default_value IS NOT NULL
    AND CHAR_LENGTH(TRIM(default_value)) > 0
);


-- =====================================================
-- 4. VALIDATE SETTING CATEGORY
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_category
CHECK (
    category IS NOT NULL
    AND category IN (
        'GENERAL',
        'SHIPPING',
        'TAX',
        'PAYMENT',
        'INVENTORY',
        'PRODUCT',
        'CART'
    )
);


-- =====================================================
-- 5. VALIDATE SETTING DATA TYPE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_data_type
CHECK (
    data_type IS NOT NULL
    AND data_type IN (
        'STRING',
        'INTEGER',
        'DECIMAL',
        'BOOLEAN'
    )
);


-- =====================================================
-- 6. VALIDATE BOOLEAN SETTING VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_boolean_value
CHECK (
    data_type <> 'BOOLEAN'
    OR BINARY setting_value IN ('true', 'false')
);


-- =====================================================
-- 7. VALIDATE BOOLEAN DEFAULT VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_boolean_default
CHECK (
    data_type <> 'BOOLEAN'
    OR BINARY default_value IN ('true', 'false')
);


-- =====================================================
-- 8. VALIDATE INTEGER SETTING VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_integer_value
CHECK (
    data_type <> 'INTEGER'
    OR REGEXP_LIKE(setting_value, '^[0-9]+$', 'c')
);


-- =====================================================
-- 9. VALIDATE INTEGER DEFAULT VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_integer_default
CHECK (
    data_type <> 'INTEGER'
    OR REGEXP_LIKE(default_value, '^[0-9]+$', 'c')
);


-- =====================================================
-- 10. VALIDATE DECIMAL SETTING VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_decimal_value
CHECK (
    data_type <> 'DECIMAL'
    OR REGEXP_LIKE(
        setting_value,
        '^[0-9]+([.][0-9]{1,2})?$',
        'c'
    )
);


-- =====================================================
-- 11. VALIDATE DECIMAL DEFAULT VALUE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_decimal_default
CHECK (
    data_type <> 'DECIMAL'
    OR REGEXP_LIKE(
        default_value,
        '^[0-9]+([.][0-9]{1,2})?$',
        'c'
    )
);


-- =====================================================
-- 12. VALIDATE EDITABLE FLAG
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_editable
CHECK (
    editable IS NOT NULL
    AND editable IN (0, 1)
);


-- =====================================================
-- 13. VALIDATE PUBLIC VISIBILITY FLAG
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_public_visible
CHECK (
    public_visible IS NOT NULL
    AND public_visible IN (0, 1)
);


-- =====================================================
-- 14. VALIDATE OPTIMISTIC LOCK VERSION
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_version
CHECK (
    version IS NOT NULL
    AND version >= 0
);


-- =====================================================
-- 15. VALIDATE CREATION TIMESTAMP
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_created_at
CHECK (
    created_at IS NOT NULL
);


-- =====================================================
-- 16. VALIDATE UPDATE TIMESTAMP
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_updated_at
CHECK (
    updated_at IS NOT NULL
    AND updated_at >= created_at
);


-- =====================================================
-- 17. PROTECT STORE CURRENCY
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_store_currency
CHECK (
    setting_key <> 'STORE_CURRENCY'
    OR (
        BINARY setting_value = 'USD'
        AND editable = 0
    )
);


-- =====================================================
-- 18. PROTECT STORE TIMEZONE
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_store_timezone
CHECK (
    setting_key <> 'STORE_TIMEZONE'
    OR (
        BINARY setting_value = 'UTC'
        AND editable = 0
    )
);


-- =====================================================
-- 19. PROTECT UNSUPPORTED PAYMENT METHODS
-- =====================================================

ALTER TABLE application_settings
ADD CONSTRAINT chk_app_setting_unsupported_payment
CHECK (
    setting_key NOT IN (
        'CASH_ON_DELIVERY_ENABLED',
        'UPI_ENABLED',
        'WALLET_ENABLED',
        'NET_BANKING_ENABLED'
    )
    OR (
        BINARY setting_value = 'false'
        AND editable = 0
    )
);


-- =====================================================
-- END OF APPLICATION CONFIGURATION CONSTRAINTS
-- =====================================================