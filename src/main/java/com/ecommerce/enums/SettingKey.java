package com.ecommerce.enums;

import lombok.Getter;
import lombok.AllArgsConstructor;

@Getter
@AllArgsConstructor
public enum SettingKey {

    // ==========================================
    // 1. GENERAL CONFIGURATION
    // ==========================================

    STORE_NAME(
            SettingCategory.GENERAL,
            SettingDataType.STRING,
            "E-Commerce Store",
            "Display name of the e-commerce store",
            true,
            true
    ),

    STORE_CURRENCY(
            SettingCategory.GENERAL,
            SettingDataType.STRING,
            "USD",
            "Default store currency",
            false,
            true
    ),

    STORE_TIMEZONE(
            SettingCategory.GENERAL,
            SettingDataType.STRING,
            "UTC",
            "Default store timezone",
            false,
            false
    ),

    MAINTENANCE_MODE(
            SettingCategory.GENERAL,
            SettingDataType.BOOLEAN,
            "false",
            "Indicates whether maintenance mode is enabled",
            true,
            true
    ),


    // ==========================================
    // 2. SHIPPING CONFIGURATION
    // ==========================================

    SHIPPING_ENABLED(
            SettingCategory.SHIPPING,
            SettingDataType.BOOLEAN,
            "false",
            "Enable shipping charge calculation",
            true,
            true
    ),

    DEFAULT_SHIPPING_CHARGE(
            SettingCategory.SHIPPING,
            SettingDataType.DECIMAL,
            "5.99",
            "Default shipping charge in USD",
            true,
            true
    ),

    FREE_SHIPPING_ENABLED(
            SettingCategory.SHIPPING,
            SettingDataType.BOOLEAN,
            "true",
            "Enable free shipping for eligible orders",
            true,
            true
    ),

    FREE_SHIPPING_THRESHOLD(
            SettingCategory.SHIPPING,
            SettingDataType.DECIMAL,
            "100.00",
            "Minimum eligible amount for free shipping",
            true,
            true
    ),


    // ==========================================
    // 3. TAX CONFIGURATION
    // ==========================================

    TAX_ENABLED(
            SettingCategory.TAX,
            SettingDataType.BOOLEAN,
            "false",
            "Enable tax calculation during checkout",
            true,
            true
    ),

    DEFAULT_TAX_PERCENTAGE(
            SettingCategory.TAX,
            SettingDataType.DECIMAL,
            "0.00",
            "Default configurable tax percentage",
            true,
            true
    ),

    TAX_ON_SHIPPING(
            SettingCategory.TAX,
            SettingDataType.BOOLEAN,
            "false",
            "Include shipping charges in taxable amount",
            true,
            false
    ),


    // ==========================================
    // 4. PAYMENT CONFIGURATION
    // ==========================================

    CREDIT_CARD_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "true",
            "Enable credit card payments",
            true,
            true
    ),

    DEBIT_CARD_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "true",
            "Enable debit card payments",
            true,
            true
    ),

    CASH_ON_DELIVERY_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "false",
            "Enable cash on delivery payments",
            false,
            true
    ),

    UPI_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "false",
            "Enable UPI payments",
            false,
            true
    ),

    WALLET_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "false",
            "Enable digital wallet payments",
            false,
            true
    ),

    NET_BANKING_ENABLED(
            SettingCategory.PAYMENT,
            SettingDataType.BOOLEAN,
            "false",
            "Enable net banking payments",
            false,
            true
    ),

    MINIMUM_ORDER_AMOUNT(
            SettingCategory.PAYMENT,
            SettingDataType.DECIMAL,
            "0.50",
            "Minimum permitted order amount in USD",
            true,
            true
    ),

    MAXIMUM_ORDER_AMOUNT(
            SettingCategory.PAYMENT,
            SettingDataType.DECIMAL,
            "999999.99",
            "Maximum permitted order amount in USD",
            true,
            true
    ),


    // ==========================================
    // 5. INVENTORY CONFIGURATION
    // ==========================================

    DEFAULT_LOW_STOCK_THRESHOLD(
            SettingCategory.INVENTORY,
            SettingDataType.INTEGER,
            "10",
            "Default low stock threshold for new inventory",
            true,
            false
    ),

    STOCK_RESERVATION_MINUTES(
            SettingCategory.INVENTORY,
            SettingDataType.INTEGER,
            "30",
            "Inventory reservation duration in minutes",
            true,
            false
    ),

    LOW_STOCK_NOTIFICATION_ENABLED(
            SettingCategory.INVENTORY,
            SettingDataType.BOOLEAN,
            "true",
            "Enable low stock notifications",
            true,
            false
    ),

    OUT_OF_STOCK_NOTIFICATION_ENABLED(
            SettingCategory.INVENTORY,
            SettingDataType.BOOLEAN,
            "true",
            "Enable out of stock notifications",
            true,
            false
    ),


    // ==========================================
    // 6. PRODUCT CONFIGURATION
    // ==========================================

    PRODUCT_DISCOUNT_ENABLED(
            SettingCategory.PRODUCT,
            SettingDataType.BOOLEAN,
            "true",
            "Enable product-level discounts",
            true,
            true
    ),

    MAX_PRODUCT_DISCOUNT_PERCENTAGE(
            SettingCategory.PRODUCT,
            SettingDataType.DECIMAL,
            "90.00",
            "Maximum allowed product discount percentage",
            true,
            false
    ),

    MAX_PRODUCT_IMAGES(
            SettingCategory.PRODUCT,
            SettingDataType.INTEGER,
            "10",
            "Maximum number of images per product",
            true,
            false
    ),

    MAX_IMAGE_UPLOAD_SIZE_MB(
            SettingCategory.PRODUCT,
            SettingDataType.INTEGER,
            "5",
            "Maximum image upload size in megabytes",
            true,
            false
    ),

    MINIMUM_PRODUCT_PRICE(
            SettingCategory.PRODUCT,
            SettingDataType.DECIMAL,
            "0.01",
            "Minimum permitted original product price",
            true,
            false
    ),


    // ==========================================
    // 7. CART CONFIGURATION
    // ==========================================

    MAX_CART_ITEMS(
            SettingCategory.CART,
            SettingDataType.INTEGER,
            "50",
            "Maximum number of distinct products in a cart",
            true,
            true
    ),

    MAX_QUANTITY_PER_ITEM(
            SettingCategory.CART,
            SettingDataType.INTEGER,
            "100",
            "Maximum quantity allowed per cart item",
            true,
            true
    ),

    COUPON_ENABLED(
            SettingCategory.CART,
            SettingDataType.BOOLEAN,
            "true",
            "Enable coupon usage during checkout",
            true,
            true
    ),

    CHECKOUT_ENABLED(
            SettingCategory.CART,
            SettingDataType.BOOLEAN,
            "true",
            "Enable customer checkout",
            true,
            true
    );


    // ==========================================
    // CONFIGURATION METADATA
    // ==========================================

    private final SettingCategory category;

    private final SettingDataType dataType;

    private final String defaultValue;

    private final String description;

    private final boolean editable;

    private final boolean publicVisible;
}