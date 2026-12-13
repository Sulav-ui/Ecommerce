
package com.ecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.ecommerce.dto.InventoryRequest;
import com.ecommerce.dto.InventoryResponse;

import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Product;

import com.ecommerce.exception.InventoryNotFoundException;
import com.ecommerce.exception.ProductNotFoundException;
import com.ecommerce.exception.InvalidStockOperationException;
import com.ecommerce.exception.InsufficientStockException;
import com.ecommerce.exception.DuplicateInventoryException;

import com.ecommerce.repository.InventoryRepository;
import com.ecommerce.repository.ProductRepository;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;

    // Constructor injection
    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository) {

        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
    }

    // ==========================================
    // 1. INITIALIZE INVENTORY
    // ==========================================

    @Transactional
    public InventoryResponse initializeInventory(
            InventoryRequest request) {

        Long productId = request.getProductId();

        // Validate product ID
        if (productId == null || productId <= 0) {
            throw new IllegalArgumentException(
                    "Product ID must be positive");
        }

        // Validate initial stock
        if (request.getTotalQuantity() == null
                || request.getTotalQuantity() < 0) {

            throw new IllegalArgumentException(
                    "Total quantity cannot be negative or null");
        }

        // Validate low-stock threshold
        if (request.getLowStockThreshold() == null
                || request.getLowStockThreshold() < 0) {

            throw new IllegalArgumentException(
                    "Low stock threshold cannot be negative or null");
        }

        // Retrieve and lock product
        Product product = findProductForUpdate(productId);

        // Prevent duplicate inventory
        if (inventoryRepository.existsByProductId(productId)) {

            throw new DuplicateInventoryException(
                    "Inventory already exists for this product");
        }

        // Create inventory
        Inventory inventory = new Inventory();

        inventory.setProduct(product);
        inventory.setTotalQuantity(request.getTotalQuantity());
        inventory.setReservedQuantity(0);
        inventory.setLowStockThreshold(
                request.getLowStockThreshold());

        // Validate inventory state
        validateInventoryState(inventory);

        try {

            Inventory savedInventory =
                    inventoryRepository.saveAndFlush(inventory);

            return mapToResponse(savedInventory);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateInventoryException(
                    "Inventory could not be created due to a data constraint conflict");
        }
    }

    // ==========================================
    // 2. INCREASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse increaseStock(
            Long productId, int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product
        findProductForUpdate(productId);

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Prevent integer overflow
        if (quantity > Integer.MAX_VALUE
                - inventory.getTotalQuantity()) {

            throw new InvalidStockOperationException(
                    "Stock quantity exceeds the maximum allowed limit");
        }

        // Increase total stock
        inventory.setTotalQuantity(
                inventory.getTotalQuantity() + quantity);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // 3. DECREASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse decreaseStock(
            Long productId, int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product
        findProductForUpdate(productId);

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Protect reserved stock
        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock");
        }

        // Decrease total stock
        inventory.setTotalQuantity(
                inventory.getTotalQuantity() - quantity);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // 4. RESERVE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse reserveStock(
            Long productId, int quantity) {

        validatePositiveQuantity(quantity);

        // Verify and lock product
        Product product = findProductForUpdate(productId);

        // Prevent reservations for unavailable products
        if (!product.isActive()
                || !product.getCategory().isActive()
                || product.getCategory().isDeleted()) {

            throw new InvalidStockOperationException(
                    "Product is not available for purchase");
        }

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Check available stock
        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock");
        }

        // Reserve stock
        inventory.setReservedQuantity(
                inventory.getReservedQuantity() + quantity);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // 5. RELEASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse releaseStock(
            Long productId, int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product, including soft-deleted products
        productRepository.findByIdForInventoryUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Prevent releasing more than reserved
        if (quantity > inventory.getReservedQuantity()) {

            throw new InvalidStockOperationException(
                    "Cannot release more than the reserved quantity");
        }

        // Release reserved stock
        inventory.setReservedQuantity(
                inventory.getReservedQuantity() - quantity);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // 6. CONFIRM STOCK
    // ==========================================

    @Transactional
    public InventoryResponse confirmStock(
            Long productId, int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product, including soft-deleted products
        productRepository.findByIdForInventoryUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Ensure sufficient reserved stock
        if (quantity > inventory.getReservedQuantity()) {

            throw new InvalidStockOperationException(
                    "Cannot confirm more than the reserved quantity");
        }

        // Deduct total stock
        inventory.setTotalQuantity(
                inventory.getTotalQuantity() - quantity);

        // Deduct reserved stock
        inventory.setReservedQuantity(
                inventory.getReservedQuantity() - quantity);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // 7. GET INVENTORY BY PRODUCT ID
    // ==========================================

    @Transactional(readOnly = true)
    public InventoryResponse getInventoryByProductId(
            Long productId) {

        // Verify product exists
        findProductOrThrow(productId);

        // Retrieve inventory
        Inventory inventory =
                findInventoryOrThrow(productId);

        return mapToResponse(inventory);
    }

    // ==========================================
    // 8. GET ALL INVENTORY
    // ==========================================

    @Transactional(readOnly = true)
    public Page<InventoryResponse> getAllInventory(
            Pageable pageable) {

        return inventoryRepository
                .findByProductDeletedFalse(pageable)
                .map(this::mapToResponse);
    }

    // ==========================================
    // 9. GET LOW-STOCK INVENTORY
    // ==========================================

    @Transactional(readOnly = true)
    public Page<InventoryResponse> getLowStockInventory(
            Pageable pageable) {

        return inventoryRepository
                .findLowStockInventory(pageable)
                .map(this::mapToResponse);
    }

    // ==========================================
    // 10. GET OUT-OF-STOCK INVENTORY
    // ==========================================

    @Transactional(readOnly = true)
    public Page<InventoryResponse> getOutOfStockInventory(
            Pageable pageable) {

        return inventoryRepository
                .findOutOfStockInventory(pageable)
                .map(this::mapToResponse);
    }

    // ==========================================
    // 11. UPDATE LOW-STOCK THRESHOLD
    // ==========================================

    @Transactional
    public InventoryResponse updateLowStockThreshold(
            Long productId, Integer lowStockThreshold) {

        // Validate threshold
        if (lowStockThreshold == null
                || lowStockThreshold < 0) {

            throw new IllegalArgumentException(
                    "Low stock threshold must be zero or greater");
        }

        // Verify and lock product
        findProductForUpdate(productId);

        // Lock inventory
        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Update threshold
        inventory.setLowStockThreshold(lowStockThreshold);

        validateInventoryState(inventory);

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        return mapToResponse(updatedInventory);
    }

    // ==========================================
    // PRIVATE HELPER METHODS
    // ==========================================

    // 1. Find product
    private Product findProductOrThrow(Long productId) {

        return productRepository
                .findByIdAndDeletedFalse(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));
    }

    // 2. Find and lock product
    private Product findProductForUpdate(Long productId) {

        return productRepository
                .findByIdAndDeletedFalseForUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));
    }

    // 3. Find inventory
    private Inventory findInventoryOrThrow(Long productId) {

        return inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for product ID: "
                                        + productId));
    }

    // 4. Find and lock inventory
    private Inventory findInventoryForUpdate(Long productId) {

        return inventoryRepository
                .findByProductIdForUpdate(productId)
                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for product ID: "
                                        + productId));
    }

    // 5. Validate positive quantity
    private void validatePositiveQuantity(int quantity) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }
    }

    // 6. Validate inventory state
    private void validateInventoryState(Inventory inventory) {

        if (inventory.getTotalQuantity() < 0) {

            throw new InvalidStockOperationException(
                    "Total quantity cannot be negative");
        }

        if (inventory.getReservedQuantity() < 0) {

            throw new InvalidStockOperationException(
                    "Reserved quantity cannot be negative");
        }

        if (inventory.getReservedQuantity()
                > inventory.getTotalQuantity()) {

            throw new InvalidStockOperationException(
                    "Reserved quantity cannot exceed total quantity");
        }

        if (inventory.getLowStockThreshold() < 0) {

            throw new InvalidStockOperationException(
                    "Low stock threshold cannot be negative");
        }
    }

    // 7. Map entity to response DTO
    private InventoryResponse mapToResponse(
            Inventory inventory) {

        InventoryResponse response = new InventoryResponse();

        response.setId(inventory.getId());
        response.setProductId(inventory.getProduct().getId());
        response.setProductName(inventory.getProduct().getName());
        response.setSku(inventory.getProduct().getSku());

        response.setTotalQuantity(inventory.getTotalQuantity());
        response.setReservedQuantity(inventory.getReservedQuantity());
        response.setAvailableQuantity(inventory.getAvailableQuantity());
        response.setLowStockThreshold(inventory.getLowStockThreshold());
        response.setStockStatus(inventory.getStockStatus());

        response.setCreatedAt(inventory.getCreatedAt());
        response.setUpdatedAt(inventory.getUpdatedAt());

        return response;
    }
}
