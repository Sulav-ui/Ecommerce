package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.entity.Product;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductPricingService {

    // ==========================================
    // 1. PRICING CONSTANTS AND DEPENDENCIES
    // ==========================================

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final BigDecimal ONE_HUNDRED =
            new BigDecimal("100.00");

    private static final BigDecimal MAX_DISCOUNT =
            new BigDecimal("90.00");

    private static final BigDecimal MINIMUM_PRODUCT_PRICE =
            new BigDecimal("0.01");

    private static final BigDecimal MAXIMUM_PRODUCT_PRICE =
            new BigDecimal("9999999999.99");

    private static final int MONEY_SCALE = 2;

    private static final RoundingMode ROUNDING_MODE =
            RoundingMode.HALF_UP;

    private final ApplicationSettingService
            applicationSettingService;

    private final ProductConfigurationService
            productConfigurationService;


    // ==========================================
    // 2. GET ORIGINAL PRODUCT PRICE
    // ==========================================

    public BigDecimal getOriginalPrice(Product product) {

        validateProduct(product);

        return normalizeMoney(product.getPrice());
    }


    // ==========================================
    // 3. CHECK WHETHER DISCOUNT IS EFFECTIVE
    // ==========================================

    public boolean isDiscountEffective(Product product) {

        return isDiscountEffective(
                product,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public boolean isDiscountEffective(
            Product product,
            LocalDateTime currentTime
    ) {

        return isDiscountEffective(
                product,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public boolean isDiscountEffective(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        return getEffectiveDiscountPercentage(
                product,
                currentTime,
                settings
        ).compareTo(ZERO) > 0;
    }


    // ==========================================
    // 4. GET EFFECTIVE DISCOUNT PERCENTAGE
    // ==========================================

    public BigDecimal getEffectiveDiscountPercentage(
            Product product
    ) {

        return getEffectiveDiscountPercentage(
                product,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal getEffectiveDiscountPercentage(
            Product product,
            LocalDateTime currentTime
    ) {

        return getEffectiveDiscountPercentage(
                product,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal getEffectiveDiscountPercentage(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validateProduct(product);

        validateSettings(settings);

        validateCurrentTime(currentTime);

        if (!productConfigurationService
                .isProductDiscountEnabled(settings)) {

            return ZERO;
        }

        boolean discountEffective =
                isProductDiscountWithinSchedule(
                        product,
                        currentTime
                );

        return productConfigurationService
                .resolveEffectiveDiscountPercentage(
                        product.getDiscountPercentage(),
                        discountEffective,
                        settings
                );
    }


    // ==========================================
    // 5. CALCULATE DISCOUNT AMOUNT
    // ==========================================

    public BigDecimal calculateDiscountAmount(
            Product product
    ) {

        return calculateDiscountAmount(
                product,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateDiscountAmount(
            Product product,
            LocalDateTime currentTime
    ) {

        return calculateDiscountAmount(
                product,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateDiscountAmount(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        BigDecimal originalPrice =
                getOriginalPrice(product);

        BigDecimal discountPercentage =
                getEffectiveDiscountPercentage(
                        product,
                        currentTime,
                        settings
                );

        // No effective discount.

        if (discountPercentage.compareTo(ZERO) == 0) {

            return ZERO;
        }

        // Calculate rounded discount amount.

        BigDecimal discountAmount =
                originalPrice

                        .multiply(discountPercentage)

                        .divide(
                                ONE_HUNDRED,
                                MONEY_SCALE,
                                ROUNDING_MODE
                        );

        // Preserve the absolute minimum selling
        // price of $0.01.
        //
        // The configurable minimum product price
        // applies to base-price creation and updates.

        BigDecimal maximumAllowedDiscount =
                originalPrice

                        .subtract(MINIMUM_PRODUCT_PRICE)

                        .max(ZERO);

        // Prevent rounding from reducing
        // the product price to zero.

        BigDecimal safeDiscountAmount =
                discountAmount

                        .min(maximumAllowedDiscount)

                        .max(ZERO);

        return normalizeMoney(safeDiscountAmount);
    }


    // ==========================================
    // 6. GET EFFECTIVE SELLING PRICE
    // ==========================================

    public BigDecimal getEffectivePrice(
            Product product
    ) {

        return getEffectivePrice(
                product,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal getEffectivePrice(
            Product product,
            LocalDateTime currentTime
    ) {

        return getEffectivePrice(
                product,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal getEffectivePrice(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        BigDecimal originalPrice =
                getOriginalPrice(product);

        BigDecimal discountAmount =
                calculateDiscountAmount(
                        product,
                        currentTime,
                        settings
                );

        BigDecimal effectivePrice =
                originalPrice.subtract(discountAmount);

        return normalizeMoney(effectivePrice);
    }


    // ==========================================
    // 7. CALCULATE ITEM SUBTOTAL
    // ==========================================

    public BigDecimal calculateSubtotal(
            Product product,
            int quantity
    ) {

        return calculateSubtotal(
                product,
                quantity,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateSubtotal(
            Product product,
            int quantity,
            LocalDateTime currentTime
    ) {

        return calculateSubtotal(
                product,
                quantity,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateSubtotal(
            Product product,
            int quantity,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validateQuantity(quantity);

        BigDecimal effectivePrice =
                getEffectivePrice(
                        product,
                        currentTime,
                        settings
                );

        return normalizeMoney(

                effectivePrice.multiply(
                        BigDecimal.valueOf(quantity)
                )
        );
    }


    // ==========================================
    // 8. CALCULATE ORIGINAL SUBTOTAL
    // ==========================================

    public BigDecimal calculateOriginalSubtotal(
            Product product,
            int quantity
    ) {

        validateQuantity(quantity);

        return normalizeMoney(

                getOriginalPrice(product)

                        .multiply(
                                BigDecimal.valueOf(quantity)
                        )
        );
    }


    // ==========================================
    // 9. CALCULATE TOTAL PRODUCT SAVINGS
    // ==========================================

    public BigDecimal calculateTotalSavings(
            Product product,
            int quantity
    ) {

        return calculateTotalSavings(
                product,
                quantity,
                LocalDateTime.now(),
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateTotalSavings(
            Product product,
            int quantity,
            LocalDateTime currentTime
    ) {

        return calculateTotalSavings(
                product,
                quantity,
                currentTime,
                applicationSettingService.getSnapshot()
        );
    }


    public BigDecimal calculateTotalSavings(
            Product product,
            int quantity,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        validateQuantity(quantity);

        BigDecimal discountAmount =
                calculateDiscountAmount(
                        product,
                        currentTime,
                        settings
                );

        return normalizeMoney(

                discountAmount.multiply(
                        BigDecimal.valueOf(quantity)
                )
        );
    }


    // ==========================================
    // 10. VALIDATE DISCOUNT CONFIGURATION
    // ==========================================

    public void validateDiscountConfiguration(
            BigDecimal discountPercentage,
            boolean discountActive,
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {

        validateDiscountConfiguration(
                discountPercentage,
                discountActive,
                startDate,
                endDate,
                applicationSettingService.getSnapshot()
        );
    }


    public void validateDiscountConfiguration(
            BigDecimal discountPercentage,
            boolean discountActive,
            LocalDateTime startDate,
            LocalDateTime endDate,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        productConfigurationService
                .validateDiscountConfiguration(
                        discountPercentage,
                        discountActive,
                        settings
                );

        validateDiscountSchedule(
                startDate,
                endDate
        );
    }


    // ==========================================
    // 11. VALIDATE PRODUCT PRICE
    // ==========================================

    public void validatePrice(BigDecimal price) {

        validatePrice(
                price,
                applicationSettingService.getSnapshot()
        );
    }


    public void validatePrice(
            BigDecimal price,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        validateStoredPrice(price);

        productConfigurationService
                .validateProductPrice(
                        price,
                        settings
                );
    }


    // ==========================================
    // 12. VALIDATE PRODUCT
    // ==========================================

    private void validateProduct(Product product) {

        if (product == null) {

            throw new IllegalArgumentException(
                    "Product is required"
            );
        }

        // Existing products must remain readable
        // even when the administrator increases
        // the configurable minimum product price.

        validateStoredPrice(product.getPrice());
    }


    // ==========================================
    // 13. VALIDATE QUANTITY
    // ==========================================

    private void validateQuantity(int quantity) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero"
            );
        }
    }


    // ==========================================
    // 14. NORMALIZE MONETARY VALUES
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount
    ) {

        if (amount == null) {

            return ZERO;
        }

        return amount.setScale(
                MONEY_SCALE,
                ROUNDING_MODE
        );
    }


    // ==========================================
    // 15. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private void validateSettings(
            ApplicationSettingSnapshot settings
    ) {

        if (settings == null) {

            throw new IllegalStateException(
                    "Application configuration snapshot is required"
            );
        }
    }


    // ==========================================
    // 16. VALIDATE CURRENT TIME
    // ==========================================

    private void validateCurrentTime(
            LocalDateTime currentTime
    ) {

        if (currentTime == null) {

            throw new IllegalArgumentException(
                    "Current time is required"
            );
        }
    }


    // ==========================================
    // 17. VALIDATE STORED PRODUCT PRICE
    // ==========================================

    private void validateStoredPrice(
            BigDecimal price
    ) {

        if (price == null) {

            throw new IllegalArgumentException(
                    "Product price is required"
            );
        }

        if (price.compareTo(
                MINIMUM_PRODUCT_PRICE
        ) < 0) {

            throw new IllegalArgumentException(
                    "Product price must be at least 0.01"
            );
        }

        if (price.stripTrailingZeros()
                .scale() > MONEY_SCALE) {

            throw new IllegalArgumentException(
                    "Product price cannot have more "
                            + "than two decimal places"
            );
        }

        if (price.compareTo(
                MAXIMUM_PRODUCT_PRICE
        ) > 0) {

            throw new IllegalArgumentException(
                    "Product price exceeds maximum allowed value"
            );
        }
    }


    // ==========================================
    // 18. VALIDATE DISCOUNT SCHEDULE
    // ==========================================

    private void validateDiscountSchedule(
            LocalDateTime startDate,
            LocalDateTime endDate
    ) {

        if (startDate != null
                && endDate != null
                && !endDate.isAfter(startDate)) {

            throw new IllegalArgumentException(
                    "Discount end date must be after start date"
            );
        }
    }


    // ==========================================
    // 19. CHECK PRODUCT DISCOUNT SCHEDULE
    // ==========================================

    private boolean isProductDiscountWithinSchedule(
            Product product,
            LocalDateTime currentTime
    ) {

        validateProduct(product);

        validateCurrentTime(currentTime);

        if (!product.isDiscountActive()) {

            return false;
        }

        BigDecimal percentage =
                product.getDiscountPercentage();

        if (percentage == null
                || percentage.compareTo(ZERO) <= 0) {

            return false;
        }

        if (percentage.compareTo(MAX_DISCOUNT) > 0) {

            throw new IllegalArgumentException(
                    "Invalid product discount percentage"
            );
        }

        LocalDateTime startDate =
                product.getDiscountStartDate();

        LocalDateTime endDate =
                product.getDiscountEndDate();

        // Discount has not started yet.

        if (startDate != null
                && currentTime.isBefore(startDate)) {

            return false;
        }

        // Discount has expired.

        if (endDate != null
                && !currentTime.isBefore(endDate)) {

            return false;
        }

        return true;
    }
}