package com.ecommerce.dto;

import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentGateway;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPaymentMethodResponse {

    private PaymentMethod paymentMethod;

    private PaymentGateway paymentGateway;

    private String displayName;

    private String description;

    private boolean configured;

    private boolean gatewayAvailable;

    private boolean available;

    private boolean selected;

    private boolean requiresOnlinePayment;

    private String unavailableReason;
}