package com.ecommerce.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ReviewRequest;
import com.ecommerce.dto.ReviewResponse;
import com.ecommerce.dto.UpdateReviewRequest;

import com.ecommerce.enums.ReviewStatus;

import com.ecommerce.service.ReviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/customers/reviews")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerReviewController {

    private final ReviewService reviewService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CustomerReviewController(
            ReviewService reviewService) {

        this.reviewService = reviewService;
    }


    // ==========================================
    // 2. CREATE PRODUCT REVIEW
    // ==========================================

    @PostMapping
    public ResponseEntity<ReviewResponse> createReview(

            Authentication authentication,

            @Valid @RequestBody ReviewRequest request) {

        ReviewResponse response =
                reviewService.createReview(
                        authentication.getName(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // ==========================================
    // 3. UPDATE CUSTOMER REVIEW
    // ==========================================

    @PutMapping("/{reviewId}")
    public ResponseEntity<ReviewResponse> updateReview(

            Authentication authentication,

            @PathVariable("reviewId") Long reviewId,

            @Valid @RequestBody UpdateReviewRequest request) {

        ReviewResponse response =
                reviewService.updateReview(
                        authentication.getName(),
                        reviewId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. DELETE CUSTOMER REVIEW
    // ==========================================

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Map<String, String>> deleteReview(

            Authentication authentication,

            @PathVariable("reviewId") Long reviewId) {

        reviewService.deleteReview(
                authentication.getName(),
                reviewId
        );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Review deleted successfully"
                )
        );
    }


    // ==========================================
    // 5. GET CUSTOMER REVIEW HISTORY
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ReviewResponse>>
            getCustomerReviews(

            Authentication authentication,

            @RequestParam(
                name = "reviewStatus",
                required = false
            )
            ReviewStatus reviewStatus,

            @RequestParam(
                name = "page",
                defaultValue = "0"
            )
            int page,

            @RequestParam(
                name = "size",
                defaultValue = "10"
            )
            int size,

            @RequestParam(
                name = "sortBy",
                defaultValue = "createdAt"
            )
            String sortBy,

            @RequestParam(
                name = "sortDirection",
                defaultValue = "desc"
            )
            String sortDirection) {

        PageResponse<ReviewResponse> response =
                reviewService.getCustomerReviews(
                        authentication.getName(),
                        reviewStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. GET CUSTOMER REVIEW BY ID
    // ==========================================

    @GetMapping("/{reviewId}")
    public ResponseEntity<ReviewResponse>
            getCustomerReviewById(

            Authentication authentication,

            @PathVariable("reviewId") Long reviewId) {

        ReviewResponse response =
                reviewService.getCustomerReviewById(
                        authentication.getName(),
                        reviewId
                );

        return ResponseEntity.ok(response);
    }

}