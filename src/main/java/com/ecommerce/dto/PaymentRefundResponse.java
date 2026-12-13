package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.RefundStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentRefundResponse {

    private Long id;

    private Long paymentId;

    private Long paymentTransactionId;

    private String refundNumber;

    private BigDecimal amount;

    private String currency;

    private RefundStatus refundStatus;

    private String refundReason;

    private String gatewayStatus;

    private String failureCode;

    private String failureReason;

    private LocalDateTime processedAt;

    private LocalDateTime refundedAt;

    private LocalDateTime failedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}