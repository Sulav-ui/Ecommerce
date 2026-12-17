package com.ecommerce.controller;

import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.PublicConfigurationResponse;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.service.ApplicationSettingService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/configuration")
@RequiredArgsConstructor
public class PublicConfigurationController {

    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ApplicationSettingService
            applicationSettingService;


    // ==========================================
    // 2. GET PUBLIC STORE CONFIGURATION
    // ==========================================

    @GetMapping
    public ResponseEntity<PublicConfigurationResponse>
            getPublicConfiguration() {

        PublicConfigurationResponse response =
                applicationSettingService
                        .getPublicConfiguration();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }


    // ==========================================
    // 3. GET SUPPORTED PAYMENT METHODS
    // ==========================================

    @GetMapping("/payment-methods")
    public ResponseEntity<List<PaymentMethod>>
            getSupportedPaymentMethods() {

        List<PaymentMethod> paymentMethods =
                applicationSettingService
                        .getSupportedPaymentMethods();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(paymentMethods);
    }
}