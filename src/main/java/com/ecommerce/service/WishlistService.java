package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private static final String CURRENCY = "USD";


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final WishlistRepository wishlistRepository;

    private final CustomerRepository customerRepository;

    private final ProductRepository productRepository;

    private final InventoryRepository inventoryRepository;

    private final CartService cartService;

    private final ProductPricingService productPricingService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public WishlistService(
            WishlistRepository wishlistRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            CartService cartService,
            ProductPricingService productPricingService) {

        this.wishlistRepository = wishlistRepository;

        this.customerRepository = customerRepository;

        this.productRepository = productRepository;

        this.inventoryRepository = inventoryRepository;

        this.cartService = cartService;

        this.productPricingService = productPricingService;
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
            LocalDateTime pricingTime) {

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

        BigDecimal originalPrice =
                productPricingService.getOriginalPrice(
                        product
                );


        BigDecimal effectivePrice =
                productPricingService.getEffectivePrice(
                        product,
                        pricingTime
                );


        BigDecimal discountPercentage =
                productPricingService
                        .getEffectiveDiscountPercentage(
                                product,
                                pricingTime
                        );


        BigDecimal discountAmount =
                originalPrice.subtract(effectivePrice);


        boolean discountEffective =
                productPricingService.isDiscountEffective(
                        product,
                        pricingTime
                );


        // Determine whether product can be added to cart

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

        response.setCurrency(CURRENCY);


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
            List<Wishlist> wishlistItems) {


        // Use the same pricing timestamp for all items

        LocalDateTime pricingTime =
                LocalDateTime.now();


        // Map wishlist items

        List<WishlistItemResponse> items =
                wishlistItems.stream()

                        .map(item -> mapToItemResponse(
                                item,
                                pricingTime
                        ))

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

        response.setCurrency(CURRENCY);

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
            WishlistRequest request) {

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


        // Return response with current pricing

        return mapToItemResponse(
                savedWishlist,
                LocalDateTime.now()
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

        List<Wishlist> wishlistItems =
                wishlistRepository

                        .findByCustomerIdOrderByCreatedAtDesc(
                                customer.getId()
                        );

        return mapToWishlistResponse(
                customer,
                wishlistItems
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
            Long productId) {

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
            Long productId) {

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
            Long productId) {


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
        // CartService validates inventory and calculates
        // the latest effective product price.

        CartResponse cartResponse =
                cartService.addItemToCart(
                        email,
                        cartRequest
                );


        // Remove product from wishlist only after
        // the cart operation succeeds.

        wishlistRepository.delete(wishlist);


        // Return updated shopping cart

        return cartResponse;
    }

}