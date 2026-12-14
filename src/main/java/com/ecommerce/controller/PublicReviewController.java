package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.PublicReviewResponse;
import com.ecommerce.dto.ProductRatingResponse;

import com.ecommerce.service.ReviewService;
import com.ecommerce.service.RatingService;

@RestController
@RequestMapping("/api/products/{productId}")
public class PublicReviewController {

    private final ReviewService reviewService;

    private final RatingService ratingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PublicReviewController(
            ReviewService reviewService,
            RatingService ratingService) {

        this.reviewService = reviewService;

        this.ratingService = ratingService;
    }


    // ==========================================
    // 2. GET PUBLIC PRODUCT REVIEWS
    // ==========================================

    @GetMapping("/reviews")
    public ResponseEntity<PageResponse<PublicReviewResponse>>
            getProductReviews(

            @PathVariable("productId") Long productId,

            @RequestParam(
                name = "rating",
                required = false
            )
            Integer rating,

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

        PageResponse<PublicReviewResponse> response =
                reviewService.getPublicReviews(
                        productId,
                        rating,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET INDIVIDUAL PUBLIC REVIEW
    // ==========================================

    @GetMapping("/reviews/{reviewId}")
    public ResponseEntity<PublicReviewResponse>
            getProductReviewById(

            @PathVariable("productId") Long productId,

            @PathVariable("reviewId") Long reviewId) {

        PublicReviewResponse response =
                reviewService.getPublicReviewById(
                        productId,
                        reviewId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET PRODUCT RATING SUMMARY
    // ==========================================

    @GetMapping("/ratings")
    public ResponseEntity<ProductRatingResponse>
            getProductRating(

            @PathVariable("productId") Long productId) {

        ProductRatingResponse response =
                ratingService.getProductRating(
                        productId
                );

        return ResponseEntity.ok(response);
    }

}