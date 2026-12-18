package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.ShipmentStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CancellationEligibilityResponse {


    // ==========================================
    // 1. ORDER INFORMATION
    // ==========================================

    private Long orderId;

    private String orderNumber;

    private OrderStatus orderStatus;

    private PaymentStatus paymentStatus;


    // ==========================================
    // 2. CANCELLATION ELIGIBILITY
    // ==========================================

    private boolean cancellationAllowed;

    private boolean paidOrder;

    private boolean refundRequired;

    private boolean inventoryRestorationRequired;

    private boolean shipmentCancellationRequired;

    private String eligibilityMessage;

    private List<String> rejectionReasons =
            new ArrayList<>();


    // ==========================================
    // 3. FINANCIAL INFORMATION
    // ==========================================

    private BigDecimal orderTotal =
            BigDecimal.ZERO;

    private BigDecimal paidAmount =
            BigDecimal.ZERO;

    private BigDecimal previouslyRefundedAmount =
            BigDecimal.ZERO;

    private BigDecimal pendingRefundAmount =
            BigDecimal.ZERO;

    private BigDecimal estimatedRefundAmount =
            BigDecimal.ZERO;

    private String currency = "USD";


    // ==========================================
    // 4. SHIPMENT INFORMATION
    // ==========================================

    private boolean shipmentExists;

    private Long shipmentId;

    private String shipmentNumber;

    private ShipmentStatus shipmentStatus;

    private boolean shipmentDispatched;

    private boolean shipmentCancellationAllowed;


    // ==========================================
    // 5. EXISTING CANCELLATION INFORMATION
    // ==========================================

    private boolean cancellationExists;

    private Long cancellationId;

    private String cancellationNumber;

    private OrderCancellationStatus cancellationStatus;

    private boolean cancellationInProgress;

    private boolean cancellationCompleted;

    private boolean dispatchBlocked;


    // ==========================================
    // 6. AVAILABLE CANCELLATION REASONS
    // ==========================================

    private List<CancellationReason> availableReasons =
            new ArrayList<>();


    // ==========================================
    // 7. RETURN ELIGIBILITY INFORMATION
    // ==========================================

    private boolean returnRequired;


    // ==========================================
    // 8. RESPONSE TIMESTAMP
    // ==========================================

    private LocalDateTime checkedAt;

}