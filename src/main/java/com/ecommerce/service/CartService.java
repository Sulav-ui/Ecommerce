package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Inventory;

import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.InventoryRepository;

import com.ecommerce.exception.CartNotFoundException;
import com.ecommerce.exception.CartItemNotFoundException;
import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.exception.ProductNotFoundException;
import com.ecommerce.exception.ProductUnavailableException;
import com.ecommerce.exception.InventoryNotFoundException;
import com.ecommerce.exception.InsufficientStockException;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.AddCartItemRequest;
import com.ecommerce.dto.UpdateCartItemRequest;
import com.ecommerce.dto.CartItemResponse;
import com.ecommerce.dto.CartResponse;

@Service
public class CartService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO =
            BigDecimal.ZERO.setScale(2);


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final CartRepository cartRepository;

    private final CartItemRepository cartItemRepository;

    private final CustomerRepository customerRepository;

    private final ProductRepository productRepository;

    private final InventoryRepository inventoryRepository;

    private final ProductPricingService productPricingService;

    private final ApplicationSettingService
            applicationSettingService;

    private final CartConfigurationService
            cartConfigurationService;

    private final PaymentConfigurationService
            paymentConfigurationService;


    // ==========================================
    // 3. CONSTRUCTOR INJECTION
    // ==========================================

    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            ProductPricingService productPricingService,
            ApplicationSettingService applicationSettingService,
            CartConfigurationService cartConfigurationService,
            PaymentConfigurationService paymentConfigurationService
    ) {

        this.cartRepository = cartRepository;

        this.cartItemRepository = cartItemRepository;

        this.customerRepository = customerRepository;

        this.productRepository = productRepository;

        this.inventoryRepository = inventoryRepository;

        this.productPricingService = productPricingService;

        this.applicationSettingService =
                applicationSettingService;

        this.cartConfigurationService =
                cartConfigurationService;

        this.paymentConfigurationService =
                paymentConfigurationService;
    }


    // ==========================================
    // 4. RETRIEVE AUTHENTICATED CUSTOMER
    // ==========================================

    private Customer getCustomerByEmail(
            String email
    ) {

        return customerRepository.findByEmail(email)

                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"
                        )
                );
    }


    // ==========================================
    // 5. RETRIEVE AND LOCK CUSTOMER
    // ==========================================

    private Customer getCustomerForUpdate(
            String email
    ) {

        return customerRepository.findByEmailForUpdate(email)

                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"
                        )
                );
    }


    // ==========================================
    // 6. RETRIEVE EXISTING CART
    // ==========================================

    private Cart findCartOrThrow(
            Long customerId
    ) {

        return cartRepository.findByCustomerId(customerId)

                .orElseThrow(() ->
                        new CartNotFoundException(
                                "Shopping cart not found"
                        )
                );
    }


    // ==========================================
    // 7. RETRIEVE OR CREATE CART
    // ==========================================

    private Cart getOrCreateCart(
            Customer customer
    ) {

        return cartRepository

                .findByCustomerId(customer.getId())

                .orElseGet(() -> {

                    Cart cart = new Cart();

                    cart.setCustomer(customer);

                    return cartRepository.saveAndFlush(cart);
                });
    }


    // ==========================================
    // 8. RETRIEVE OWNED CART ITEM
    // ==========================================

    private CartItem findOwnedCartItem(
            Long itemId,
            Long cartId
    ) {

        return cartItemRepository

                .findByIdAndCartId(itemId, cartId)

                .orElseThrow(() ->
                        new CartItemNotFoundException(
                                "Cart item not found"
                        )
                );
    }


    // ==========================================
    // 9. RETRIEVE AVAILABLE PRODUCT
    // ==========================================

    private Product findAvailableProduct(
            Long productId
    ) {

        Product product = productRepository

                .findByIdAndDeletedFalse(productId)

                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );

        if (!isProductAvailable(product)) {

            throw new ProductUnavailableException(
                    "Product is not available for purchase"
            );
        }

        return product;
    }


    // ==========================================
    // 10. CHECK PRODUCT AVAILABILITY
    // ==========================================

    private boolean isProductAvailable(
            Product product
    ) {

        return product.isActive()

                && !product.isDeleted()

                && product.getCategory().isActive()

                && !product.getCategory().isDeleted();
    }


    // ==========================================
    // 11. VALIDATE QUANTITY
    // ==========================================

    private void validateQuantity(
            Integer quantity
    ) {

        if (quantity == null || quantity <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE AVAILABLE STOCK
    // ==========================================

    private void validateAvailableStock(
            Long productId,
            int quantity
    ) {

        Inventory inventory = inventoryRepository

                .findByProductId(productId)

                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for this product"
                        )
                );

        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock"
            );
        }
    }


    // ==========================================
    // 13. UPDATE CART TIMESTAMP
    // ==========================================

    private void updateCartTimestamp(
            Cart cart
    ) {

        cart.setUpdatedAt(LocalDateTime.now());

        cartRepository.saveAndFlush(cart);
    }


    // ==========================================
    // 14. ADD ITEM TO CART
    // ==========================================

    @Transactional
    public CartResponse addItemToCart(
            String email,
            AddCartItemRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Add cart item request is required"
            );
        }

        Long productId = request.getProductId();

        Integer quantity = request.getQuantity();


        // Validate product ID

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive"
            );
        }


        // Validate requested quantity

        validateQuantity(quantity);


        // Retrieve and lock authenticated customer

        Customer customer =
                getCustomerForUpdate(email);


        // Retrieve configuration snapshot

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Verify product availability

        Product product =
                findAvailableProduct(productId);


        // Retrieve or create shopping cart

        Cart cart =
                getOrCreateCart(customer);


        // Retrieve current number of distinct cart items

        long currentItemCount =
                cartItemRepository.countByCartId(
                        cart.getId()
                );


        // Check whether product already exists

        Optional<CartItem> existingItem =
                cartItemRepository

                        .findByCartIdAndProductId(
                                cart.getId(),
                                productId
                        );


        // Resolve current quantity

        int currentQuantity =
                existingItem

                        .map(CartItem::getQuantity)

                        .orElse(0);


        // Validate configured cart capacity and quantity.
        // This also protects against integer overflow.

        int newQuantity =
                cartConfigurationService.validateAddToCart(
                        currentItemCount,
                        existingItem.isPresent(),
                        currentQuantity,
                        quantity,
                        settings
                );


        // Validate combined quantity against inventory

        validateAvailableStock(
                productId,
                newQuantity
        );


        if (existingItem.isPresent()) {

            CartItem cartItem =
                    existingItem.get();


            // Update existing cart item

            cartItem.setQuantity(newQuantity);

            cartItemRepository.saveAndFlush(cartItem);

        } else {


            // Create new cart item

            CartItem cartItem = new CartItem();

            cartItem.setCart(cart);

            cartItem.setProduct(product);

            cartItem.setQuantity(newQuantity);

            cartItemRepository.saveAndFlush(cartItem);
        }


        // Update cart modification timestamp

        updateCartTimestamp(cart);


        // Return cart using the same configuration snapshot

        return mapToCartResponse(
                cart,
                settings
        );
    }


    // ==========================================
    // 15. MAP CART ITEM RESPONSE
    // ==========================================

    private CartItemResponse mapToCartItemResponse(
            CartItem cartItem,
            LocalDateTime pricingTime,
            ApplicationSettingSnapshot settings
    ) {

        Product product =
                cartItem.getProduct();

        int quantity =
                cartItem.getQuantity();


        // Retrieve available inventory

        int availableQuantity =
                inventoryRepository

                        .findByProductId(product.getId())

                        .map(Inventory::getAvailableQuantity)

                        .orElse(0);


        // Retrieve original product price

        BigDecimal originalUnitPrice =
                productPricingService.getOriginalPrice(
                        product
                );


        // Calculate configuration-aware selling price

        BigDecimal effectiveUnitPrice =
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


        // Calculate discount amount per unit

        BigDecimal discountAmount =
                originalUnitPrice.subtract(
                        effectiveUnitPrice
                );


        // Check whether discount is currently effective

        boolean discountEffective =
                productPricingService.isDiscountEffective(
                        product,
                        pricingTime,
                        settings
                );


        // Calculate original subtotal

        BigDecimal originalSubtotal =
                originalUnitPrice.multiply(
                        BigDecimal.valueOf(quantity)
                );


        // Calculate discounted subtotal

        BigDecimal subtotal =
                effectiveUnitPrice.multiply(
                        BigDecimal.valueOf(quantity)
                );


        // Calculate total savings for this cart item

        BigDecimal totalSavings =
                originalSubtotal.subtract(subtotal);


        // Check product availability

        boolean productAvailable =
                isProductAvailable(product);


        // Check sufficient inventory

        boolean sufficientStock =
                availableQuantity >= quantity;


        // Map entity to response DTO

        CartItemResponse response =
                new CartItemResponse();


        // Product information

        response.setId(cartItem.getId());

        response.setProductId(product.getId());

        response.setProductName(product.getName());

        response.setSku(product.getSku());

        response.setImageUrl(product.getImageUrl());


        // Pricing information

        response.setOriginalUnitPrice(
                originalUnitPrice
        );

        response.setUnitPrice(
                effectiveUnitPrice
        );

        response.setDiscountPercentage(
                discountPercentage
        );

        response.setDiscountAmount(
                discountAmount
        );

        response.setDiscountEffective(
                discountEffective
        );

        response.setQuantity(quantity);

        response.setOriginalSubtotal(
                originalSubtotal
        );

        response.setSubtotal(subtotal);

        response.setTotalSavings(totalSavings);


        // Inventory information

        response.setAvailableQuantity(
                availableQuantity
        );

        response.setProductAvailable(
                productAvailable
        );

        response.setSufficientStock(
                sufficientStock
        );


        // Audit information

        response.setCreatedAt(
                cartItem.getCreatedAt()
        );

        response.setUpdatedAt(
                cartItem.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 16. MAP COMPLETE CART RESPONSE
    // ==========================================

    private CartResponse mapToCartResponse(
            Cart cart,
            ApplicationSettingSnapshot settings
    ) {

        // Use a single pricing timestamp for all items

        LocalDateTime pricingTime =
                LocalDateTime.now();


        // Retrieve and map all cart items

        List<CartItemResponse> items =
                cartItemRepository

                        .findByCartIdOrderByIdAsc(
                                cart.getId()
                        )

                        .stream()

                        .map(item ->
                                mapToCartItemResponse(
                                        item,
                                        pricingTime,
                                        settings
                                )
                        )

                        .toList();


        // Calculate total quantity

        long totalQuantity = items.stream()

                .mapToLong(
                        CartItemResponse::getQuantity
                )

                .sum();


        // Calculate original cart amount

        BigDecimal originalTotalAmount =
                items.stream()

                        .map(
                                CartItemResponse
                                        ::getOriginalSubtotal
                        )

                        .reduce(
                                ZERO,
                                BigDecimal::add
                        );


        // Calculate total product discount savings

        BigDecimal totalProductSavings =
                items.stream()

                        .map(
                                CartItemResponse
                                        ::getTotalSavings
                        )

                        .reduce(
                                ZERO,
                                BigDecimal::add
                        );


        // Calculate discounted cart amount

        BigDecimal totalAmount =
                items.stream()

                        .map(
                                CartItemResponse
                                        ::getSubtotal
                        )

                        .reduce(
                                ZERO,
                                BigDecimal::add
                        );


        // Determine configuration-aware checkout eligibility

        boolean checkoutEligible =
                determineCheckoutEligibility(
                        items,
                        settings
                );


        // Build cart response

        CartResponse response =
                new CartResponse();

        response.setId(cart.getId());

        response.setItems(items);

        response.setTotalItems(items.size());

        response.setTotalQuantity(totalQuantity);


        // Pricing information

        response.setOriginalTotalAmount(
                originalTotalAmount
        );

        response.setTotalProductSavings(
                totalProductSavings
        );

        response.setTotalAmount(totalAmount);

        response.setCurrency(
                settings.getCurrency()
        );


        // Checkout eligibility

        response.setCheckoutEligible(
                checkoutEligible
        );


        // Audit information

        response.setCreatedAt(
                cart.getCreatedAt()
        );

        response.setUpdatedAt(
                cart.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 17. CREATE EMPTY CART RESPONSE
    // ==========================================

    private CartResponse createEmptyCartResponse(
            ApplicationSettingSnapshot settings
    ) {

        CartResponse response =
                new CartResponse();

        response.setId(null);

        response.setItems(List.of());

        response.setTotalItems(0);

        response.setTotalQuantity(0L);

        response.setOriginalTotalAmount(ZERO);

        response.setTotalProductSavings(ZERO);

        response.setTotalAmount(ZERO);

        response.setCurrency(
                settings.getCurrency()
        );

        response.setCheckoutEligible(false);

        response.setCreatedAt(null);

        response.setUpdatedAt(null);

        return response;
    }


    // ==========================================
    // 18. GET CUSTOMER CART
    // ==========================================

    @Transactional(readOnly = true)
    public CartResponse getCart(
            String email
    ) {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return getCart(email, settings);
    }


    // ==========================================
    // 18.1 GET CUSTOMER CART WITH EXISTING SNAPSHOT
    // ==========================================

    @Transactional(readOnly = true)
    public CartResponse getCart(
            String email,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);


        // Retrieve authenticated customer

        Customer customer =
                getCustomerByEmail(email);


        // Retrieve cart or return empty response

        return cartRepository

                .findByCustomerId(
                        customer.getId()
                )

                .map(cart ->
                        mapToCartResponse(
                                cart,
                                settings
                        )
                )

                .orElseGet(() ->
                        createEmptyCartResponse(settings)
                );
    }


    // ==========================================
    // 19. UPDATE CART ITEM QUANTITY
    // ==========================================

    @Transactional
    public CartResponse updateCartItemQuantity(
            String email,
            Long itemId,
            UpdateCartItemRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Update cart item request is required"
            );
        }


        // Validate cart item ID

        if (itemId == null || itemId <= 0) {

            throw new IllegalArgumentException(
                    "Cart item ID must be positive"
            );
        }


        // Validate requested quantity

        Integer quantity =
                request.getQuantity();

        validateQuantity(quantity);


        // Retrieve and lock authenticated customer

        Customer customer =
                getCustomerForUpdate(email);


        // Retrieve configuration snapshot

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Retrieve customer's cart

        Cart cart =
                findCartOrThrow(
                        customer.getId()
                );


        // Retrieve cart item with ownership validation

        CartItem cartItem =
                findOwnedCartItem(
                        itemId,
                        cart.getId()
                );


        // Retrieve existing quantity

        int currentQuantity =
                cartItem.getQuantity();


        // Validate configured quantity limit.
        // Reductions remain possible when the administrator
        // lowers the maximum permitted quantity.

        cartConfigurationService.validateQuantityUpdate(
                currentQuantity,
                quantity,
                settings
        );


        // Only quantity increases require the product
        // to be available and have sufficient inventory.
        //
        // Customers may reduce an existing quantity
        // even when the product is unavailable.

        if (quantity > currentQuantity) {

            Product product =
                    findAvailableProduct(
                            cartItem.getProduct().getId()
                    );

            validateAvailableStock(
                    product.getId(),
                    quantity
            );
        }


        // Replace existing quantity

        cartItem.setQuantity(quantity);


        // Save updated cart item

        cartItemRepository.saveAndFlush(cartItem);


        // Update cart timestamp

        updateCartTimestamp(cart);


        // Return updated cart with current pricing

        return mapToCartResponse(
                cart,
                settings
        );
    }


    // ==========================================
    // 20. REMOVE CART ITEM
    // ==========================================

    @Transactional
    public CartResponse removeCartItem(
            String email,
            Long itemId
    ) {

        // Validate cart item ID

        if (itemId == null || itemId <= 0) {

            throw new IllegalArgumentException(
                    "Cart item ID must be positive"
            );
        }


        // Retrieve and lock authenticated customer

        Customer customer =
                getCustomerForUpdate(email);


        // Retrieve configuration snapshot

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Retrieve customer's cart

        Cart cart =
                findCartOrThrow(
                        customer.getId()
                );


        // Retrieve cart item with ownership validation

        CartItem cartItem =
                findOwnedCartItem(
                        itemId,
                        cart.getId()
                );


        // Delete cart item

        cartItemRepository.delete(cartItem);


        // Flush deletion to database

        cartItemRepository.flush();


        // Update cart timestamp

        updateCartTimestamp(cart);


        // Return updated shopping cart

        return mapToCartResponse(
                cart,
                settings
        );
    }


    // ==========================================
    // 21. CLEAR CUSTOMER CART
    // ==========================================

    @Transactional
    public CartResponse clearCart(
            String email
    ) {

        // Retrieve and lock authenticated customer

        Customer customer =
                getCustomerForUpdate(email);


        // Retrieve configuration snapshot

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Retrieve customer's shopping cart

        Optional<Cart> optionalCart =
                cartRepository.findByCustomerId(
                        customer.getId()
                );


        // Return empty response if cart does not exist

        if (optionalCart.isEmpty()) {

            return createEmptyCartResponse(settings);
        }

        Cart cart = optionalCart.get();


        // Check whether cart contains items

        if (cartItemRepository.countByCartId(
                cart.getId()
        ) == 0) {

            return mapToCartResponse(
                    cart,
                    settings
            );
        }


        // Delete all cart items

        cartItemRepository.deleteByCartId(
                cart.getId()
        );


        // Flush deletions to database

        cartItemRepository.flush();


        // Update cart timestamp

        updateCartTimestamp(cart);


        // Return empty shopping cart

        return mapToCartResponse(
                cart,
                settings
        );
    }


    // ==========================================
    // 22. DETERMINE CHECKOUT ELIGIBILITY
    // ==========================================

    private boolean determineCheckoutEligibility(
            List<CartItemResponse> items,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);


        // Cart must contain at least one item

        if (items == null || items.isEmpty()) {

            return false;
        }


        // Check maintenance mode and checkout configuration

        if (!cartConfigurationService
                .isCartCheckoutAvailable(settings)) {

            return false;
        }


        // Check payment gateway and payment method availability

        if (!paymentConfigurationService
                .isCheckoutAvailable(settings)) {

            return false;
        }


        // Check maximum number of distinct cart items

        if (!cartConfigurationService.isCartWithinItemLimit(
                items.size(),
                settings
        )) {

            return false;
        }


        // Validate each cart item

        return items.stream().allMatch(item ->

                item.isProductAvailable()

                        && item.isSufficientStock()

                        && item.getUnitPrice() != null

                        && item.getUnitPrice().signum() > 0

                        && cartConfigurationService
                                .isQuantityWithinLimit(
                                        item.getQuantity(),
                                        settings
                                )
        );
    }


    // ==========================================
    // 23. VALIDATE CONFIGURATION SNAPSHOT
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
    // 24. GET MAXIMUM CART ITEMS
    // ==========================================

    @Transactional(readOnly = true)
    public int getMaximumCartItems() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return cartConfigurationService
                .getMaximumCartItems(settings);
    }


    // ==========================================
    // 25. GET MAXIMUM QUANTITY PER ITEM
    // ==========================================

    @Transactional(readOnly = true)
    public int getMaximumQuantityPerItem() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return cartConfigurationService
                .getMaximumQuantityPerItem(settings);
    }


    // ==========================================
    // 26. GET REMAINING CART ITEM CAPACITY
    // ==========================================

    @Transactional(readOnly = true)
    public long getRemainingCartItemCapacity(
            String email
    ) {

        Customer customer =
                getCustomerByEmail(email);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        long currentItemCount =
                cartRepository

                        .findByCustomerId(customer.getId())

                        .map(cart ->
                                cartItemRepository.countByCartId(
                                        cart.getId()
                                )
                        )

                        .orElse(0L);

        return cartConfigurationService
                .getRemainingCartItemCapacity(
                        currentItemCount,
                        settings
                );
    }


    // ==========================================
    // 27. CHECK CART CHECKOUT AVAILABILITY
    // ==========================================

    @Transactional(readOnly = true)
    public boolean isCartCheckoutAvailable() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return cartConfigurationService
                        .isCartCheckoutAvailable(settings)

                && paymentConfigurationService
                        .isCheckoutAvailable(settings);
    }
}