package com.ecommerce.specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.ProductFilterRequest;
import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Review;
import com.ecommerce.enums.ReviewStatus;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

public final class ProductSpecification {

    // ==========================================
    // PRICING CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final BigDecimal MINIMUM_PRODUCT_PRICE =
            new BigDecimal("0.01");

    private static final BigDecimal MAX_DISCOUNT =
            new BigDecimal("90.00");

    private static final BigDecimal PERCENTAGE_MULTIPLIER =
            new BigDecimal("0.01");

    private ProductSpecification() {
    }


    // ==========================================
    // 1. PUBLIC PRODUCT VISIBILITY
    // ==========================================

    public static Specification<Product> isAvailable() {

        return (root, query, cb) -> cb.and(
                cb.isTrue(root.get("active")),
                cb.isFalse(root.get("deleted")),
                cb.isTrue(
                        root.get("category").get("active")
                ),
                cb.isFalse(
                        root.get("category").get("deleted")
                )
        );
    }


    // ==========================================
    // 2. KEYWORD SEARCH
    // ==========================================

    public static Specification<Product> hasKeyword(
            String keyword
    ) {

        return (root, query, cb) -> {

            if (keyword == null || keyword.isBlank()) {
                return cb.conjunction();
            }

            String pattern = "%"
                    + escapeLike(
                            keyword.trim()
                                    .toLowerCase(Locale.ROOT)
                    )
                    + "%";

            return cb.or(
                    cb.like(
                            cb.lower(root.<String>get("name")),
                            pattern,
                            '\\'
                    ),
                    cb.like(
                            cb.lower(root.<String>get("description")),
                            pattern,
                            '\\'
                    ),
                    cb.like(
                            cb.lower(root.<String>get("sku")),
                            pattern,
                            '\\'
                    ),
                    cb.like(
                            cb.lower(root.<String>get("brand")),
                            pattern,
                            '\\'
                    )
            );
        };
    }


    // ==========================================
    // 3. CATEGORY FILTER
    // ==========================================

    public static Specification<Product> hasCategory(
            Long categoryId
    ) {

        return (root, query, cb) -> {

            if (categoryId == null) {
                return cb.conjunction();
            }

            return cb.equal(
                    root.get("category").get("id"),
                    categoryId
            );
        };
    }


    // ==========================================
    // 4. BRAND FILTER
    // ==========================================

    public static Specification<Product> hasBrand(
            String brand
    ) {

        return (root, query, cb) -> {

            if (brand == null || brand.isBlank()) {
                return cb.conjunction();
            }

            return cb.equal(
                    cb.lower(root.<String>get("brand")),
                    brand.trim().toLowerCase(Locale.ROOT)
            );
        };
    }


    // ==========================================
    // 5. ORIGINAL MINIMUM PRICE FILTER
    // ==========================================

    public static Specification<Product> hasMinPrice(
            BigDecimal minPrice
    ) {

        return (root, query, cb) -> {

            if (minPrice == null) {
                return cb.conjunction();
            }

            return cb.greaterThanOrEqualTo(
                    root.<BigDecimal>get("price"),
                    minPrice
            );
        };
    }


    // ==========================================
    // 6. ORIGINAL MAXIMUM PRICE FILTER
    // ==========================================

    public static Specification<Product> hasMaxPrice(
            BigDecimal maxPrice
    ) {

        return (root, query, cb) -> {

            if (maxPrice == null) {
                return cb.conjunction();
            }

            return cb.lessThanOrEqualTo(
                    root.<BigDecimal>get("price"),
                    maxPrice
            );
        };
    }


    // ==========================================
    // 7. MINIMUM EFFECTIVE PRICE FILTER
    // ==========================================

    public static Specification<Product> hasMinEffectivePrice(
            BigDecimal minPrice,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validatePricingContext(currentTime, settings);

        return (root, query, cb) -> {

            if (minPrice == null) {
                return cb.conjunction();
            }

            Expression<BigDecimal> effectivePrice =
                    effectivePriceExpression(
                            root,
                            cb,
                            currentTime,
                            settings
                    );

            return cb.greaterThanOrEqualTo(
                    effectivePrice,
                    minPrice
            );
        };
    }


    // ==========================================
    // 8. MAXIMUM EFFECTIVE PRICE FILTER
    // ==========================================

    public static Specification<Product> hasMaxEffectivePrice(
            BigDecimal maxPrice,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validatePricingContext(currentTime, settings);

        return (root, query, cb) -> {

            if (maxPrice == null) {
                return cb.conjunction();
            }

            Expression<BigDecimal> effectivePrice =
                    effectivePriceExpression(
                            root,
                            cb,
                            currentTime,
                            settings
                    );

            return cb.lessThanOrEqualTo(
                    effectivePrice,
                    maxPrice
            );
        };
    }


    // ==========================================
    // 9. MINIMUM CUSTOMER RATING FILTER
    // ==========================================

    public static Specification<Product> hasMinRating(
            BigDecimal minRating
    ) {

        return (root, query, cb) -> {

            if (minRating == null) {
                return cb.conjunction();
            }

            Expression<Double> averageRating =
                    averageRatingExpression(
                            root,
                            query,
                            cb
                    );

            return cb.greaterThanOrEqualTo(
                    averageRating,
                    minRating.doubleValue()
            );
        };
    }


    // ==========================================
    // 10. IN-STOCK FILTER
    // ==========================================

    public static Specification<Product> hasInStock(
            Boolean inStock
    ) {

        return (root, query, cb) -> {

            if (inStock == null) {
                return cb.conjunction();
            }

            Subquery<Long> subquery =
                    query.subquery(Long.class);

            Root<Inventory> inventory =
                    subquery.from(Inventory.class);

            Expression<Integer> availableQuantity =
                    availableQuantityExpression(
                            inventory,
                            cb
                    );

            subquery.select(
                    inventory.<Long>get("id")
            );

            subquery.where(
                    cb.equal(
                            inventory.get("product").get("id"),
                            root.get("id")
                    ),
                    cb.greaterThan(
                            availableQuantity,
                            0
                    )
            );

            Predicate stockExists =
                    cb.exists(subquery);

            return inStock
                    ? stockExists
                    : cb.not(stockExists);
        };
    }


    // ==========================================
    // 11. LOW-STOCK FILTER
    // ==========================================

    public static Specification<Product> hasLowStock(
            Boolean lowStock
    ) {

        return (root, query, cb) -> {

            if (lowStock == null) {
                return cb.conjunction();
            }

            Subquery<Long> subquery =
                    query.subquery(Long.class);

            Root<Inventory> inventory =
                    subquery.from(Inventory.class);

            Expression<Integer> availableQuantity =
                    availableQuantityExpression(
                            inventory,
                            cb
                    );

            subquery.select(
                    inventory.<Long>get("id")
            );

            subquery.where(
                    cb.equal(
                            inventory.get("product").get("id"),
                            root.get("id")
                    ),
                    cb.greaterThan(
                            availableQuantity,
                            0
                    ),
                    cb.lessThanOrEqualTo(
                            availableQuantity,
                            inventory.<Integer>get(
                                    "lowStockThreshold"
                            )
                    )
            );

            Predicate lowStockExists =
                    cb.exists(subquery);

            return lowStock
                    ? lowStockExists
                    : cb.not(lowStockExists);
        };
    }


    // ==========================================
    // 12. ACTIVE DISCOUNT FILTER
    // ==========================================

    public static Specification<Product> hasDiscount(
            Boolean discounted,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validatePricingContext(currentTime, settings);

        return (root, query, cb) -> {

            if (discounted == null) {
                return cb.conjunction();
            }

            Predicate discountEffective =
                    effectiveDiscountPredicate(
                            root,
                            cb,
                            currentTime,
                            settings
                    );

            return discounted
                    ? discountEffective
                    : cb.not(discountEffective);
        };
    }


    // ==========================================
    // 13. MINIMUM DISCOUNT PERCENTAGE FILTER
    // ==========================================

    public static Specification<Product>
            hasMinDiscountPercentage(
                    BigDecimal minDiscountPercentage,
                    LocalDateTime currentTime,
                    ApplicationSettingSnapshot settings
            ) {

        validatePricingContext(currentTime, settings);

        return (root, query, cb) -> {

            if (minDiscountPercentage == null) {
                return cb.conjunction();
            }

            Expression<BigDecimal> discountPercentage =
                    effectiveDiscountPercentageExpression(
                            root,
                            cb,
                            currentTime,
                            settings
                    );

            return cb.greaterThanOrEqualTo(
                    discountPercentage,
                    minDiscountPercentage
            );
        };
    }


    // ==========================================
    // 14. COMBINED PUBLIC PRODUCT FILTERS
    // ==========================================

    public static Specification<Product> withFilters(
            ProductFilterRequest filter,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validateFilters(filter);

        validatePricingContext(currentTime, settings);

        return Specification.allOf(

                isAvailable(),

                hasKeyword(
                        filter.getKeyword()
                ),

                hasCategory(
                        filter.getCategoryId()
                ),

                hasBrand(
                        filter.getBrand()
                ),

                hasMinEffectivePrice(
                        filter.getMinPrice(),
                        currentTime,
                        settings
                ),

                hasMaxEffectivePrice(
                        filter.getMaxPrice(),
                        currentTime,
                        settings
                ),

                hasMinRating(
                        filter.getMinRating()
                ),

                hasInStock(
                        filter.getInStock()
                ),

                hasLowStock(
                        filter.getLowStock()
                ),

                hasDiscount(
                        filter.getDiscounted(),
                        currentTime,
                        settings
                ),

                hasMinDiscountPercentage(
                        filter.getMinDiscountPercentage(),
                        currentTime,
                        settings
                ),

                withSorting(
                        filter.getSortBy(),
                        filter.getSortDirection(),
                        currentTime,
                        settings
                )
        );
    }


    // ==========================================
    // 15. ADVANCED PRODUCT SORTING
    // ==========================================

    public static Specification<Product> withSorting(
            String sortBy,
            String sortDirection,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validatePricingContext(currentTime, settings);

        String field =
                sortBy == null || sortBy.isBlank()
                        ? "createdAt"
                        : sortBy.trim();

        String direction =
                sortDirection == null
                        || sortDirection.isBlank()
                        ? "desc"
                        : sortDirection.trim()
                                .toLowerCase(Locale.ROOT);

        if (!direction.equals("asc")
                && !direction.equals("desc")) {

            throw new IllegalArgumentException(
                    "Sort direction must be asc or desc"
            );
        }

        boolean ascending =
                direction.equals("asc");

        return (root, query, cb) -> {

            // Do not sort pagination count queries.

            if (query == null
                    || Long.class.equals(query.getResultType())
                    || long.class.equals(query.getResultType())) {

                return cb.conjunction();
            }

            Expression<?> sortExpression =
                    switch (field) {

                        case "id" ->
                                root.get("id");

                        case "name" ->
                                cb.lower(
                                        root.<String>get("name")
                                );

                        case "sku" ->
                                root.get("sku");

                        case "brand" ->
                                cb.lower(
                                        root.<String>get("brand")
                                );

                        case "originalPrice" ->
                                root.get("price");

                        case "price", "effectivePrice" ->
                                effectivePriceExpression(
                                        root,
                                        cb,
                                        currentTime,
                                        settings
                                );

                        case "averageRating" ->
                                averageRatingExpression(
                                        root,
                                        query,
                                        cb
                                );

                        case "totalReviews" ->
                                totalReviewsExpression(
                                        root,
                                        query,
                                        cb
                                );

                        case "availableQuantity" ->
                                productAvailableQuantityExpression(
                                        root,
                                        query,
                                        cb
                                );

                        case "discountPercentage" ->
                                effectiveDiscountPercentageExpression(
                                        root,
                                        cb,
                                        currentTime,
                                        settings
                                );

                        case "createdAt" ->
                                root.get("createdAt");

                        case "updatedAt" ->
                                root.get("updatedAt");

                        default ->
                                throw new IllegalArgumentException(
                                        "Unsupported product sort field: "
                                                + field
                                );
                    };

            jakarta.persistence.criteria.Order primaryOrder =
                    ascending
                            ? cb.asc(sortExpression)
                            : cb.desc(sortExpression);

            // Stable ordering for pagination.

            if ("id".equals(field)) {

                query.orderBy(primaryOrder);

            } else {

                query.orderBy(
                        primaryOrder,
                        cb.asc(root.get("id"))
                );
            }

            return cb.conjunction();
        };
    }


    // ==========================================
    // 16. EFFECTIVE DISCOUNT CONDITION
    // ==========================================

    private static Predicate effectiveDiscountPredicate(
            Root<Product> root,
            CriteriaBuilder cb,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validatePricingContext(currentTime, settings);

        // Global discounts disabled.

        if (!settings.isProductDiscountEnabled()) {

            return cb.disjunction();
        }

        BigDecimal configuredMaximum =
                getConfiguredMaximumDiscount(settings);

        if (configuredMaximum.signum() <= 0) {

            return cb.disjunction();
        }

        Expression<BigDecimal> storedDiscount =
                cb.coalesce(
                        root.<BigDecimal>get(
                                "discountPercentage"
                        ),
                        ZERO
                );

        return cb.and(

                cb.isTrue(
                        root.get("discountActive")
                ),

                cb.greaterThan(
                        storedDiscount,
                        ZERO
                ),

                // Absolute technical limit.

                cb.lessThanOrEqualTo(
                        storedDiscount,
                        MAX_DISCOUNT
                ),

                // Discount start date is inclusive.

                cb.or(
                        cb.isNull(
                                root.get("discountStartDate")
                        ),
                        cb.lessThanOrEqualTo(
                                root.<LocalDateTime>get(
                                        "discountStartDate"
                                ),
                                currentTime
                        )
                ),

                // Discount end date is exclusive.

                cb.or(
                        cb.isNull(
                                root.get("discountEndDate")
                        ),
                        cb.greaterThan(
                                root.<LocalDateTime>get(
                                        "discountEndDate"
                                ),
                                currentTime
                        )
                )
        );
    }


    // ==========================================
    // 17. EFFECTIVE DISCOUNT PERCENTAGE
    // ==========================================

    private static Expression<BigDecimal>
            effectiveDiscountPercentageExpression(
                    Root<Product> root,
                    CriteriaBuilder cb,
                    LocalDateTime currentTime,
                    ApplicationSettingSnapshot settings
            ) {

        validatePricingContext(currentTime, settings);

        if (!settings.isProductDiscountEnabled()) {

            return cb.literal(ZERO);
        }

        BigDecimal configuredMaximum =
                getConfiguredMaximumDiscount(settings);

        if (configuredMaximum.signum() <= 0) {

            return cb.literal(ZERO);
        }

        Expression<BigDecimal> storedDiscount =
                cb.coalesce(
                        root.<BigDecimal>get(
                                "discountPercentage"
                        ),
                        ZERO
                );

        // Effective discount cannot exceed
        // the current configured maximum.

        Expression<BigDecimal> cappedDiscount =
                cb.function(
                        "LEAST",
                        BigDecimal.class,
                        storedDiscount,
                        cb.literal(configuredMaximum)
                );

        return cb.<BigDecimal>selectCase()

                .when(
                        effectiveDiscountPredicate(
                                root,
                                cb,
                                currentTime,
                                settings
                        ),
                        cappedDiscount
                )

                .otherwise(ZERO);
    }


    // ==========================================
    // 18. EFFECTIVE SELLING PRICE
    // ==========================================

    private static Expression<BigDecimal>
            effectivePriceExpression(
                    Root<Product> root,
                    CriteriaBuilder cb,
                    LocalDateTime currentTime,
                    ApplicationSettingSnapshot settings
            ) {

        validatePricingContext(currentTime, settings);

        Expression<BigDecimal> originalPrice =
                root.<BigDecimal>get("price");

        // Return original price when global
        // product discounts are disabled.

        if (!settings.isProductDiscountEnabled()) {

            return originalPrice;
        }

        if (getConfiguredMaximumDiscount(settings)
                .signum() <= 0) {

            return originalPrice;
        }

        // Retrieve effective discount percentage.

        Expression<BigDecimal> discountPercentage =
                effectiveDiscountPercentageExpression(
                        root,
                        cb,
                        currentTime,
                        settings
                );

        // Convert percentage into decimal multiplier.

        Expression<BigDecimal> discountMultiplier =
                cb.prod(
                        discountPercentage,
                        PERCENTAGE_MULTIPLIER
                );

        // Calculate discount amount.

        Expression<BigDecimal> discountAmount =
                cb.prod(
                        originalPrice,
                        discountMultiplier
                );

        // Round discount amount to two decimal places.

        Expression<BigDecimal> roundedDiscount =
                cb.function(
                        "ROUND",
                        BigDecimal.class,
                        discountAmount,
                        cb.literal(2)
                );

        // Preserve the absolute minimum selling
        // price of $0.01.

        Expression<BigDecimal> maximumAllowedDiscount =
                cb.function(
                        "GREATEST",
                        BigDecimal.class,
                        cb.diff(
                                originalPrice,
                                MINIMUM_PRODUCT_PRICE
                        ),
                        cb.literal(ZERO)
                );

        // Prevent rounding from reducing
        // the selling price to zero.

        Expression<BigDecimal> safeDiscount =
                cb.function(
                        "LEAST",
                        BigDecimal.class,
                        roundedDiscount,
                        maximumAllowedDiscount
                );

        // Ensure discount cannot be negative.

        Expression<BigDecimal> nonNegativeDiscount =
                cb.function(
                        "GREATEST",
                        BigDecimal.class,
                        safeDiscount,
                        cb.literal(ZERO)
                );

        return cb.diff(
                originalPrice,
                nonNegativeDiscount
        );
    }


    // ==========================================
    // 19. AVERAGE APPROVED PRODUCT RATING
    // ==========================================

    private static Expression<Double>
            averageRatingExpression(
                    Root<Product> root,
                    CriteriaQuery<?> query,
                    CriteriaBuilder cb
            ) {

        Subquery<Double> subquery =
                query.subquery(Double.class);

        Root<Review> review =
                subquery.from(Review.class);

        subquery.select(
                cb.avg(
                        review.<Integer>get("rating")
                )
        );

        subquery.where(
                cb.equal(
                        review.get("product").get("id"),
                        root.get("id")
                ),
                cb.equal(
                        review.get("reviewStatus"),
                        ReviewStatus.APPROVED
                ),
                cb.isFalse(
                        review.get("deleted")
                )
        );

        return cb.coalesce(
                subquery,
                0.0
        );
    }


    // ==========================================
    // 20. TOTAL APPROVED PRODUCT REVIEWS
    // ==========================================

    private static Expression<Long>
            totalReviewsExpression(
                    Root<Product> root,
                    CriteriaQuery<?> query,
                    CriteriaBuilder cb
            ) {

        Subquery<Long> subquery =
                query.subquery(Long.class);

        Root<Review> review =
                subquery.from(Review.class);

        subquery.select(
                cb.count(review.get("id"))
        );

        subquery.where(
                cb.equal(
                        review.get("product").get("id"),
                        root.get("id")
                ),
                cb.equal(
                        review.get("reviewStatus"),
                        ReviewStatus.APPROVED
                ),
                cb.isFalse(
                        review.get("deleted")
                )
        );

        return cb.coalesce(
                subquery,
                0L
        );
    }


    // ==========================================
    // 21. AVAILABLE INVENTORY QUANTITY
    // ==========================================

    private static Expression<Integer>
            availableQuantityExpression(
                    Root<Inventory> inventory,
                    CriteriaBuilder cb
            ) {

        return cb.diff(
                inventory.<Integer>get("totalQuantity"),
                inventory.<Integer>get("reservedQuantity")
        );
    }


    // ==========================================
    // 22. PRODUCT AVAILABLE QUANTITY SUBQUERY
    // ==========================================

    private static Expression<Integer>
            productAvailableQuantityExpression(
                    Root<Product> root,
                    CriteriaQuery<?> query,
                    CriteriaBuilder cb
            ) {

        Subquery<Integer> subquery =
                query.subquery(Integer.class);

        Root<Inventory> inventory =
                subquery.from(Inventory.class);

        subquery.select(
                availableQuantityExpression(
                        inventory,
                        cb
                )
        );

        subquery.where(
                cb.equal(
                        inventory.get("product").get("id"),
                        root.get("id")
                )
        );

        return cb.coalesce(
                subquery,
                0
        );
    }


    // ==========================================
    // 23. VALIDATE COMBINED PRODUCT FILTERS
    // ==========================================

    private static void validateFilters(
            ProductFilterRequest filter
    ) {

        if (filter == null) {

            throw new IllegalArgumentException(
                    "Product filters are required"
            );
        }

        if (filter.getCategoryId() != null
                && filter.getCategoryId() <= 0) {

            throw new IllegalArgumentException(
                    "Category ID must be positive"
            );
        }

        if (filter.getMinPrice() != null
                && filter.getMinPrice().signum() < 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot be negative"
            );
        }

        if (filter.getMaxPrice() != null
                && filter.getMaxPrice().signum() < 0) {

            throw new IllegalArgumentException(
                    "Maximum price cannot be negative"
            );
        }

        if (filter.getMinPrice() != null
                && filter.getMaxPrice() != null
                && filter.getMinPrice().compareTo(
                        filter.getMaxPrice()
                ) > 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot exceed maximum price"
            );
        }

        if (filter.getMinRating() != null
                && (
                        filter.getMinRating().compareTo(
                                BigDecimal.ONE
                        ) < 0

                        || filter.getMinRating().compareTo(
                                new BigDecimal("5.00")
                        ) > 0
                )) {

            throw new IllegalArgumentException(
                    "Minimum rating must be between 1 and 5"
            );
        }

        if (filter.getMinDiscountPercentage() != null
                && (
                        filter.getMinDiscountPercentage()
                                .signum() < 0

                        || filter.getMinDiscountPercentage()
                                .compareTo(MAX_DISCOUNT) > 0
                )) {

            throw new IllegalArgumentException(
                    "Minimum discount must be between 0 and 90"
            );
        }

        if (Boolean.FALSE.equals(filter.getInStock())
                && Boolean.TRUE.equals(filter.getLowStock())) {

            throw new IllegalArgumentException(
                    "Out-of-stock products cannot be low-stock"
            );
        }

        if (Boolean.FALSE.equals(filter.getDiscounted())
                && filter.getMinDiscountPercentage() != null
                && filter.getMinDiscountPercentage()
                        .signum() > 0) {

            throw new IllegalArgumentException(
                    "Non-discounted products cannot have "
                            + "a positive minimum discount"
            );
        }
    }


    // ==========================================
    // 24. VALIDATE PRICING TIMESTAMP
    // ==========================================

    private static void validateCurrentTime(
            LocalDateTime currentTime
    ) {

        if (currentTime == null) {

            throw new IllegalArgumentException(
                    "Current time is required"
            );
        }
    }


    // ==========================================
    // 25. ESCAPE SQL LIKE WILDCARDS
    // ==========================================

    private static String escapeLike(
            String value
    ) {

        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }


    // ==========================================
    // 26. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private static void validateSettings(
            ApplicationSettingSnapshot settings
    ) {

        if (settings == null) {

            throw new IllegalStateException(
                    "Application configuration snapshot is required"
            );
        }
    }


    // ==========================================
    // 27. GET CONFIGURED MAXIMUM DISCOUNT
    // ==========================================

    private static BigDecimal getConfiguredMaximumDiscount(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal maximumDiscount =
                settings.getMaxProductDiscountPercentage();

        if (maximumDiscount == null
                || maximumDiscount.signum() < 0
                || maximumDiscount.compareTo(MAX_DISCOUNT) > 0
                || maximumDiscount.stripTrailingZeros().scale() > 2) {

            throw new IllegalStateException(
                    "Invalid maximum product discount configuration"
            );
        }

        return maximumDiscount;
    }


    // ==========================================
    // 28. VALIDATE COMPLETE PRICING CONTEXT
    // ==========================================

    private static void validatePricingContext(
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validateCurrentTime(currentTime);

        validateSettings(settings);

        getConfiguredMaximumDiscount(settings);
    }
}