package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderResponse {

    // Order information
    private Long id;

    private String orderNumber;

    // Customer information
    private Long customerId;

    private String customerFirstName;

    private String customerLastName;

    private String customerEmail;

    // Purchased products
    private List<OrderItemResponse> items;

    private int totalItems;

    private long totalQuantity;

    // Shipping address
    private OrderAddressResponse shippingAddress;

    // Pricing information
    private BigDecimal subtotal;

    private String couponCode;

    private BigDecimal discountAmount;

    private BigDecimal shippingCharge;

    private BigDecimal taxAmount;

    private BigDecimal totalAmount;

    private String currency;

    // Order and payment information
    private OrderStatus orderStatus;

    private PaymentStatus paymentStatus;

    private PaymentMethod paymentMethod;

    // Cancellation information
    private boolean cancellationAllowed;

    private String cancellationReason;

    private LocalDateTime cancelledAt;

    // Order lifecycle timestamps
    private LocalDateTime placedAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime processingAt;

    private LocalDateTime shippedAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;

    // Audit timestamps
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}