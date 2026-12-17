package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.enums.SettingKey;

@Service
public class ProductConfigurationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO_AMOUNT =
            new BigDecimal("0.00");

    private static final BigDecimal ABSOLUTE_MINIMUM_PRICE =
            new BigDecimal("0.01");

    private static final BigDecimal ABSOLUTE_MAXIMUM_PRICE =
            new BigDecimal("9999999999.99");

    private static final BigDecimal ABSOLUTE_MAXIMUM_DISCOUNT =
            new BigDecimal("90.00");

    private static final int ABSOLUTE_MAXIMUM_IMAGES = 10;

    private static final int ABSOLUTE_MAXIMUM_UPLOAD_MB = 5;

    private static final long BYTES_PER_MB =
            1024L * 1024L;


    // ==========================================
    // 2. VALIDATE CONFIGURATION SNAPSHOT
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
    // 3. NORMALIZE MONETARY VALUE
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount
    ) {

        if (amount == null) {

            throw new IllegalArgumentException(
                    "Monetary amount is required"
            );
        }

        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 4. CHECK PRODUCT DISCOUNTS ENABLED
    // ==========================================

    public boolean isProductDiscountEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isProductDiscountEnabled();
    }


    // ==========================================
    // 5. GET MAXIMUM PRODUCT DISCOUNT
    // ==========================================

    public BigDecimal getMaximumDiscountPercentage(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal maximumDiscount =
                settings.getDecimal(
                        SettingKey.MAX_PRODUCT_DISCOUNT_PERCENTAGE
                );

        if (maximumDiscount == null
                || maximumDiscount.signum() < 0
                || maximumDiscount.compareTo(
                        ABSOLUTE_MAXIMUM_DISCOUNT
                ) > 0) {

            throw new IllegalStateException(
                    "Invalid maximum product discount configuration"
            );
        }

        return normalizeMoney(maximumDiscount);
    }


    // ==========================================
    // 6. GET MINIMUM PRODUCT PRICE
    // ==========================================

    public BigDecimal getMinimumProductPrice(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal minimumPrice =
                settings.getDecimal(
                        SettingKey.MINIMUM_PRODUCT_PRICE
                );

        if (minimumPrice == null
                || minimumPrice.compareTo(
                        ABSOLUTE_MINIMUM_PRICE
                ) < 0
                || minimumPrice.compareTo(
                        ABSOLUTE_MAXIMUM_PRICE
                ) > 0) {

            throw new IllegalStateException(
                    "Invalid minimum product price configuration"
            );
        }

        return normalizeMoney(minimumPrice);
    }


    // ==========================================
    // 7. GET MAXIMUM PRODUCT IMAGES
    // ==========================================

    public int getMaximumProductImages(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int maximumImages = settings.getInteger(
                SettingKey.MAX_PRODUCT_IMAGES
        );

        if (maximumImages <= 0
                || maximumImages > ABSOLUTE_MAXIMUM_IMAGES) {

            throw new IllegalStateException(
                    "Invalid maximum product images configuration"
            );
        }

        return maximumImages;
    }


    // ==========================================
    // 8. GET MAXIMUM IMAGE UPLOAD SIZE
    // ==========================================

    public int getMaximumImageUploadSizeMb(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int maximumSize = settings.getInteger(
                SettingKey.MAX_IMAGE_UPLOAD_SIZE_MB
        );

        if (maximumSize <= 0
                || maximumSize > ABSOLUTE_MAXIMUM_UPLOAD_MB) {

            throw new IllegalStateException(
                    "Invalid image upload size configuration"
            );
        }

        return maximumSize;
    }


    // ==========================================
    // 9. GET MAXIMUM IMAGE SIZE IN BYTES
    // ==========================================

    public long getMaximumImageUploadSizeBytes(
            ApplicationSettingSnapshot settings
    ) {

        return getMaximumImageUploadSizeMb(settings)

                * BYTES_PER_MB;
    }


    // ==========================================
    // 10. VALIDATE PRODUCT PRICE
    // ==========================================

    public void validateProductPrice(
            BigDecimal price,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (price == null || price.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Product price must be greater than zero"
            );
        }

        BigDecimal normalizedPrice =
                normalizeMoney(price);

        if (normalizedPrice.compareTo(price) != 0) {

            throw new IllegalArgumentException(
                    "Product price cannot contain fractional cents"
            );
        }

        BigDecimal minimumPrice =
                getMinimumProductPrice(settings);

        if (normalizedPrice.compareTo(minimumPrice) < 0) {

            throw new IllegalArgumentException(
                    "Product price must be at least "
                            + minimumPrice.toPlainString()
                            + " "
                            + settings.getCurrency()
            );
        }

        if (normalizedPrice.compareTo(
                ABSOLUTE_MAXIMUM_PRICE
        ) > 0) {

            throw new IllegalArgumentException(
                    "Product price exceeds the supported maximum"
            );
        }
    }


    // ==========================================
    // 11. VALIDATE DISCOUNT PERCENTAGE
    // ==========================================

    public void validateDiscountPercentage(
            BigDecimal discountPercentage,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (discountPercentage == null) {

            throw new IllegalArgumentException(
                    "Discount percentage is required"
            );
        }

        if (discountPercentage.signum() < 0) {

            throw new IllegalArgumentException(
                    "Discount percentage cannot be negative"
            );
        }

        BigDecimal normalizedDiscount =
                normalizeMoney(discountPercentage);

        if (normalizedDiscount.compareTo(
                discountPercentage
        ) != 0) {

            throw new IllegalArgumentException(
                    "Discount percentage cannot contain "
                            + "more than two decimal places"
            );
        }

        BigDecimal maximumDiscount =
                getMaximumDiscountPercentage(settings);

        if (normalizedDiscount.compareTo(
                maximumDiscount
        ) > 0) {

            throw new IllegalArgumentException(
                    "Product discount cannot exceed "
                            + maximumDiscount.toPlainString()
                            + "%"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE DISCOUNT CONFIGURATION
    // ==========================================

    public void validateDiscountConfiguration(
            BigDecimal discountPercentage,
            boolean discountActive,
            ApplicationSettingSnapshot settings
    ) {

        validateDiscountPercentage(
                discountPercentage,
                settings
        );

        if (!discountActive) {

            return;
        }

        if (!isProductDiscountEnabled(settings)) {

            throw new IllegalArgumentException(
                    "Product discounts are currently disabled"
            );
        }

        if (discountPercentage.signum() <= 0) {

            throw new IllegalArgumentException(
                    "An active discount must be greater than zero"
            );
        }
    }


    // ==========================================
    // 13. RESOLVE EFFECTIVE DISCOUNT PERCENTAGE
    // ==========================================

    public BigDecimal resolveEffectiveDiscountPercentage(
            BigDecimal configuredDiscount,
            boolean discountEffective,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (!isProductDiscountEnabled(settings)
                || !discountEffective) {

            return ZERO_AMOUNT;
        }

        if (configuredDiscount == null
                || configuredDiscount.signum() <= 0) {

            return ZERO_AMOUNT;
        }

        if (configuredDiscount.compareTo(
                ABSOLUTE_MAXIMUM_DISCOUNT
        ) > 0) {

            throw new IllegalStateException(
                    "Stored product discount exceeds "
                            + "the supported maximum"
            );
        }

        BigDecimal maximumDiscount =
                getMaximumDiscountPercentage(settings);

        return normalizeMoney(
                configuredDiscount.min(maximumDiscount)
        );
    }


    // ==========================================
    // 14. CHECK PRODUCT IMAGE CAPACITY
    // ==========================================

    public boolean canAddProductImage(
            long currentImageCount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (currentImageCount < 0) {

            throw new IllegalArgumentException(
                    "Product image count cannot be negative"
            );
        }

        return currentImageCount
                < getMaximumProductImages(settings);
    }


    // ==========================================
    // 15. GET REMAINING IMAGE CAPACITY
    // ==========================================

    public int getRemainingImageCapacity(
            long currentImageCount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (currentImageCount < 0) {

            throw new IllegalArgumentException(
                    "Product image count cannot be negative"
            );
        }

        int maximumImages =
                getMaximumProductImages(settings);

        return (int) Math.max(
                0L,
                maximumImages - currentImageCount
        );
    }


    // ==========================================
    // 16. VALIDATE PRODUCT IMAGE CAPACITY
    // ==========================================

    public void validateProductImageCapacity(
            long currentImageCount,
            int requestedImageCount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (currentImageCount < 0) {

            throw new IllegalArgumentException(
                    "Product image count cannot be negative"
            );
        }

        if (requestedImageCount <= 0) {

            throw new IllegalArgumentException(
                    "Requested image count must be positive"
            );
        }

        int remainingCapacity =
                getRemainingImageCapacity(
                        currentImageCount,
                        settings
                );

        if (requestedImageCount > remainingCapacity) {

            throw new IllegalArgumentException(
                    "Maximum product image limit exceeded. "
                            + "Maximum allowed: "
                            + getMaximumProductImages(settings)
                            + ". Remaining capacity: "
                            + remainingCapacity
            );
        }
    }


    // ==========================================
    // 17. VALIDATE IMAGE UPLOAD SIZE
    // ==========================================

    public void validateImageUploadSize(
            long fileSize,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (fileSize <= 0) {

            throw new IllegalArgumentException(
                    "Image file cannot be empty"
            );
        }

        long maximumSize =
                getMaximumImageUploadSizeBytes(settings);

        if (fileSize > maximumSize) {

            throw new IllegalArgumentException(
                    "Image file exceeds the maximum upload size of "
                            + getMaximumImageUploadSizeMb(settings)
                            + " MB"
            );
        }
    }
}