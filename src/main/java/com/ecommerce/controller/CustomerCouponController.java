package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.CouponValidationRequest;
import com.ecommerce.dto.CouponValidationResponse;
import com.ecommerce.dto.CouponUsageResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.CouponUsageStatus;

import com.ecommerce.service.CouponService;
import com.ecommerce.service.CouponUsageService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers/coupons")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerCouponController {

    private final CouponService couponService;

    private final CouponUsageService couponUsageService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CustomerCouponController(
            CouponService couponService,
            CouponUsageService couponUsageService) {

        this.couponService = couponService;

        this.couponUsageService = couponUsageService;
    }


    // ==========================================
    // 2. VALIDATE COUPON
    // ==========================================

    @PostMapping("/validate")
    public ResponseEntity<CouponValidationResponse>
            validateCoupon(

            Authentication authentication,

            @Valid
            @RequestBody
            CouponValidationRequest request) {

        CouponValidationResponse response =
                couponService.validateCoupon(

                        authentication.getName(),

                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET CUSTOMER COUPON HISTORY
    // ==========================================

    @GetMapping("/history")
    public ResponseEntity<PageResponse<CouponUsageResponse>>
            getCustomerCouponHistory(

            Authentication authentication,

            @RequestParam(required = false)
            CouponUsageStatus usageStatus,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            @RequestParam(defaultValue = "createdAt")
            String sortBy,

            @RequestParam(defaultValue = "desc")
            String sortDirection) {

        PageResponse<CouponUsageResponse> response =
                couponUsageService.getCustomerCouponHistory(

                        authentication.getName(),

                        usageStatus,

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET COUPON ASSOCIATED WITH ORDER
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<CouponUsageResponse>
            getCustomerOrderCoupon(

            Authentication authentication,

            @PathVariable
            Long orderId) {

        CouponUsageResponse response =
                couponUsageService.getCustomerOrderCoupon(

                        authentication.getName(),

                        orderId
                );

        return ResponseEntity.ok(response);
    }

}