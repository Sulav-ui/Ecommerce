package com.ecommerce.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.ProductImageResponse;
import com.ecommerce.dto.StoredImageResponse;

@Service
public class ProductImageUploadService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final Logger log =
            LoggerFactory.getLogger(
                    ProductImageUploadService.class
            );

    private static final int MAX_ALT_TEXT_LENGTH = 255;


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final ImageStorageService imageStorageService;

    private final ProductImageService productImageService;

    private final ApplicationSettingService applicationSettingService;

    private final ProductConfigurationService productConfigurationService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public ProductImageUploadService(
            ImageStorageService imageStorageService,
            ProductImageService productImageService,
            ApplicationSettingService applicationSettingService,
            ProductConfigurationService productConfigurationService
    ) {

        this.imageStorageService = imageStorageService;

        this.productImageService = productImageService;

        this.applicationSettingService = applicationSettingService;

        this.productConfigurationService = productConfigurationService;
    }


    // ==========================================
    // 4. UPLOAD PRODUCT IMAGE
    // ==========================================

    public ProductImageResponse uploadProductImage(
            Long productId,
            MultipartFile file,
            String altText,
            boolean primaryImage,
            Integer displayOrder
    ) {

        validateUploadRequest(
                productId,
                file,
                altText,
                displayOrder
        );

        validateTransactionState();

        // Retrieve application configuration once
        // during upload preparation.

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        // Validate the uploaded file size before
        // writing anything to local storage.

        validateConfiguredFileSize(
                file,
                settings
        );

        // Preliminary image capacity validation.

        validateProductImageCapacity(
                productId,
                settings
        );

        // Store the image outside a database transaction.

        StoredImageResponse storedImage =
                imageStorageService.store(file);

        try {

            // ProductImageService performs the final
            // capacity validation under database locks.

            return productImageService.registerUploadedImage(
                    productId,
                    storedImage,
                    altText,
                    primaryImage,
                    displayOrder
            );

        } catch (RuntimeException ex) {

            // Retain the stored file until the database
            // transaction outcome can be safely reconciled.
            //
            // Do not blindly delete the file because
            // the database commit outcome may be uncertain.

            log.error(
                    "Image registration failed for product ID: {}, "
                            + "storage key: {}",
                    productId,
                    storedImage.getStorageKey(),
                    ex
            );

            throw ex;
        }
    }


    // ==========================================
    // 5. VALIDATE UPLOAD REQUEST
    // ==========================================

    private void validateUploadRequest(
            Long productId,
            MultipartFile file,
            String altText,
            Integer displayOrder
    ) {

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive"
            );
        }

        if (file == null || file.isEmpty()) {

            throw new IllegalArgumentException(
                    "Image file is required"
            );
        }

        if (altText != null
                && altText.length() > MAX_ALT_TEXT_LENGTH) {

            throw new IllegalArgumentException(
                    "Alternative text must not exceed "
                            + MAX_ALT_TEXT_LENGTH
                            + " characters"
            );
        }

        if (displayOrder != null && displayOrder < 0) {

            throw new IllegalArgumentException(
                    "Display order cannot be negative"
            );
        }
    }


    // ==========================================
    // 6. VALIDATE TRANSACTION STATE
    // ==========================================

    private void validateTransactionState() {

        if (TransactionSynchronizationManager
                .isActualTransactionActive()) {

            throw new IllegalStateException(
                    "Image upload must execute outside "
                            + "an existing transaction"
            );
        }
    }


    // ==========================================
    // 7. VALIDATE CONFIGURED FILE SIZE
    // ==========================================

    private void validateConfiguredFileSize(
            MultipartFile file,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        long fileSize =
                file.getSize();

        long maximumFileSize =
                productConfigurationService
                        .getMaximumImageUploadSizeBytes(
                                settings
                        );

        int maximumFileSizeMb =
                productConfigurationService
                        .getMaximumImageUploadSizeMb(
                                settings
                        );

        if (fileSize <= 0) {

            throw new IllegalArgumentException(
                    "Image file must not be empty"
            );
        }

        if (fileSize > maximumFileSize) {

            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Image file size must not exceed "
                            + maximumFileSizeMb
                            + " MB"
            );
        }

        productConfigurationService.validateImageUploadSize(
                fileSize,
                settings
        );
    }


    // ==========================================
    // 8. VALIDATE PRODUCT IMAGE CAPACITY
    // ==========================================

    private void validateProductImageCapacity(
            Long productId,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        boolean canAddMoreImages =
                productImageService.canAddMoreImages(
                        productId,
                        settings
                );

        if (!canAddMoreImages) {

            int maximumImages =
                    productConfigurationService
                            .getMaximumProductImages(
                                    settings
                            );

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Maximum product image limit reached. "
                            + "A product cannot have more than "
                            + maximumImages
                            + " images"
            );
        }
    }


    // ==========================================
    // 9. VALIDATE CONFIGURATION SNAPSHOT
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
    // 10. GET MAXIMUM IMAGE UPLOAD SIZE IN MB
    // ==========================================

    public int getMaximumUploadSizeMb() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return productConfigurationService
                .getMaximumImageUploadSizeMb(
                        settings
                );
    }


    // ==========================================
    // 11. GET MAXIMUM IMAGE UPLOAD SIZE IN BYTES
    // ==========================================

    public long getMaximumUploadSizeBytes() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return productConfigurationService
                .getMaximumImageUploadSizeBytes(
                        settings
                );
    }


    // ==========================================
    // 12. GET MAXIMUM PRODUCT IMAGES
    // ==========================================

    public int getMaximumProductImages() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return productConfigurationService
                .getMaximumProductImages(
                        settings
                );
    }
}