package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ProductRatingResponse;
import com.ecommerce.dto.RatingDistributionResponse;

import com.ecommerce.entity.Product;

import com.ecommerce.enums.ReviewStatus;

import com.ecommerce.exception.ProductNotFoundException;

import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.ReviewRepository;

@Service
public class RatingService {

    private final ProductRepository productRepository;

    private final ReviewRepository reviewRepository;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public RatingService(
            ProductRepository productRepository,
            ReviewRepository reviewRepository) {

        this.productRepository = productRepository;

        this.reviewRepository = reviewRepository;
    }


    // ==========================================
    // 2. VALIDATE PRODUCT ID
    // ==========================================

    private void validateProductId(Long productId) {

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive"
            );
        }
    }


    // ==========================================
    // 3. FIND PUBLIC PRODUCT
    // ==========================================

    private Product findPublicProduct(Long productId) {

        validateProductId(productId);

        return productRepository
                .findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                        productId
                )
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 4. GET RATING COUNTS
    // ==========================================

    private Map<Integer, Long> getRatingCounts(
            Long productId) {

        Map<Integer, Long> ratingCounts =
                new HashMap<>();

        // Initialize all five rating levels

        for (int rating = 1; rating <= 5; rating++) {

            ratingCounts.put(rating, 0L);
        }

        // Retrieve approved review distribution

        List<Object[]> results =
                reviewRepository.findRatingDistribution(
                        productId,
                        ReviewStatus.APPROVED
                );

        for (Object[] result : results) {

            int rating =
                    ((Number) result[0]).intValue();

            long count =
                    ((Number) result[1]).longValue();

            if (rating < 1 || rating > 5) {

                throw new IllegalStateException(
                        "Invalid rating stored in database"
                );
            }

            ratingCounts.put(rating, count);
        }

        return ratingCounts;
    }


    // ==========================================
    // 5. CALCULATE TOTAL REVIEWS
    // ==========================================

    private long calculateTotalReviews(
            Map<Integer, Long> ratingCounts) {

        return ratingCounts.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();
    }


    // ==========================================
    // 6. CALCULATE AVERAGE RATING
    // ==========================================

    private BigDecimal calculateAverageRating(
            Map<Integer, Long> ratingCounts,
            long totalReviews) {

        if (totalReviews == 0) {

            return BigDecimal.ZERO.setScale(2);
        }

        BigDecimal totalRatingScore =
                BigDecimal.ZERO;

        for (Map.Entry<Integer, Long> entry
                : ratingCounts.entrySet()) {

            BigDecimal rating =
                    BigDecimal.valueOf(entry.getKey());

            BigDecimal count =
                    BigDecimal.valueOf(entry.getValue());

            totalRatingScore = totalRatingScore.add(
                    rating.multiply(count)
            );
        }

        return totalRatingScore.divide(
                BigDecimal.valueOf(totalReviews),
                2,
                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 7. CALCULATE RATING PERCENTAGE
    // ==========================================

    private BigDecimal calculatePercentage(
            long count,
            long totalReviews) {

        if (totalReviews == 0) {

            return BigDecimal.ZERO.setScale(2);
        }

        return BigDecimal.valueOf(count)
                .multiply(BigDecimal.valueOf(100))
                .divide(
                        BigDecimal.valueOf(totalReviews),
                        2,
                        RoundingMode.HALF_UP
                );
    }


    // ==========================================
    // 8. BUILD RATING DISTRIBUTION
    // ==========================================

    private List<RatingDistributionResponse>
            buildRatingDistribution(
                    Map<Integer, Long> ratingCounts,
                    long totalReviews) {

        List<RatingDistributionResponse> distribution =
                new ArrayList<>();

        // Return ratings from 5 stars to 1 star

        for (int rating = 5; rating >= 1; rating--) {

            long count =
                    ratingCounts.getOrDefault(rating, 0L);

            BigDecimal percentage =
                    calculatePercentage(
                            count,
                            totalReviews
                    );

            RatingDistributionResponse response =
                    new RatingDistributionResponse();

            response.setRating(rating);

            response.setCount(count);

            response.setPercentage(percentage);

            distribution.add(response);
        }

        return distribution;
    }


    // ==========================================
    // 9. GET COMPLETE PRODUCT RATING SUMMARY
    // ==========================================

    @Transactional(readOnly = true)
    public ProductRatingResponse getProductRating(
            Long productId) {

        // Validate product availability

        Product product = findPublicProduct(productId);


        // Retrieve rating distribution

        Map<Integer, Long> ratingCounts =
                getRatingCounts(product.getId());


        // Calculate total reviews

        long totalReviews =
                calculateTotalReviews(ratingCounts);


        // Calculate average rating

        BigDecimal averageRating =
                calculateAverageRating(
                        ratingCounts,
                        totalReviews
                );


        // Build rating distribution

        List<RatingDistributionResponse> distribution =
                buildRatingDistribution(
                        ratingCounts,
                        totalReviews
                );


        // Build final response

        ProductRatingResponse response =
                new ProductRatingResponse();

        response.setProductId(product.getId());

        response.setProductName(product.getName());

        response.setAverageRating(averageRating);

        response.setTotalReviews(totalReviews);

        response.setHasReviews(totalReviews > 0);

        response.setRatingDistribution(distribution);

        return response;
    }

}