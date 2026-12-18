package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;


@Getter
@Setter
public class OrderResponse {

    // ==========================================
    // 1. ORDER INFORMATION
    // ==========================================

    private Long id;

    private String orderNumber;


    // ==========================================
    // 2. CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;

    private String customerFirstName;

    private String customerLastName;

    private String customerEmail;


    // ==========================================
    // 3. PURCHASED PRODUCTS
    // ==========================================

    private List<OrderItemResponse> items;

    private int totalItems;

    private long totalQuantity;


    // ==========================================
    // 4. SHIPPING ADDRESS
    // ==========================================

    private OrderAddressResponse shippingAddress;


    // ==========================================
    // 5. PRODUCT PRICING INFORMATION
    // ==========================================

    // Merchandise total before product discounts
    private BigDecimal originalSubtotal;

    // Total savings from product discounts
    private BigDecimal productDiscountAmount;

    // Merchandise total after product discounts
    private BigDecimal subtotal;

    // Whether product discounts were applied
    private boolean productDiscountApplied;


    // ==========================================
    // 6. COUPON DISCOUNT INFORMATION
    // ==========================================

    private String couponCode;

    // Coupon discount only
    private BigDecimal discountAmount;

    private boolean couponDiscountApplied;


    // ==========================================
    // 7. SHIPPING AND TAX INFORMATION
    // ==========================================

    private BigDecimal shippingCharge;

    private BigDecimal taxAmount;


    // ==========================================
    // 8. FINAL PRICING INFORMATION
    // ==========================================

    // Combined product and coupon savings
    private BigDecimal totalSavings;

    // Final amount payable by customer
    private BigDecimal totalAmount;

    private String currency;


    // ==========================================
    // 9. ORDER AND PAYMENT INFORMATION
    // ==========================================

    private OrderStatus orderStatus;

    private PaymentStatus paymentStatus;

    private PaymentMethod paymentMethod;


    // ==========================================
    // 10. CANCELLATION INFORMATION
    // ==========================================

    private boolean cancellationAllowed;

    private String cancellationReason;

    private LocalDateTime cancelledAt;


    // ==========================================
    // 11. ORDER LIFECYCLE TIMESTAMPS
    // ==========================================

    private LocalDateTime placedAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime processingAt;

    private LocalDateTime shippedAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;


    // ==========================================
    // 12. AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
    
 // ==========================================
 // SHIPMENT INFORMATION
 // ==========================================

	 private Long shipmentId;
	
	 private String shipmentNumber;
	
	 private ShipmentStatus shipmentStatus;
	
	 private ShippingCarrier shippingCarrier;
	
	 private String trackingNumber;
	
	 private String trackingUrl;
	
	 private LocalDate estimatedDeliveryDate;
	
	 private boolean shipmentAvailable;

}