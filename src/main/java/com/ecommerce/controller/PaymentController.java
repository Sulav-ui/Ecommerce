package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.PaymentInitiationRequest;
import com.ecommerce.dto.PaymentInitiationResponse;
import com.ecommerce.dto.PaymentResponse;

import com.ecommerce.enums.PaymentStatus;

import com.ecommerce.service.PaymentService;
import com.ecommerce.service.PaymentHistoryService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payments")
@PreAuthorize("hasRole('CUSTOMER')")
public class PaymentController {

    private final PaymentService paymentService;

    private final PaymentHistoryService paymentHistoryService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentController(
            PaymentService paymentService,
            PaymentHistoryService paymentHistoryService) {

        this.paymentService = paymentService;

        this.paymentHistoryService = paymentHistoryService;
    }


    // ==========================================
    // 2. INITIATE PAYMENT
    // ==========================================

    @PostMapping("/initiate")
    public ResponseEntity<PaymentInitiationResponse> initiatePayment(
            Authentication authentication,
            @Valid @RequestBody PaymentInitiationRequest request) {

        PaymentInitiationResponse response =
                paymentService.initiatePayment(
                        authentication.getName(),
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET CUSTOMER PAYMENT HISTORY
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<PaymentResponse>> getCustomerPayments(

            Authentication authentication,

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
                paymentHistoryService.getCustomerPayments(
                        authentication.getName(),
                        paymentStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET CUSTOMER PAYMENT BY ID
    // ==========================================

    @GetMapping("/{paymentId}")
    public ResponseEntity<PaymentResponse> getCustomerPaymentById(

            Authentication authentication,

            @PathVariable Long paymentId) {

        PaymentResponse response =
                paymentHistoryService.getCustomerPaymentById(
                        authentication.getName(),
                        paymentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET CUSTOMER PAYMENT BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<PaymentResponse> getCustomerPaymentByOrderId(

            Authentication authentication,

            @PathVariable Long orderId) {

        PaymentResponse response =
                paymentHistoryService.getCustomerPaymentByOrderId(
                        authentication.getName(),
                        orderId
                );

        return ResponseEntity.ok(response);
    }

}