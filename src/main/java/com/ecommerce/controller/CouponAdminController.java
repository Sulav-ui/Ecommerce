package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.CouponRequest;
import com.ecommerce.dto.UpdateCouponRequest;
import com.ecommerce.dto.CouponResponse;
import com.ecommerce.dto.CouponUsageResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.DiscountType;
import com.ecommerce.enums.CouponUsageStatus;

import com.ecommerce.service.CouponService;
import com.ecommerce.service.CouponUsageService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/coupons")
@PreAuthorize("hasRole('ADMIN')")
public class CouponAdminController {

    private final CouponService couponService;

    private final CouponUsageService couponUsageService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CouponAdminController(
            CouponService couponService,
            CouponUsageService couponUsageService) {

        this.couponService = couponService;

        this.couponUsageService = couponUsageService;
    }


    // ==========================================
    // 2. CREATE COUPON
    // ==========================================

    @PostMapping
    public ResponseEntity<CouponResponse> createCoupon(

            @Valid
            @RequestBody
            CouponRequest request) {

        CouponResponse response =
                couponService.createCoupon(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // ==========================================
    // 3. GET ALL COUPONS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<CouponResponse>>
            getAllCoupons(

            @RequestParam(required = false)
            Boolean active,

            @RequestParam(required = false)
            DiscountType discountType,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "10")
            int size,

            @RequestParam(defaultValue = "createdAt")
            String sortBy,

            @RequestParam(defaultValue = "desc")
            String sortDirection) {

        PageResponse<CouponResponse> response =
                couponService.getAllCoupons(

                        active,

                        discountType,

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET COUPON BY ID
    // ==========================================

    @GetMapping("/{couponId}")
    public ResponseEntity<CouponResponse> getCouponById(

            @PathVariable
            Long couponId) {

        CouponResponse response =
                couponService.getCouponById(couponId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. UPDATE COUPON
    // ==========================================

    @PutMapping("/{couponId}")
    public ResponseEntity<CouponResponse> updateCoupon(

            @PathVariable
            Long couponId,

            @Valid
            @RequestBody
            UpdateCouponRequest request) {

        CouponResponse response =
                couponService.updateCoupon(
                        couponId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. ACTIVATE COUPON
    // ==========================================

    @PatchMapping("/{couponId}/activate")
    public ResponseEntity<CouponResponse> activateCoupon(

            @PathVariable
            Long couponId) {

        CouponResponse response =
                couponService.activateCoupon(couponId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 7. DEACTIVATE COUPON
    // ==========================================

    @PatchMapping("/{couponId}/deactivate")
    public ResponseEntity<CouponResponse> deactivateCoupon(

            @PathVariable
            Long couponId) {

        CouponResponse response =
                couponService.deactivateCoupon(couponId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. SOFT DELETE COUPON
    // ==========================================

    @DeleteMapping("/{couponId}")
    public ResponseEntity<Void> deleteCoupon(

            @PathVariable
            Long couponId) {

        couponService.deleteCoupon(couponId);

        return ResponseEntity
                .noContent()
                .build();
    }


    // ==========================================
    // 9. GET COUPON USAGE HISTORY
    // ==========================================

    @GetMapping("/{couponId}/usages")
    public ResponseEntity<PageResponse<CouponUsageResponse>>
            getCouponUsageHistory(

            @PathVariable
            Long couponId,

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
                couponUsageService.getCouponUsageHistory(

                        couponId,

                        usageStatus,

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 10. GET COUPON USAGE BY ID
    // ==========================================

    @GetMapping("/usages/{usageId}")
    public ResponseEntity<CouponUsageResponse>
            getCouponUsageById(

            @PathVariable
            Long usageId) {

        CouponUsageResponse response =
                couponUsageService.getCouponUsageById(
                        usageId
                );

        return ResponseEntity.ok(response);
    }

}