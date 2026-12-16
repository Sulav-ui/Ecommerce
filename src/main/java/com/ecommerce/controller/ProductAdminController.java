package com.ecommerce.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.http.HttpStatus;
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

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.dto.ProductDiscountRequest;

import com.ecommerce.service.ProductService;

import com.ecommerce.util.ProductPagination;

import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasRole('ADMIN')")
public class ProductAdminController {


    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ProductService productService;


    // ==========================================
    // 2. CONSTRUCTOR
    // ==========================================

    public ProductAdminController(
            ProductService productService
    ) {

        this.productService = productService;
    }


    // ==========================================
    // 3. CREATE PRODUCT
    // ==========================================

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(

            @Valid
            @RequestBody ProductRequest request
    ) {

        ProductResponse response =
                productService.createProduct(request);

        return ResponseEntity

                .status(HttpStatus.CREATED)

                .body(response);
    }


    // ==========================================
    // 4. GET ALL PRODUCTS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>>
            getAllProducts(

            @RequestParam(
                    name = "categoryId",
                    required = false
            )
            Long categoryId,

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
                    defaultValue = "id"
            )
            String sortBy,

            @RequestParam(
                    name = "sortDirection",
                    defaultValue = "desc"
            )
            String sortDirection
    ) {

        Pageable pageable =
                ProductPagination.createPageable(

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        Page<ProductResponse> products;

        if (categoryId != null) {

            if (categoryId <= 0) {

                throw new IllegalArgumentException(
                        "Category ID must be positive"
                );
            }

            products =
                    productService.getProductsByCategory(

                            categoryId,

                            pageable
                    );

        } else {

            products =
                    productService.getAllProducts(
                            pageable
                    );
        }

        return ResponseEntity.ok(

                new PageResponse<>(products)
        );
    }


    // ==========================================
    // 5. GET PRODUCT BY ID
    // ==========================================

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse>
            getProductById(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.getProductById(id)
        );
    }


    // ==========================================
    // 6. GET PRODUCT BY SKU
    // ==========================================

    @GetMapping("/sku/{sku}")
    public ResponseEntity<ProductResponse>
            getProductBySku(

                    @PathVariable("sku")
                    String sku
            ) {

        return ResponseEntity.ok(

                productService.getProductBySku(sku)
        );
    }


    // ==========================================
    // 7. GET PRODUCTS BY ACTIVE STATUS
    // ==========================================

    @GetMapping("/status")
    public ResponseEntity<PageResponse<ProductResponse>>
            getProductsByStatus(

            @RequestParam(name = "active")
            boolean active,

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
                    defaultValue = "id"
            )
            String sortBy,

            @RequestParam(
                    name = "sortDirection",
                    defaultValue = "desc"
            )
            String sortDirection
    ) {

        Pageable pageable =
                ProductPagination.createPageable(

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        Page<ProductResponse> products =
                productService.getProductsByStatus(

                        active,

                        pageable
                );

        return ResponseEntity.ok(

                new PageResponse<>(products)
        );
    }


    // ==========================================
    // 8. GET DELETED PRODUCTS
    // ==========================================

    @GetMapping("/deleted")
    public ResponseEntity<PageResponse<ProductResponse>>
            getDeletedProducts(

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
                    defaultValue = "id"
            )
            String sortBy,

            @RequestParam(
                    name = "sortDirection",
                    defaultValue = "desc"
            )
            String sortDirection
    ) {

        Pageable pageable =
                ProductPagination.createPageable(

                        page,

                        size,

                        sortBy,

                        sortDirection
                );

        Page<ProductResponse> products =
                productService.getDeletedProducts(
                        pageable
                );

        return ResponseEntity.ok(

                new PageResponse<>(products)
        );
    }


    // ==========================================
    // 9. UPDATE PRODUCT
    // ==========================================

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse>
            updateProduct(

                    @PathVariable("id")
                    Long id,

                    @Valid
                    @RequestBody ProductRequest request
            ) {

        return ResponseEntity.ok(

                productService.updateProduct(

                        id,

                        request
                )
        );
    }


    // ==========================================
    // 10. ACTIVATE PRODUCT
    // ==========================================

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ProductResponse>
            activateProduct(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.activateProduct(id)
        );
    }


    // ==========================================
    // 11. DEACTIVATE PRODUCT
    // ==========================================

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ProductResponse>
            deactivateProduct(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.deactivateProduct(id)
        );
    }


    // ==========================================
    // 12. SOFT-DELETE PRODUCT
    // ==========================================

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(

            @PathVariable("id")
            Long id
    ) {

        productService.deleteProduct(id);

        return ResponseEntity

                .noContent()

                .build();
    }


    // ==========================================
    // 13. CONFIGURE PRODUCT DISCOUNT
    // ==========================================

    @PutMapping("/{id}/discount")
    public ResponseEntity<ProductResponse>
            updateProductDiscount(

                    @PathVariable("id")
                    Long id,

                    @Valid
                    @RequestBody ProductDiscountRequest request
            ) {

        ProductResponse response =
                productService.updateProductDiscount(

                        id,

                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 14. ACTIVATE PRODUCT DISCOUNT
    // ==========================================

    @PatchMapping("/{id}/discount/activate")
    public ResponseEntity<ProductResponse>
            activateProductDiscount(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.activateProductDiscount(id)
        );
    }


    // ==========================================
    // 15. DEACTIVATE PRODUCT DISCOUNT
    // ==========================================

    @PatchMapping("/{id}/discount/deactivate")
    public ResponseEntity<ProductResponse>
            deactivateProductDiscount(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.deactivateProductDiscount(id)
        );
    }


    // ==========================================
    // 16. REMOVE PRODUCT DISCOUNT
    // ==========================================

    @DeleteMapping("/{id}/discount")
    public ResponseEntity<ProductResponse>
            removeProductDiscount(

                    @PathVariable("id")
                    Long id
            ) {

        return ResponseEntity.ok(

                productService.removeProductDiscount(id)
        );
    }

}