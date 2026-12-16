package com.ecommerce.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.dto.ProductImageRequest;
import com.ecommerce.dto.ProductImageUpdateRequest;
import com.ecommerce.dto.ProductImageOrderRequest;
import com.ecommerce.dto.ProductImageResponse;

import com.ecommerce.service.ProductImageService;
import com.ecommerce.service.ProductImageUploadService;

import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/admin/products/{productId}/images")
@PreAuthorize("hasRole('ADMIN')")
public class ProductImageAdminController {


    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final int MAX_IMAGES_PER_PRODUCT = 10;


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final ProductImageService productImageService;

    private final ProductImageUploadService productImageUploadService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public ProductImageAdminController(

            ProductImageService productImageService,

            ProductImageUploadService productImageUploadService
    ) {

        this.productImageService = productImageService;

        this.productImageUploadService =
                productImageUploadService;
    }


    // ==========================================
    // 4. ADD EXTERNAL PRODUCT IMAGE
    // ==========================================

    @PostMapping(
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<ProductImageResponse>
            addProductImage(

                    @PathVariable("productId")
                    Long productId,

                    @Valid
                    @RequestBody ProductImageRequest request
            ) {

        ProductImageResponse response =
                productImageService.addProductImage(

                        productId,

                        request
                );

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(response);
    }


    // ==========================================
    // 5. UPLOAD PRODUCT IMAGE FILE
    // ==========================================

    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<ProductImageResponse>
            uploadProductImage(

                    @PathVariable("productId")
                    Long productId,

                    @RequestParam("file")
                    MultipartFile file,

                    @RequestParam(
                            name = "altText",
                            required = false
                    )
                    String altText,

                    @RequestParam(
                            name = "primaryImage",
                            defaultValue = "false"
                    )
                    boolean primaryImage,

                    @RequestParam(
                            name = "displayOrder",
                            required = false
                    )
                    Integer displayOrder
            ) {

        ProductImageResponse response =
                productImageUploadService.uploadProductImage(

                        productId,

                        file,

                        altText,

                        primaryImage,

                        displayOrder
                );

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(response);
    }


    // ==========================================
    // 6. GET ALL PRODUCT IMAGES
    // ==========================================

    @GetMapping
    public ResponseEntity<List<ProductImageResponse>>
            getProductImages(

                    @PathVariable("productId")
                    Long productId
            ) {

        List<ProductImageResponse> images =
                productImageService.getProductImages(
                        productId
                );

        return ResponseEntity.ok(images);
    }


    // ==========================================
    // 7. GET PRODUCT IMAGE BY ID
    // ==========================================

    @GetMapping("/{imageId}")
    public ResponseEntity<ProductImageResponse>
            getProductImageById(

                    @PathVariable("productId")
                    Long productId,

                    @PathVariable("imageId")
                    Long imageId
            ) {

        ProductImageResponse response =
                productImageService.getProductImageById(

                        productId,

                        imageId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. GET PRIMARY PRODUCT IMAGE
    // ==========================================

    @GetMapping("/primary")
    public ResponseEntity<ProductImageResponse>
            getPrimaryImage(

                    @PathVariable("productId")
                    Long productId
            ) {

        ProductImageResponse response =
                productImageService.getPrimaryImage(
                        productId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 9. UPDATE PRODUCT IMAGE
    // ==========================================

    @PatchMapping("/{imageId}")
    public ResponseEntity<ProductImageResponse>
            updateProductImage(

                    @PathVariable("productId")
                    Long productId,

                    @PathVariable("imageId")
                    Long imageId,

                    @Valid
                    @RequestBody ProductImageUpdateRequest request
            ) {

        ProductImageResponse response =
                productImageService.updateProductImage(

                        productId,

                        imageId,

                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 10. SET PRIMARY PRODUCT IMAGE
    // ==========================================

    @PatchMapping("/{imageId}/primary")
    public ResponseEntity<ProductImageResponse>
            setPrimaryImage(

                    @PathVariable("productId")
                    Long productId,

                    @PathVariable("imageId")
                    Long imageId
            ) {

        ProductImageResponse response =
                productImageService.setPrimaryImage(

                        productId,

                        imageId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 11. REORDER PRODUCT IMAGES
    // ==========================================

    @PutMapping("/reorder")
    public ResponseEntity<List<ProductImageResponse>>
            reorderImages(

                    @PathVariable("productId")
                    Long productId,

                    @Valid
                    @RequestBody ProductImageOrderRequest request
            ) {

        List<ProductImageResponse> images =
                productImageService.reorderImages(

                        productId,

                        request
                );

        return ResponseEntity.ok(images);
    }


    // ==========================================
    // 12. DELETE PRODUCT IMAGE
    // ==========================================

    @DeleteMapping("/{imageId}")
    public ResponseEntity<Void> deleteProductImage(

            @PathVariable("productId")
            Long productId,

            @PathVariable("imageId")
            Long imageId
    ) {

        productImageService.deleteProductImage(

                productId,

                imageId
        );

        return ResponseEntity

                .noContent()

                .build();
    }


    // ==========================================
    // 13. DELETE ALL PRODUCT IMAGES
    // ==========================================

    @DeleteMapping
    public ResponseEntity<Void> deleteAllProductImages(

            @PathVariable("productId")
            Long productId
    ) {

        productImageService.deleteAllProductImages(
                productId
        );

        return ResponseEntity

                .noContent()

                .build();
    }


    // ==========================================
    // 14. GET PRODUCT IMAGE COUNT
    // ==========================================

    @GetMapping("/count")
    public ResponseEntity<Map<String, Object>>
            countProductImages(

                    @PathVariable("productId")
                    Long productId
            ) {

        long count =
                productImageService.countProductImages(
                        productId
                );

        return ResponseEntity.ok(

                Map.of(

                        "productId", productId,

                        "imageCount", count
                )
        );
    }


    // ==========================================
    // 15. GET PRODUCT IMAGE CAPACITY
    // ==========================================

    @GetMapping("/capacity")
    public ResponseEntity<Map<String, Object>>
            getImageCapacity(

                    @PathVariable("productId")
                    Long productId
            ) {

        long imageCount =
                productImageService.countProductImages(
                        productId
                );

        long remainingCapacity =
                Math.max(

                        0,

                        MAX_IMAGES_PER_PRODUCT - imageCount
                );

        boolean canAddMore =
                remainingCapacity > 0;

        return ResponseEntity.ok(

                Map.of(

                        "productId", productId,

                        "imageCount", imageCount,

                        "maximumImages",
                        MAX_IMAGES_PER_PRODUCT,

                        "remainingCapacity",
                        remainingCapacity,

                        "canAddMoreImages",
                        canAddMore
                )
        );
    }

}