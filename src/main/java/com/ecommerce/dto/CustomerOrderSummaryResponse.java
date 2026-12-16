package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentMethod;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CustomerOrderSummaryResponse {

    private Long orderId;

    private String orderNumber;

    private BigDecimal subtotal;

    private BigDecimal discountAmount;

    private BigDecimal shippingCharge;

    private BigDecimal taxAmount;

    private BigDecimal totalAmount;

    private String currency;

    private OrderStatus orderStatus;

    private PaymentStatus paymentStatus;

    private PaymentMethod paymentMethod;

    private LocalDateTime placedAt;

    private LocalDateTime deliveredAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime createdAt;

}