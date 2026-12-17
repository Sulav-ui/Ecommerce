package com.ecommerce.controller;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.CheckoutAddressResponse;
import com.ecommerce.dto.CheckoutPaymentMethodResponse;
import com.ecommerce.dto.CheckoutPreviewRequest;
import com.ecommerce.dto.CheckoutPreviewResponse;
import com.ecommerce.dto.CheckoutValidationResponse;

import com.ecommerce.service.CheckoutPreviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/checkout")
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutController {

    private final CheckoutPreviewService checkoutPreviewService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CheckoutController(
            CheckoutPreviewService checkoutPreviewService) {

        this.checkoutPreviewService =
                checkoutPreviewService;
    }


    // ==========================================
    // 2. GENERATE CHECKOUT PREVIEW
    // ==========================================

    @PostMapping("/preview")
    public ResponseEntity<CheckoutPreviewResponse> previewCheckout(
            @Valid @RequestBody CheckoutPreviewRequest request,
            Authentication authentication) {

        CheckoutPreviewResponse response =
                checkoutPreviewService.previewCheckout(
                        authentication.getName(),
                        request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }


    // ==========================================
    // 3. VALIDATE CHECKOUT
    // ==========================================

    @PostMapping("/validate")
    public ResponseEntity<CheckoutValidationResponse> validateCheckout(
            @Valid @RequestBody CheckoutPreviewRequest request,
            Authentication authentication) {

        CheckoutValidationResponse response =
                checkoutPreviewService.validateCheckout(
                        authentication.getName(),
                        request);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }


    // ==========================================
    // 4. GET CUSTOMER SHIPPING ADDRESSES
    // ==========================================

    @GetMapping("/addresses")
    public ResponseEntity<List<CheckoutAddressResponse>> getAvailableAddresses(
            Authentication authentication) {

        List<CheckoutAddressResponse> response =
                checkoutPreviewService.getAvailableAddresses(
                        authentication.getName());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }


    // ==========================================
    // 5. GET AVAILABLE PAYMENT METHODS
    // ==========================================

    @GetMapping("/payment-methods")
    public ResponseEntity<List<CheckoutPaymentMethodResponse>> getPaymentMethods(
            Authentication authentication) {

        List<CheckoutPaymentMethodResponse> response =
                checkoutPreviewService.getPaymentMethods(
                        authentication.getName());

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }
}