package com.ecommerce.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ReviewResponse;
import com.ecommerce.dto.RejectReviewRequest;

import com.ecommerce.enums.ReviewStatus;

import com.ecommerce.service.ReviewService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasRole('ADMIN')")
public class ReviewAdminController {

    private final ReviewService reviewService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public ReviewAdminController(
            ReviewService reviewService) {

        this.reviewService = reviewService;
    }


    // ==========================================
    // 2. GET ALL REVIEWS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ReviewResponse>>
            getAllReviews(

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
                reviewService.getAllReviews(
                        reviewStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET REVIEW BY ID
    // ==========================================

    @GetMapping("/{reviewId}")
    public ResponseEntity<ReviewResponse> getReviewById(

            @PathVariable("reviewId") Long reviewId) {

        ReviewResponse response =
                reviewService.getReviewById(reviewId);

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. APPROVE REVIEW
    // ==========================================

    @PatchMapping("/{reviewId}/approve")
    public ResponseEntity<ReviewResponse> approveReview(

            Authentication authentication,

            @PathVariable("reviewId") Long reviewId) {

        ReviewResponse response =
                reviewService.approveReview(
                        authentication.getName(),
                        reviewId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. REJECT REVIEW
    // ==========================================

    @PatchMapping("/{reviewId}/reject")
    public ResponseEntity<ReviewResponse> rejectReview(

            Authentication authentication,

            @PathVariable("reviewId") Long reviewId,

            @Valid @RequestBody RejectReviewRequest request) {

        ReviewResponse response =
                reviewService.rejectReview(
                        authentication.getName(),
                        reviewId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. DELETE REVIEW
    // ==========================================

    @DeleteMapping("/{reviewId}")
    public ResponseEntity<Map<String, String>> deleteReview(

            @PathVariable("reviewId") Long reviewId) {

        reviewService.deleteReviewByAdmin(reviewId);

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Review removed successfully"
                )
        );
    }

}