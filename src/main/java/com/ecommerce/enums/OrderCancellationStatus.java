package com.ecommerce.enums;

public enum OrderCancellationStatus {

    REQUESTED,

    PROCESSING,

    REFUND_PENDING,

    COMPLETED,

    FAILED,

    REJECTED;


    // ==========================================
    // CHECK TERMINAL STATUS
    // ==========================================

    public boolean isTerminal() {

        return this == COMPLETED
                || this == REJECTED;
    }


    // ==========================================
    // CHECK CANCELLATION IN PROGRESS
    // ==========================================

    public boolean isInProgress() {

        return this == REQUESTED
                || this == PROCESSING
                || this == REFUND_PENDING;
    }


    // ==========================================
    // CHECK RETRY CANDIDATE
    // ==========================================

    public boolean isRetryCandidate() {

        return this == FAILED;
    }


    // ==========================================
    // CHECK SUCCESSFUL CANCELLATION
    // ==========================================

    public boolean isCompleted() {

        return this == COMPLETED;
    }


    // ==========================================
    // CHECK REFUND PENDING
    // ==========================================

    public boolean isRefundPending() {

        return this == REFUND_PENDING;
    }
}