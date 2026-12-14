package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.PaymentResponse;
import com.ecommerce.dto.PaymentRefundResponse;
import com.ecommerce.dto.RefundRequest;

import com.ecommerce.enums.PaymentStatus;

import com.ecommerce.service.PaymentHistoryService;
import com.ecommerce.service.RefundService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/payments")
@PreAuthorize("hasRole('ADMIN')")
public class PaymentAdminController {

    private final PaymentHistoryService paymentHistoryService;

    private final RefundService refundService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentAdminController(
            PaymentHistoryService paymentHistoryService,
            RefundService refundService) {

        this.paymentHistoryService = paymentHistoryService;

        this.refundService = refundService;
    }


    // ==========================================
    // 2. GET ALL PAYMENTS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<PaymentResponse>> getAllPayments(

            @RequestParam(required = false)
            PaymentStatus paymentStatus,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            @RequestParam(defaultValue = "createdAt")
            String sortBy,

            @RequestParam(defaultValue = "desc")
            String sortDirection) {

        PageResponse<PaymentResponse> response =
                paymentHistoryService.getAllPayments(
                        paymentStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET PAYMENT BY ID
    // ==========================================

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getPaymentById(

            @PathVariable Long paymentId) {

        PaymentResponse response =
                paymentHistoryService.getPaymentById(
                        paymentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET PAYMENT BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<PaymentResponse> getPaymentByOrderId(

            @PathVariable Long orderId) {

        PaymentResponse response =
                paymentHistoryService.getPaymentByOrderId(
                        orderId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET PAYMENT BY PAYMENT NUMBER
    // ==========================================

    @GetMapping("/number/{paymentNumber}")
    public ResponseEntity<PaymentResponse> getPaymentByNumber(

            @PathVariable String paymentNumber) {

        PaymentResponse response =
                paymentHistoryService.getPaymentByNumber(
                        paymentNumber
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. INITIATE PAYMENT REFUND
    // ==========================================

    @PostMapping("/{paymentId}/refunds")
    public ResponseEntity<PaymentRefundResponse> initiateRefund(

            Authentication authentication,

            @PathVariable Long paymentId,

            @Valid @RequestBody RefundRequest request) {

        PaymentRefundResponse response =
                refundService.initiateRefund(
                        paymentId,
                        request,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }

}