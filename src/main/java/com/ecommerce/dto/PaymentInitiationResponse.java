package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentTransactionStatus;
import com.ecommerce.enums.OrderStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentInitiationResponse {

    private Long paymentId;

    private String paymentNumber;

    private Long orderId;

    private String orderNumber;

    private Long transactionId;

    private String transactionNumber;

    private int attemptNumber;

    private PaymentGateway paymentGateway;

    private PaymentMethod paymentMethod;

    private PaymentStatus paymentStatus;

    private PaymentTransactionStatus transactionStatus;

    private OrderStatus orderStatus;

    private BigDecimal amount;

    private String currency;

    private String gatewayPaymentIntentId;

    private String clientSecret;

    private String gatewayStatus;

    private boolean paymentRequired;

    private boolean requiresAction;

    private LocalDateTime reservationExpiresAt;

    private String message;

}