package com.ecommerce.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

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
import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.AddCartItemRequest;

import java.math.BigDecimal;
import java.util.List;

import com.ecommerce.dto.CartItemResponse;
import com.ecommerce.dto.CartResponse;

import com.ecommerce.dto.UpdateCartItemRequest;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    // Constructor injection
    public CartService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository) {

        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    // 1. Retrieve authenticated customer
    private Customer getCustomerByEmail(String email) {

        return customerRepository.findByEmail(email)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"));
    }

    // 2. Retrieve and lock customer
    private Customer getCustomerForUpdate(String email) {

        return customerRepository.findByEmailForUpdate(email)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"));
    }

    // 3. Retrieve existing cart
    private Cart findCartOrThrow(Long customerId) {

        return cartRepository.findByCustomerId(customerId)
                .orElseThrow(() ->
                        new CartNotFoundException(
                                "Shopping cart not found"));
    }

    // 4. Retrieve or create cart
    private Cart getOrCreateCart(Customer customer) {

        return cartRepository.findByCustomerId(customer.getId())
                .orElseGet(() -> {

                    Cart cart = new Cart();

                    cart.setCustomer(customer);

                    return cartRepository.saveAndFlush(cart);
                });
    }

    // 5. Retrieve cart item with ownership validation
    private CartItem findOwnedCartItem(
            Long itemId, Long cartId) {

        return cartItemRepository
                .findByIdAndCartId(itemId, cartId)
                .orElseThrow(() ->
                        new CartItemNotFoundException(
                                "Cart item not found"));
    }

    // 6. Retrieve available product
    private Product findAvailableProduct(Long productId) {

        Product product = productRepository
                .findByIdAndDeletedFalse(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"));

        if (!isProductAvailable(product)) {

            throw new ProductUnavailableException(
                    "Product is not available for purchase");
        }

        return product;
    }

    // 7. Check product and category availability
    private boolean isProductAvailable(Product product) {

        return product.isActive()
                && !product.isDeleted()
                && product.getCategory().isActive()
                && !product.getCategory().isDeleted();
    }

    // 8. Validate requested quantity
    private void validateQuantity(Integer quantity) {

        if (quantity == null || quantity <= 0) {

            throw new IllegalArgumentException(
                    "Quantity must be greater than zero");
        }
    }

    // 9. Validate available inventory
    private void validateAvailableStock(
            Long productId, int quantity) {

        Inventory inventory = inventoryRepository
                .findByProductId(productId)
                .orElseThrow(() ->
                        new InventoryNotFoundException(
                                "Inventory not found for this product"));

        if (quantity > inventory.getAvailableQuantity()) {

            throw new InsufficientStockException(
                    "Insufficient available stock");
        }
    }

    // 10. Update cart timestamp
    private void updateCartTimestamp(Cart cart) {

        cart.setUpdatedAt(LocalDateTime.now());

        cartRepository.saveAndFlush(cart);
    }
    
    @Transactional
    public CartResponse addItemToCart(
            String email, AddCartItemRequest request) {

        Long productId = request.getProductId();
        Integer quantity = request.getQuantity();

        // 1. Validate product ID
        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Product ID must be positive");
        }

        // 2. Validate requested quantity
        validateQuantity(quantity);

        // 3. Retrieve and lock authenticated customer
        Customer customer = getCustomerForUpdate(email);

        // 4. Verify product availability
        Product product = findAvailableProduct(productId);

        // 5. Retrieve or create shopping cart
        Cart cart = getOrCreateCart(customer);

        // 6. Check whether product already exists in cart
        Optional<CartItem> existingItem =
                cartItemRepository.findByCartIdAndProductId(
                        cart.getId(), productId);

        if (existingItem.isPresent()) {

            CartItem cartItem = existingItem.get();

            // Prevent integer overflow
            if (quantity > Integer.MAX_VALUE
                    - cartItem.getQuantity()) {

                throw new IllegalArgumentException(
                        "Cart quantity exceeds the maximum allowed limit");
            }

            // Calculate combined quantity
            int newQuantity =
                    cartItem.getQuantity() + quantity;

            // Validate combined quantity against stock
            validateAvailableStock(productId, newQuantity);

            // Update existing cart item
            cartItem.setQuantity(newQuantity);

            cartItemRepository.saveAndFlush(cartItem);

        } else {

            // Validate available stock
            validateAvailableStock(productId, quantity);

            // Create new cart item
            CartItem cartItem = new CartItem();

            cartItem.setCart(cart);
            cartItem.setProduct(product);
            cartItem.setQuantity(quantity);

            cartItemRepository.saveAndFlush(cartItem);
        }

        // 7. Update cart modification timestamp
        updateCartTimestamp(cart);

        return mapToCartResponse(cart);
    }
    
    private CartItemResponse mapToCartItemResponse(
            CartItem cartItem) {

        Product product = cartItem.getProduct();

        // Retrieve available inventory
        int availableQuantity = inventoryRepository
                .findByProductId(product.getId())
                .map(Inventory::getAvailableQuantity)
                .orElse(0);

        // Calculate item subtotal
        BigDecimal subtotal = product.getPrice()
                .multiply(BigDecimal.valueOf(
                        cartItem.getQuantity()));

        // Check product availability
        boolean productAvailable =
                isProductAvailable(product);

        // Check sufficient stock
        boolean sufficientStock =
                availableQuantity >= cartItem.getQuantity();

        // Map entity to response DTO
        CartItemResponse response = new CartItemResponse();

        response.setId(cartItem.getId());
        response.setProductId(product.getId());
        response.setProductName(product.getName());
        response.setSku(product.getSku());
        response.setImageUrl(product.getImageUrl());

        response.setUnitPrice(product.getPrice());
        response.setQuantity(cartItem.getQuantity());
        response.setSubtotal(subtotal);

        response.setAvailableQuantity(availableQuantity);
        response.setProductAvailable(productAvailable);
        response.setSufficientStock(sufficientStock);

        response.setCreatedAt(cartItem.getCreatedAt());
        response.setUpdatedAt(cartItem.getUpdatedAt());

        return response;
    }
    
    private CartResponse mapToCartResponse(Cart cart) {

        // Retrieve all cart items
        List<CartItemResponse> items = cartItemRepository
                .findByCartIdOrderByIdAsc(cart.getId())
                .stream()
                .map(this::mapToCartItemResponse)
                .toList();

        // Calculate total quantity
        long totalQuantity = items.stream()
                .mapToLong(CartItemResponse::getQuantity)
                .sum();

        // Calculate total cart amount
        BigDecimal totalAmount = items.stream()
                .map(CartItemResponse::getSubtotal)
                .reduce(
                        BigDecimal.ZERO.setScale(2),
                        BigDecimal::add
                );

        // Determine checkout eligibility
        boolean checkoutEligible = !items.isEmpty()
                && items.stream().allMatch(item ->
                        item.isProductAvailable()
                        && item.isSufficientStock());

        // Build cart response
        CartResponse response = new CartResponse();

        response.setId(cart.getId());
        response.setItems(items);
        response.setTotalItems(items.size());
        response.setTotalQuantity(totalQuantity);
        response.setTotalAmount(totalAmount);
        response.setCheckoutEligible(checkoutEligible);

        response.setCreatedAt(cart.getCreatedAt());
        response.setUpdatedAt(cart.getUpdatedAt());

        return response;
    }
    
    private CartResponse createEmptyCartResponse() {

        CartResponse response = new CartResponse();

        response.setId(null);
        response.setItems(List.of());
        response.setTotalItems(0);
        response.setTotalQuantity(0L);
        response.setTotalAmount(
                BigDecimal.ZERO.setScale(2));

        response.setCheckoutEligible(false);
        response.setCreatedAt(null);
        response.setUpdatedAt(null);

        return response;
    }
    
    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {

        // Retrieve authenticated customer
        Customer customer = getCustomerByEmail(email);

        // Retrieve cart or return empty response
        return cartRepository
                .findByCustomerId(customer.getId())
                .map(this::mapToCartResponse)
                .orElseGet(this::createEmptyCartResponse);
    }
    
    @Transactional
    public CartResponse updateCartItemQuantity(
            String email,
            Long itemId,
            UpdateCartItemRequest request) {

        // 1. Validate cart item ID
        if (itemId == null || itemId <= 0) {

            throw new IllegalArgumentException(
                    "Cart item ID must be positive");
        }

        // 2. Validate requested quantity
        Integer quantity = request.getQuantity();

        validateQuantity(quantity);

        // 3. Retrieve and lock authenticated customer
        Customer customer = getCustomerForUpdate(email);

        // 4. Retrieve customer's cart
        Cart cart = findCartOrThrow(customer.getId());

        // 5. Retrieve cart item with ownership validation
        CartItem cartItem = findOwnedCartItem(
                itemId, cart.getId());

        // 6. Verify product availability
        Product product = findAvailableProduct(
                cartItem.getProduct().getId());

        // 7. Validate requested quantity against inventory
        validateAvailableStock(product.getId(), quantity);

        // 8. Replace existing quantity
        cartItem.setQuantity(quantity);

        // 9. Save updated cart item
        cartItemRepository.saveAndFlush(cartItem);

        // 10. Update cart timestamp
        updateCartTimestamp(cart);

        // 11. Return updated shopping cart
        return mapToCartResponse(cart);
    }
    
    @Transactional
    public CartResponse removeCartItem(
            String email, Long itemId) {

        // 1. Validate cart item ID
        if (itemId == null || itemId <= 0) {

            throw new IllegalArgumentException(
                    "Cart item ID must be positive");
        }

        // 2. Retrieve and lock authenticated customer
        Customer customer = getCustomerForUpdate(email);

        // 3. Retrieve customer's cart
        Cart cart = findCartOrThrow(customer.getId());

        // 4. Retrieve cart item with ownership validation
        CartItem cartItem = findOwnedCartItem(
                itemId, cart.getId());

        // 5. Delete cart item
        cartItemRepository.delete(cartItem);

        // 6. Flush deletion to database
        cartItemRepository.flush();

        // 7. Update cart timestamp
        updateCartTimestamp(cart);

        // 8. Return updated shopping cart
        return mapToCartResponse(cart);
    }
    
    @Transactional
    public CartResponse clearCart(String email) {

        // 1. Retrieve and lock authenticated customer
        Customer customer = getCustomerForUpdate(email);

        // 2. Retrieve customer's shopping cart
        Optional<Cart> optionalCart =
                cartRepository.findByCustomerId(
                        customer.getId());

        // 3. Return empty response if cart does not exist
        if (optionalCart.isEmpty()) {

            return createEmptyCartResponse();
        }

        Cart cart = optionalCart.get();

        // 4. Check whether cart contains items
        if (cartItemRepository.countByCartId(
                cart.getId()) == 0) {

            return mapToCartResponse(cart);
        }

        // 5. Delete all cart items
        cartItemRepository.deleteByCartId(cart.getId());

        // 6. Flush deletions to database
        cartItemRepository.flush();

        // 7. Update cart timestamp
        updateCartTimestamp(cart);

        // 8. Return empty shopping cart
        return mapToCartResponse(cart);
    }
    
}