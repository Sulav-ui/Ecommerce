package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentResponse {

    private Long id;

    private String paymentNumber;

    private Long orderId;

    private String orderNumber;

    private PaymentGateway paymentGateway;

    private PaymentMethod paymentMethod;

    private PaymentStatus paymentStatus;

    private BigDecimal amount;

    private BigDecimal paidAmount;

    private BigDecimal refundedAmount;

    private BigDecimal pendingRefundAmount;

    private BigDecimal refundableAmount;

    private String currency;

    private String failureReason;

    private int totalAttempts;

    private List<PaymentTransactionResponse> transactions;

    private List<PaymentRefundResponse> refunds;

    private LocalDateTime paidAt;

    private LocalDateTime failedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime refundedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}