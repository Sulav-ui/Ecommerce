package com.ecommerce.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.ProductImageResponse;
import com.ecommerce.dto.StoredImageResponse;

@Service
public class ProductImageUploadService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ProductImageUploadService.class);

    private final ImageStorageService imageStorageService;

    private final ProductImageService productImageService;

    public ProductImageUploadService(
            ImageStorageService imageStorageService,
            ProductImageService productImageService) {

        this.imageStorageService = imageStorageService;
        this.productImageService = productImageService;
    }

    // Upload product image
    public ProductImageResponse uploadProductImage(
            Long productId,
            MultipartFile file,
            String altText,
            boolean primaryImage,
            Integer displayOrder) {

        validateUploadRequest(
                productId,
                file,
                altText,
                displayOrder);

        if (TransactionSynchronizationManager
                .isActualTransactionActive()) {

            throw new IllegalStateException(
                    "Image upload must execute outside "
                    + "an existing transaction");
        }

        if (!productImageService.canAddMoreImages(productId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Maximum product image limit reached");
        }

        StoredImageResponse storedImage =
                imageStorageService.store(file);

        try {

            return productImageService.registerUploadedImage(
                    productId,
                    storedImage,
                    altText,
                    primaryImage,
                    displayOrder);

        } catch (RuntimeException ex) {

            // Retain the file until the database outcome
            // can be safely reconciled.

            log.error(
                    "Image registration failed for storage key: {}",
                    storedImage.getStorageKey(),
                    ex);

            throw ex;
        }
    }

    // Validate upload request
    private void validateUploadRequest(
            Long productId,
            MultipartFile file,
            String altText,
            Integer displayOrder) {

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive");
        }

        if (file == null || file.isEmpty()) {

            throw new IllegalArgumentException(
                    "Image file is required");
        }

        if (altText != null && altText.length() > 255) {

            throw new IllegalArgumentException(
                    "Alternative text must not exceed "
                    + "255 characters");
        }

        if (displayOrder != null && displayOrder < 0) {

            throw new IllegalArgumentException(
                    "Display order cannot be negative");
        }
    }
}