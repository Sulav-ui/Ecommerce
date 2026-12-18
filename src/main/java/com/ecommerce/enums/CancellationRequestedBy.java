package com.ecommerce.enums;

public enum CancellationRequestedBy {

    CUSTOMER,

    ADMIN,

    SYSTEM;


    // ==========================================
    // CHECK CUSTOMER REQUEST
    // ==========================================

    public boolean isCustomerRequest() {

        return this == CUSTOMER;
    }


    // ==========================================
    // CHECK ADMIN REQUEST
    // ==========================================

    public boolean isAdminRequest() {

        return this == ADMIN;
    }


    // ==========================================
    // CHECK SYSTEM REQUEST
    // ==========================================

    public boolean isSystemRequest() {

        return this == SYSTEM;
    }
}