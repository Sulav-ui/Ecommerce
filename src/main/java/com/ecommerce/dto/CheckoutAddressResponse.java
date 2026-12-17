package com.ecommerce.dto;

import com.ecommerce.enums.AddressType;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutAddressResponse {

    private Long addressId;

    private AddressType addressType;

    private String fullName;

    private String phone;

    private String addressLine1;

    private String addressLine2;

    private String city;

    private String state;

    private String postalCode;

    private String country;

    private boolean defaultAddress;

    private boolean selected;

    private boolean valid;

    private String validationMessage;
}