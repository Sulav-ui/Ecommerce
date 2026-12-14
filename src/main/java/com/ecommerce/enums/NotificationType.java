package com.ecommerce.enums;

public enum NotificationType {

    // Customer notifications
    ACCOUNT_REGISTERED,
    PASSWORD_CHANGED,

    // Order notifications
    ORDER_PLACED,
    ORDER_CONFIRMED,
    ORDER_PROCESSING,
    ORDER_SHIPPED,
    ORDER_OUT_FOR_DELIVERY,
    ORDER_DELIVERED,
    ORDER_CANCELLED,

    // Payment notifications
    PAYMENT_SUCCESS,
    PAYMENT_FAILED,
    PAYMENT_CANCELLED,

    // Refund notifications
    REFUND_INITIATED,
    REFUND_SUCCESS,
    REFUND_FAILED,

    // Inventory notifications
    LOW_STOCK,
    OUT_OF_STOCK,

    // Promotional notifications
    PROMOTION,
    COUPON_AVAILABLE,

    // General notifications
    SYSTEM_NOTIFICATION

}