package com.ecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.ecommerce.dto.ApplicationSettingSnapshot;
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

import com.ecommerce.event.InventoryNotificationPublisher;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;

    private final ProductRepository productRepository;

    private final InventoryNotificationPublisher
            inventoryNotificationPublisher;

    private final ApplicationSettingService
            applicationSettingService;

    private final InventoryConfigurationService
            inventoryConfigurationService;


    // ==========================================
    // CONSTRUCTOR INJECTION
    // ==========================================

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            InventoryNotificationPublisher inventoryNotificationPublisher,
            ApplicationSettingService applicationSettingService,
            InventoryConfigurationService inventoryConfigurationService) {

        this.inventoryRepository = inventoryRepository;

        this.productRepository = productRepository;

        this.inventoryNotificationPublisher =
                inventoryNotificationPublisher;

        this.applicationSettingService =
                applicationSettingService;

        this.inventoryConfigurationService =
                inventoryConfigurationService;
    }


    // ==========================================
    // 1. INITIALIZE INVENTORY
    // ==========================================

    @Transactional
    public InventoryResponse initializeInventory(
            InventoryRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Inventory request is required");
        }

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

        // Retrieve and lock product

        Product product = findProductForUpdate(productId);

        // Prevent duplicate inventory

        if (inventoryRepository.existsByProductId(productId)) {

            throw new DuplicateInventoryException(
                    "Inventory already exists for this product");
        }

        // Retrieve application configuration

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        // Resolve custom or configured default threshold

        int lowStockThreshold =
                resolveLowStockThreshold(
                        request.getLowStockThreshold(),
                        settings
                );

        // Create inventory

        Inventory inventory = new Inventory();

        inventory.setProduct(product);

        inventory.setTotalQuantity(
                request.getTotalQuantity());

        inventory.setReservedQuantity(0);

        inventory.setLowStockThreshold(
                lowStockThreshold);

        // Validate inventory state

        validateInventoryState(inventory);

        Inventory savedInventory;

        try {

            savedInventory =
                    inventoryRepository.saveAndFlush(inventory);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateInventoryException(
                    "Inventory could not be created due to "
                    + "a data constraint conflict");
        }

        // Publish initial inventory notification

        inventoryNotificationPublisher
                .publishInitialInventoryAlert(savedInventory);

        return mapToResponse(savedInventory);
    }


    // ==========================================
    // 2. INCREASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse increaseStock(
            Long productId,
            int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product

        findProductForUpdate(productId);

        // Lock inventory

        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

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

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate inventory notification

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // 3. DECREASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse decreaseStock(
            Long productId,
            int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product

        findProductForUpdate(productId);

        // Lock inventory

        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

        // Protect reserved stock

        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock");
        }

        // Decrease total stock

        inventory.setTotalQuantity(
                inventory.getTotalQuantity() - quantity);

        validateInventoryState(inventory);

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate low-stock and out-of-stock alerts

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // 4. RESERVE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse reserveStock(
            Long productId,
            int quantity) {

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

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

        // Check available stock

        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock");
        }

        // Reserve stock

        inventory.setReservedQuantity(
                inventory.getReservedQuantity() + quantity);

        validateInventoryState(inventory);

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate available inventory after reservation

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // 5. RELEASE STOCK
    // ==========================================

    @Transactional
    public InventoryResponse releaseStock(
            Long productId,
            int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product, including soft-deleted products

        productRepository
                .findByIdForInventoryUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        // Lock inventory

        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

        // Prevent releasing more than reserved

        if (quantity > inventory.getReservedQuantity()) {

            throw new InvalidStockOperationException(
                    "Cannot release more than the reserved quantity");
        }

        // Release reserved stock

        inventory.setReservedQuantity(
                inventory.getReservedQuantity() - quantity);

        validateInventoryState(inventory);

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate inventory status change

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // 6. CONFIRM STOCK
    // ==========================================

    @Transactional
    public InventoryResponse confirmStock(
            Long productId,
            int quantity) {

        validatePositiveQuantity(quantity);

        // Lock product, including soft-deleted products

        productRepository
                .findByIdForInventoryUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        // Lock inventory

        Inventory inventory =
                findInventoryForUpdate(productId);

        validateInventoryState(inventory);

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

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

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate inventory status change.
        // Normally available quantity remains unchanged.

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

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
            Long productId,
            Integer lowStockThreshold) {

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

        // Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

        // Update threshold

        inventory.setLowStockThreshold(lowStockThreshold);

        validateInventoryState(inventory);

        // Save inventory

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // Evaluate stock status using updated threshold

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // 12. GET CONFIGURED DEFAULT LOW-STOCK THRESHOLD
    // ==========================================

    @Transactional(readOnly = true)
    public int getDefaultLowStockThreshold() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return inventoryConfigurationService
                .getDefaultLowStockThreshold(settings);
    }


    // ==========================================
    // 13. RESTORE PURCHASED STOCK
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    InventoryResponse restorePurchasedStock(
            Long productId,
            int quantity) {

        // 1. Validate product ID

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive");
        }

        // 2. Validate restoration quantity

        validatePositiveQuantity(quantity);

        // 3. Lock product, including inactive
        // and soft-deleted products

        productRepository
                .findByIdForInventoryUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        // 4. Lock inventory

        Inventory inventory =
                findInventoryForUpdate(productId);

        // 5. Validate existing inventory state

        validateInventoryState(inventory);

        // 6. Capture previous inventory state

        int previousAvailableQuantity =
                inventory.getAvailableQuantity();

        int previousLowStockThreshold =
                inventory.getLowStockThreshold();

        int previousTotalQuantity =
                inventory.getTotalQuantity();

        int previousReservedQuantity =
                inventory.getReservedQuantity();

        // 7. Prevent integer overflow

        if (quantity > Integer.MAX_VALUE
                - previousTotalQuantity) {

            throw new InvalidStockOperationException(
                    "Restored stock exceeds the maximum allowed limit");
        }

        // 8. Restore purchased quantity
        //
        // Purchased stock was already deducted
        // during successful payment confirmation.
        //
        // Restore total quantity only.
        // Do not modify reserved quantity.

        inventory.setTotalQuantity(
                previousTotalQuantity + quantity);

        // 9. Verify reserved stock remains unchanged

        if (inventory.getReservedQuantity()
                != previousReservedQuantity) {

            throw new InvalidStockOperationException(
                    "Reserved quantity cannot change "
                    + "during purchased stock restoration");
        }

        // 10. Validate restored inventory state

        validateInventoryState(inventory);

        // 11. Verify available stock restoration

        if (inventory.getAvailableQuantity()
                != previousAvailableQuantity + quantity) {

            throw new InvalidStockOperationException(
                    "Restored available quantity is inconsistent");
        }

        // 12. Persist inventory within the existing
        // cancellation transaction

        Inventory updatedInventory =
                inventoryRepository.saveAndFlush(inventory);

        // 13. Preserve inventory notification behavior

        publishInventoryStatusChange(
                updatedInventory,
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        // 14. Return updated inventory

        return mapToResponse(updatedInventory);
    }


    // ==========================================
    // PRIVATE HELPER METHODS
    // ==========================================


    // ==========================================
    // 1. FIND PRODUCT
    // ==========================================

    private Product findProductOrThrow(Long productId) {

        return productRepository
                .findByIdAndDeletedFalse(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));
    }


    // ==========================================
    // 2. FIND AND LOCK PRODUCT
    // ==========================================

    private Product findProductForUpdate(Long productId) {

        return productRepository
                .findByIdAndDeletedFalseForUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));
    }


    // ==========================================
    // 3. FIND INVENTORY
    // ==========================================

    private Inventory findInventoryOrThrow(Long productId) {

        return inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for product ID: "
                                        + productId));
    }


    // ==========================================
    // 4. FIND AND LOCK INVENTORY
    // ==========================================

    private Inventory findInventoryForUpdate(Long productId) {

        return inventoryRepository
                .findByProductIdForUpdate(productId)
                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for product ID: "
                                        + productId));
    }


    // ==========================================
    // 5. VALIDATE POSITIVE QUANTITY
    // ==========================================

    private void validatePositiveQuantity(int quantity) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }
    }


    // ==========================================
    // 6. VALIDATE INVENTORY STATE
    // ==========================================

    private void validateInventoryState(
            Inventory inventory) {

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


    // ==========================================
    // 7. PUBLISH INVENTORY STATUS CHANGE
    // ==========================================

    private void publishInventoryStatusChange(
            Inventory inventory,
            int previousAvailableQuantity,
            int previousLowStockThreshold) {

        int currentAvailableQuantity =
                inventory.getAvailableQuantity();

        int currentLowStockThreshold =
                inventory.getLowStockThreshold();

        // Ignore changes when both available quantity
        // and low-stock threshold remain unchanged.

        if (previousAvailableQuantity
                    == currentAvailableQuantity

                && previousLowStockThreshold
                    == currentLowStockThreshold) {

            return;
        }

        // Ignore stock recovery from OUT_OF_STOCK
        // to LOW_STOCK or IN_STOCK.

        if (previousAvailableQuantity == 0
                && currentAvailableQuantity > 0) {

            return;
        }

        // Delegate stock status evaluation to publisher.

        inventoryNotificationPublisher
                .publishStockStatusChange(
                        inventory,
                        previousAvailableQuantity,
                        previousLowStockThreshold
                );
    }


    // ==========================================
    // 8. MAP ENTITY TO RESPONSE DTO
    // ==========================================

    private InventoryResponse mapToResponse(
            Inventory inventory) {

        InventoryResponse response =
                new InventoryResponse();

        response.setId(
                inventory.getId());

        response.setProductId(
                inventory.getProduct().getId());

        response.setProductName(
                inventory.getProduct().getName());

        response.setSku(
                inventory.getProduct().getSku());

        response.setTotalQuantity(
                inventory.getTotalQuantity());

        response.setReservedQuantity(
                inventory.getReservedQuantity());

        response.setAvailableQuantity(
                inventory.getAvailableQuantity());

        response.setLowStockThreshold(
                inventory.getLowStockThreshold());

        response.setStockStatus(
                inventory.getStockStatus());

        response.setCreatedAt(
                inventory.getCreatedAt());

        response.setUpdatedAt(
                inventory.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 9. RESOLVE LOW-STOCK THRESHOLD
    // ==========================================

    private int resolveLowStockThreshold(
            Integer requestedThreshold,
            ApplicationSettingSnapshot settings) {

        if (requestedThreshold != null) {

            if (requestedThreshold < 0) {

                throw new IllegalArgumentException(
                        "Low stock threshold cannot be negative");
            }

            return requestedThreshold;
        }

        // Use configured default when no custom
        // threshold is supplied.

        return inventoryConfigurationService
                .getDefaultLowStockThreshold(settings);
    }

}