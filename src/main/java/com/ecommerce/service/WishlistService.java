package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.WishlistRequest;
import com.ecommerce.dto.WishlistItemResponse;
import com.ecommerce.dto.WishlistResponse;
import com.ecommerce.dto.AddCartItemRequest;
import com.ecommerce.dto.CartResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Wishlist;

import com.ecommerce.enums.InventoryStatus;

import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.exception.ProductNotFoundException;
import com.ecommerce.exception.ProductUnavailableException;
import com.ecommerce.exception.DuplicateWishlistItemException;
import com.ecommerce.exception.WishlistItemNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.InventoryRepository;
import com.ecommerce.repository.WishlistRepository;

@Service
@PreAuthorize("hasRole('CUSTOMER')")
public class WishlistService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO =
            BigDecimal.ZERO.setScale(2);


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final WishlistRepository wishlistRepository;

    private final CustomerRepository customerRepository;

    private final ProductRepository productRepository;

    private final InventoryRepository inventoryRepository;

    private final CartService cartService;

    private final ProductPricingService productPricingService;

    private final ApplicationSettingService
            applicationSettingService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public WishlistService(
            WishlistRepository wishlistRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            CartService cartService,
            ProductPricingService productPricingService,
            ApplicationSettingService applicationSettingService
    ) {

        this.wishlistRepository = wishlistRepository;

        this.customerRepository = customerRepository;

        this.productRepository = productRepository;

        this.inventoryRepository = inventoryRepository;

        this.cartService = cartService;

        this.productPricingService = productPricingService;

        this.applicationSettingService =
                applicationSettingService;
    }


    // ==========================================
    // 4. NORMALIZE CUSTOMER EMAIL
    // ==========================================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid customer identity"
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }


    // ==========================================
    // 5. VALIDATE CUSTOMER ACCOUNT
    // ==========================================

    private Customer validateCustomer(Customer customer) {

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 6. FIND CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        Customer customer = customerRepository

                .findByEmail(normalizeEmail(email))

                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"
                        )
                );

        return validateCustomer(customer);
    }


    // ==========================================
    // 7. FIND CUSTOMER WITH WRITE LOCK
    // ==========================================

    private Customer findCustomerForUpdate(String email) {

        Customer customer = customerRepository

                .findByEmailForUpdate(normalizeEmail(email))

                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"
                        )
                );

        return validateCustomer(customer);
    }


    // ==========================================
    // 8. VALIDATE PRODUCT ID
    // ==========================================

    private void validateProductId(Long productId) {

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid product ID"
            );
        }
    }


    // ==========================================
    // 9. FIND PRODUCT
    // ==========================================

    private Product findProduct(Long productId) {

        validateProductId(productId);

        return productRepository

                .findByIdAndDeletedFalse(productId)

                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 10. CHECK PRODUCT AVAILABILITY
    // ==========================================

    private boolean isProductAvailable(Product product) {

        Category category = product.getCategory();

        return product.isActive()

                && !product.isDeleted()

                && category != null

                && category.isActive()

                && !category.isDeleted();
    }


    // ==========================================
    // 11. MAP WISHLIST ITEM RESPONSE
    // ==========================================

    private WishlistItemResponse mapToItemResponse(
            Wishlist wishlist,
            LocalDateTime pricingTime,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        Product product = wishlist.getProduct();

        Category category = product.getCategory();


        // Check product availability

        boolean productAvailable =
                isProductAvailable(product);


        // Retrieve inventory

        Inventory inventory = inventoryRepository

                .findByProductId(product.getId())

                .orElse(null);


        int availableQuantity = 0;

        InventoryStatus stockStatus =
                InventoryStatus.OUT_OF_STOCK;


        if (inventory != null) {

            availableQuantity = Math.max(
                    0,
                    inventory.getAvailableQuantity()
            );

            stockStatus = inventory.getStockStatus();
        }


        // ======================================
        // PRODUCT PRICING
        // ======================================

        // Retrieve original product price

        BigDecimal originalPrice =
                productPricingService.getOriginalPrice(
                        product
                );


        // Calculate configuration-aware effective price

        BigDecimal effectivePrice =
                productPricingService.getEffectivePrice(
                        product,
                        pricingTime,
                        settings
                );


        // Retrieve effective discount percentage

        BigDecimal discountPercentage =
                productPricingService
                        .getEffectiveDiscountPercentage(
                                product,
                                pricingTime,
                                settings
                        );


        // Calculate actual discount amount

        BigDecimal discountAmount =
                originalPrice.subtract(effectivePrice);


        // Check whether discount is currently effective

        boolean discountEffective =
                productPricingService.isDiscountEffective(
                        product,
                        pricingTime,
                        settings
                );


        // Determine basic product eligibility for cart.
        // Actual cart capacity and combined quantity
        // are validated by CartService.

        boolean canAddToCart =
                productAvailable

                        && availableQuantity > 0

                        && effectivePrice.signum() > 0;


        // ======================================
        // BUILD RESPONSE
        // ======================================

        WishlistItemResponse response =
                new WishlistItemResponse();


        // Product information

        response.setId(wishlist.getId());

        response.setProductId(product.getId());

        response.setProductName(product.getName());

        response.setSku(product.getSku());

        response.setDescription(product.getDescription());

        response.setBrand(product.getBrand());

        response.setImageUrl(product.getImageUrl());


        // Pricing information

        response.setOriginalPrice(originalPrice);

        response.setPrice(effectivePrice);

        response.setDiscountPercentage(discountPercentage);

        response.setDiscountAmount(discountAmount);

        response.setDiscountEffective(discountEffective);

        response.setCurrency(
                settings.getCurrency()
        );


        // Category information

        if (category != null) {

            response.setCategoryId(category.getId());

            response.setCategoryName(category.getName());
        }


        // Inventory information

        response.setProductAvailable(productAvailable);

        response.setAvailableQuantity(availableQuantity);

        response.setStockStatus(stockStatus);

        response.setCanAddToCart(canAddToCart);


        // Audit information

        response.setCreatedAt(wishlist.getCreatedAt());

        return response;
    }


    // ==========================================
    // 12. MAP COMPLETE WISHLIST RESPONSE
    // ==========================================

    private WishlistResponse mapToWishlistResponse(
            Customer customer,
            List<Wishlist> wishlistItems,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);


        // Use the same pricing timestamp for all items

        LocalDateTime pricingTime =
                LocalDateTime.now();


        // Map all wishlist items using the same
        // application configuration snapshot.

        List<WishlistItemResponse> items =
                wishlistItems.stream()

                        .map(item ->
                                mapToItemResponse(
                                        item,
                                        pricingTime,
                                        settings
                                )
                        )

                        .toList();


        // Calculate total items

        long totalItems = items.size();


        // Calculate available items

        long availableItems = items.stream()

                .filter(
                        WishlistItemResponse::isCanAddToCart
                )

                .count();


        // Calculate unavailable items

        long unavailableItems =
                totalItems - availableItems;


        // Count products with actual price savings

        long discountedItems = items.stream()

                .filter(item ->
                        item.getDiscountAmount().signum() > 0
                )

                .count();


        // Calculate original wishlist value

        BigDecimal originalTotalValue = items.stream()

                .map(WishlistItemResponse::getOriginalPrice)

                .reduce(
                        ZERO,
                        BigDecimal::add
                );


        // Calculate total potential savings

        BigDecimal totalPotentialSavings = items.stream()

                .map(WishlistItemResponse::getDiscountAmount)

                .reduce(
                        ZERO,
                        BigDecimal::add
                );


        // Calculate effective wishlist value

        BigDecimal totalValue = items.stream()

                .map(WishlistItemResponse::getPrice)

                .reduce(
                        ZERO,
                        BigDecimal::add
                );


        // Build wishlist response

        WishlistResponse response =
                new WishlistResponse();

        response.setCustomerId(customer.getId());

        response.setItems(items);

        response.setTotalItems(totalItems);

        response.setAvailableItems(availableItems);

        response.setUnavailableItems(unavailableItems);

        response.setDiscountedItems(discountedItems);

        response.setOriginalTotalValue(originalTotalValue);

        response.setTotalPotentialSavings(
                totalPotentialSavings
        );

        response.setTotalValue(totalValue);

        response.setCurrency(
                settings.getCurrency()
        );

        response.setEmpty(items.isEmpty());

        return response;
    }


    // ==========================================
    // 13. ADD PRODUCT TO WISHLIST
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public WishlistItemResponse addToWishlist(
            String email,
            WishlistRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Wishlist request is required"
            );
        }


        // Validate product ID

        validateProductId(request.getProductId());


        // Retrieve authenticated customer with lock

        Customer customer =
                findCustomerForUpdate(email);


        // Retrieve application configuration

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Retrieve product

        Product product =
                findProduct(request.getProductId());


        // Validate product availability

        if (!isProductAvailable(product)) {

            throw new ProductUnavailableException(
                    "Product is currently unavailable"
            );
        }


        // Prevent duplicate wishlist entries

        boolean alreadyExists =
                wishlistRepository

                        .existsByCustomerIdAndProductId(
                                customer.getId(),
                                product.getId()
                        );


        if (alreadyExists) {

            throw new DuplicateWishlistItemException(
                    "Product already exists in your wishlist"
            );
        }


        // Create wishlist entry

        Wishlist wishlist = new Wishlist();

        wishlist.setCustomer(customer);

        wishlist.setProduct(product);


        // Save wishlist entry

        Wishlist savedWishlist =
                wishlistRepository.save(wishlist);


        // Return response using current configuration
        // and effective product pricing.

        return mapToItemResponse(
                savedWishlist,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 14. GET CUSTOMER WISHLIST
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public WishlistResponse getWishlist(String email) {

        Customer customer = findCustomer(email);


        // Retrieve configuration once for the
        // complete wishlist response.

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Retrieve customer's wishlist items

        List<Wishlist> wishlistItems =
                wishlistRepository

                        .findByCustomerIdOrderByCreatedAtDesc(
                                customer.getId()
                        );


        // Return configuration-aware wishlist

        return mapToWishlistResponse(
                customer,
                wishlistItems,
                settings
        );
    }


    // ==========================================
    // 15. REMOVE PRODUCT FROM WISHLIST
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public void removeFromWishlist(
            String email,
            Long productId
    ) {

        validateProductId(productId);

        Customer customer =
                findCustomerForUpdate(email);

        Wishlist wishlist = wishlistRepository

                .findByCustomerIdAndProductId(
                        customer.getId(),
                        productId
                )

                .orElseThrow(() ->
                        new WishlistItemNotFoundException(
                                "Product not found in your wishlist"
                        )
                );


        // Remove wishlist entry

        wishlistRepository.delete(wishlist);
    }


    // ==========================================
    // 16. CLEAR CUSTOMER WISHLIST
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public void clearWishlist(String email) {

        Customer customer =
                findCustomerForUpdate(email);


        // Delete all customer-owned wishlist entries

        wishlistRepository.deleteByCustomerId(
                customer.getId()
        );
    }


    // ==========================================
    // 17. COUNT WISHLIST PRODUCTS
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public long getWishlistCount(String email) {

        Customer customer = findCustomer(email);

        return wishlistRepository.countByCustomerId(
                customer.getId()
        );
    }


    // ==========================================
    // 18. CHECK IF PRODUCT EXISTS IN WISHLIST
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public boolean isProductInWishlist(
            String email,
            Long productId
    ) {

        validateProductId(productId);

        Customer customer = findCustomer(email);

        return wishlistRepository

                .existsByCustomerIdAndProductId(
                        customer.getId(),
                        productId
                );
    }


    // ==========================================
    // 19. MOVE WISHLIST PRODUCT TO CART
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CartResponse moveToCart(
            String email,
            Long productId
    ) {

        // Validate product ID

        validateProductId(productId);


        // Find authenticated customer with write lock

        Customer customer =
                findCustomerForUpdate(email);


        // Find customer-owned wishlist entry

        Wishlist wishlist = wishlistRepository

                .findByCustomerIdAndProductId(
                        customer.getId(),
                        productId
                )

                .orElseThrow(() ->
                        new WishlistItemNotFoundException(
                                "Product not found in your wishlist"
                        )
                );


        // Create cart request

        AddCartItemRequest cartRequest =
                new AddCartItemRequest();

        cartRequest.setProductId(productId);

        cartRequest.setQuantity(1);


        // Add product to cart.
        //
        // CartService is responsible for:
        //
        // 1. Product availability validation
        // 2. Available inventory validation
        // 3. Maximum distinct cart items
        // 4. Maximum quantity per item
        // 5. Combined quantity validation
        // 6. Configuration-aware product pricing
        // 7. Checkout eligibility

        CartResponse cartResponse =
                cartService.addItemToCart(
                        email,
                        cartRequest
                );


        // Remove product from wishlist only after
        // the cart operation succeeds.
        //
        // Both operations participate in the same
        // database transaction.

        wishlistRepository.delete(wishlist);


        // Return updated shopping cart

        return cartResponse;
    }


    // ==========================================
    // 20. VALIDATE CONFIGURATION SNAPSHOT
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
}