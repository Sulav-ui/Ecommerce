package com.ecommerce.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.InventoryRequest;
import com.ecommerce.dto.InventoryResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.StockAdjustmentRequest;
import com.ecommerce.dto.StockThresholdRequest;
import com.ecommerce.service.InventoryService;
import com.ecommerce.util.InventoryPagination;

import com.ecommerce.dto.StockAdjustmentRequest;

import org.springframework.transaction.annotation.Transactional;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/inventory")
public class InventoryAdminController {

    private final InventoryService inventoryService;

    public InventoryAdminController(
            InventoryService inventoryService) {

        this.inventoryService = inventoryService;
    }

    // 1. Initialize inventory
    @PostMapping
    public ResponseEntity<InventoryResponse> initializeInventory(
            @Valid @RequestBody InventoryRequest request) {

        InventoryResponse response =
                inventoryService.initializeInventory(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. Retrieve all inventory
    @GetMapping
    public ResponseEntity<PageResponse<InventoryResponse>>
            getAllInventory(

            @RequestParam(name = "page", defaultValue = "0")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "id")
            String sortBy,

            @RequestParam(name = "sortDirection",
                          defaultValue = "desc")
            String sortDirection) {

        Pageable pageable = InventoryPagination.createPageable(
                page, size, sortBy, sortDirection);

        Page<InventoryResponse> inventory =
                inventoryService.getAllInventory(pageable);

        return ResponseEntity.ok(
                new PageResponse<>(inventory));
    }

    // 3. Retrieve inventory by product ID
    @GetMapping("/{productId}")
    public ResponseEntity<InventoryResponse> getInventoryByProductId(
            @PathVariable("productId") Long productId) {

        return ResponseEntity.ok(
                inventoryService.getInventoryByProductId(productId));
    }

    // 4. Increase stock
    @PatchMapping("/{productId}/increase")
    public ResponseEntity<InventoryResponse> increaseStock(

            @PathVariable("productId") Long productId,
            @Valid @RequestBody StockAdjustmentRequest request) {

        return ResponseEntity.ok(
                inventoryService.increaseStock(
                        productId,
                        request.getQuantity()));
    }

    // 5. Decrease stock
    @PatchMapping("/{productId}/decrease")
    public ResponseEntity<InventoryResponse> decreaseStock(

            @PathVariable("productId") Long productId,
            @Valid @RequestBody StockAdjustmentRequest request) {

        return ResponseEntity.ok(
                inventoryService.decreaseStock(
                        productId,
                        request.getQuantity()));
    }

    // 6. Update low-stock threshold
    @PatchMapping("/{productId}/threshold")
    public ResponseEntity<InventoryResponse> updateThreshold(

            @PathVariable("productId") Long productId,
            @Valid @RequestBody StockThresholdRequest request) {

        return ResponseEntity.ok(
                inventoryService.updateLowStockThreshold(
                        productId,
                        request.getLowStockThreshold()));
    }

    // 7. Retrieve low-stock inventory
    @GetMapping("/low-stock")
    public ResponseEntity<PageResponse<InventoryResponse>>
            getLowStockInventory(

            @RequestParam(name = "page", defaultValue = "0")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "id")
            String sortBy,

            @RequestParam(name = "sortDirection",
                          defaultValue = "desc")
            String sortDirection) {

        Pageable pageable = InventoryPagination.createPageable(
                page, size, sortBy, sortDirection);

        Page<InventoryResponse> inventory =
                inventoryService.getLowStockInventory(pageable);

        return ResponseEntity.ok(
                new PageResponse<>(inventory));
    }

    // 8. Retrieve out-of-stock inventory
    @GetMapping("/out-of-stock")
    public ResponseEntity<PageResponse<InventoryResponse>>
            getOutOfStockInventory(

            @RequestParam(name = "page", defaultValue = "0")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "id")
            String sortBy,

            @RequestParam(name = "sortDirection",
                          defaultValue = "desc")
            String sortDirection) {

        Pageable pageable = InventoryPagination.createPageable(
                page, size, sortBy, sortDirection);

        Page<InventoryResponse> inventory =
                inventoryService.getOutOfStockInventory(pageable);

        return ResponseEntity.ok(
                new PageResponse<>(inventory));
    }
    
    
}