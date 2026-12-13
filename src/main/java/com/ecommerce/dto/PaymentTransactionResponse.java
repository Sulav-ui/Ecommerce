package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.PaymentTransactionStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentTransactionResponse {

    private Long id;

    private Long paymentId;

    private String transactionNumber;

    private int attemptNumber;

    private PaymentTransactionStatus transactionStatus;

    private BigDecimal amount;

    private String currency;

    private String gatewayStatus;

    private String failureCode;

    private String failureReason;

    private LocalDateTime processingAt;

    private LocalDateTime succeededAt;

    private LocalDateTime failedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}