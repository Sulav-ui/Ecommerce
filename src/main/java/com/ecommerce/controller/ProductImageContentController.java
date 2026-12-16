package com.ecommerce.controller;

import org.springframework.core.io.Resource;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.entity.ProductImage;

import com.ecommerce.repository.ProductImageRepository;

import com.ecommerce.service.ImageStorageService;


@RestController
@RequestMapping("/api/products/images/content")
public class ProductImageContentController {


    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ProductImageRepository productImageRepository;

    private final ImageStorageService imageStorageService;


    // ==========================================
    // 2. CONSTRUCTOR
    // ==========================================

    public ProductImageContentController(

            ProductImageRepository productImageRepository,

            ImageStorageService imageStorageService
    ) {

        this.productImageRepository = productImageRepository;

        this.imageStorageService = imageStorageService;
    }


    // ==========================================
    // 3. RETRIEVE PUBLIC IMAGE CONTENT
    // ==========================================

    @GetMapping("/{storageKey}")
    public ResponseEntity<Resource> getImageContent(

            @PathVariable String storageKey
    ) {

        validateStorageKey(storageKey);

        ProductImage image =
                productImageRepository

                        .findPublicImageByStorageKey(
                                storageKey
                        )

                        .orElseThrow(() ->

                                new ResponseStatusException(

                                        HttpStatus.NOT_FOUND,

                                        "Product image not found"
                                )
                        );

        MediaType mediaType =
                resolveMediaType(
                        image.getContentType()
                );

        Resource resource =
                imageStorageService.load(
                        storageKey
                );

        return ResponseEntity.ok()

                .contentType(mediaType)

                .cacheControl(
                        CacheControl.noStore()
                )

                .header(

                        "X-Content-Type-Options",

                        "nosniff"
                )

                .header(

                        HttpHeaders.CONTENT_DISPOSITION,

                        "inline"
                )

                .body(resource);
    }


    // ==========================================
    // 4. VALIDATE STORAGE KEY
    // ==========================================

    private void validateStorageKey(
            String storageKey
    ) {

        if (storageKey == null

                || !storageKey.matches(

                        "^[a-f0-9]{8}-"

                        + "[a-f0-9]{4}-"

                        + "[a-f0-9]{4}-"

                        + "[a-f0-9]{4}-"

                        + "[a-f0-9]{12}"

                        + "\\.(jpg|png)$"
                )) {

            throw new ResponseStatusException(

                    HttpStatus.NOT_FOUND,

                    "Product image not found"
            );
        }
    }


    // ==========================================
    // 5. RESOLVE SAFE CONTENT TYPE
    // ==========================================

    private MediaType resolveMediaType(
            String contentType
    ) {

        if ("image/jpeg".equals(contentType)) {

            return MediaType.IMAGE_JPEG;
        }

        if ("image/png".equals(contentType)) {

            return MediaType.IMAGE_PNG;
        }

        throw new ResponseStatusException(

                HttpStatus.NOT_FOUND,

                "Unsupported product image"
        );
    }

}