package com.ecommerce.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ShippingCarrier {

    UPS("UPS"),

    FEDEX("FedEx"),

    USPS("United States Postal Service"),

    DHL("DHL Express"),

    AMAZON_LOGISTICS("Amazon Logistics"),

    OTHER("Other");

    private final String displayName;
}