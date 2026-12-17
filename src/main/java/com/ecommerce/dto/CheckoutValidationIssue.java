package com.ecommerce.dto;

import com.ecommerce.enums.CheckoutValidationCode;
import com.ecommerce.enums.CheckoutIssueSeverity;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutValidationIssue {

    private CheckoutValidationCode code;

    private CheckoutIssueSeverity severity;

    private String field;

    private String message;

    private Long productId;

    private Long cartItemId;
}