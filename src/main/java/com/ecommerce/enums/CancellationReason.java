package com.ecommerce.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum CancellationReason {

    CHANGED_MIND(
            "Changed my mind",
            true
    ),

    ORDERED_BY_MISTAKE(
            "Ordered by mistake",
            true
    ),

    WRONG_PRODUCT(
            "Selected the wrong product",
            true
    ),

    WRONG_QUANTITY(
            "Selected the wrong quantity",
            true
    ),

    INCORRECT_SHIPPING_ADDRESS(
            "Incorrect shipping address",
            true
    ),

    FOUND_BETTER_PRICE(
            "Found a better price elsewhere",
            true
    ),

    DELIVERY_DELAY(
            "Expected delivery is taking too long",
            true
    ),

    PRODUCT_UNAVAILABLE(
            "Product is unavailable",
            false
    ),

    INVENTORY_ISSUE(
            "Inventory availability issue",
            false
    ),

    PAYMENT_ISSUE(
            "Payment processing issue",
            false
    ),

    FRAUD_SUSPECTED(
            "Suspected fraudulent transaction",
            false
    ),

    OPERATIONAL_ISSUE(
            "Operational processing issue",
            false
    ),

    OTHER(
            "Other reason",
            true
    );


    private final String displayName;

    private final boolean customerSelectable;


    // ==========================================
    // CHECK ADDITIONAL DESCRIPTION REQUIREMENT
    // ==========================================

    public boolean requiresDescription() {

        return this == OTHER;
    }


    // ==========================================
    // CHECK INTERNAL REASON
    // ==========================================

    public boolean isInternalReason() {

        return !customerSelectable;
    }
}