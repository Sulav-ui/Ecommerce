package com.ecommerce.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.WishlistRequest;
import com.ecommerce.dto.WishlistItemResponse;
import com.ecommerce.dto.WishlistResponse;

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
import com.ecommerce.dto.AddCartItemRequest;
import com.ecommerce.dto.CartResponse;

@Service
@PreAuthorize("hasRole('CUSTOMER')")
public class WishlistService {

    private final WishlistRepository wishlistRepository;

    private final CustomerRepository customerRepository;

    private final ProductRepository productRepository;

    private final InventoryRepository inventoryRepository;
    
    private final CartService cartService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public WishlistService(
            WishlistRepository wishlistRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,  CartService cartService) {

        this.wishlistRepository = wishlistRepository;

        this.customerRepository = customerRepository;

        this.productRepository = productRepository;

        this.inventoryRepository = inventoryRepository;
        
        this.cartService = cartService;
    }


    // ==========================================
    // 2. NORMALIZE CUSTOMER EMAIL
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
    // 3. VALIDATE CUSTOMER ACCOUNT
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
    // 4. FIND CUSTOMER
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
    // 5. FIND CUSTOMER WITH WRITE LOCK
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
    // 6. VALIDATE PRODUCT ID
    // ==========================================

    private void validateProductId(Long productId) {

        if (productId == null || productId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid product ID"
            );
        }
    }


    // ==========================================
    // 7. FIND PRODUCT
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
    // 8. CHECK PRODUCT AVAILABILITY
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
    // 9. MAP WISHLIST ITEM RESPONSE
    // ==========================================

    private WishlistItemResponse mapToItemResponse(
            Wishlist wishlist) {

        Product product = wishlist.getProduct();

        Category category = product.getCategory();

        boolean productAvailable =
                isProductAvailable(product);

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

        boolean canAddToCart =
                productAvailable && availableQuantity > 0;

        WishlistItemResponse response =
                new WishlistItemResponse();

        response.setId(wishlist.getId());

        response.setProductId(product.getId());

        response.setProductName(product.getName());

        response.setSku(product.getSku());

        response.setDescription(product.getDescription());

        response.setBrand(product.getBrand());

        response.setImageUrl(product.getImageUrl());

        response.setPrice(product.getPrice());

        if (category != null) {

            response.setCategoryId(category.getId());

            response.setCategoryName(category.getName());
        }

        response.setProductAvailable(productAvailable);

        response.setAvailableQuantity(availableQuantity);

        response.setStockStatus(stockStatus);

        response.setCanAddToCart(canAddToCart);

        response.setCreatedAt(wishlist.getCreatedAt());

        return response;
    }


    // ==========================================
    // 10. MAP COMPLETE WISHLIST RESPONSE
    // ==========================================

    private WishlistResponse mapToWishlistResponse(
            Customer customer,
            List<Wishlist> wishlistItems) {

        List<WishlistItemResponse> items =
                wishlistItems.stream()
                        .map(this::mapToItemResponse)
                        .toList();

        long totalItems = items.size();

        long availableItems = items.stream()
                .filter(WishlistItemResponse::isCanAddToCart)
                .count();

        long unavailableItems =
                totalItems - availableItems;

        WishlistResponse response =
                new WishlistResponse();

        response.setCustomerId(customer.getId());

        response.setItems(items);

        response.setTotalItems(totalItems);

        response.setAvailableItems(availableItems);

        response.setUnavailableItems(unavailableItems);

        response.setEmpty(items.isEmpty());

        return response;
    }


    // ==========================================
    // 11. ADD PRODUCT TO WISHLIST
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

        validateProductId(request.getProductId());

        Customer customer =
                findCustomerForUpdate(email);

        Product product =
                findProduct(request.getProductId());

        if (!isProductAvailable(product)) {

            throw new ProductUnavailableException(
                    "Product is currently unavailable"
            );
        }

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

        Wishlist wishlist = new Wishlist();

        wishlist.setCustomer(customer);

        wishlist.setProduct(product);

        Wishlist savedWishlist =
                wishlistRepository.save(wishlist);

        return mapToItemResponse(savedWishlist);
    }


    // ==========================================
    // 12. GET CUSTOMER WISHLIST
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
    // 13. REMOVE PRODUCT FROM WISHLIST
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
    // 14. CLEAR CUSTOMER WISHLIST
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
    // 15. COUNT WISHLIST PRODUCTS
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
    // 16. CHECK IF PRODUCT EXISTS IN WISHLIST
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
 // 17. MOVE WISHLIST PRODUCT TO CART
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


     // Add product to shopping cart

     CartResponse cartResponse =
             cartService.addItemToCart(
                     email,
                     cartRequest
             );


     // Remove product from wishlist

     wishlistRepository.delete(wishlist);


     // Return updated shopping cart

     return cartResponse;
 }

}