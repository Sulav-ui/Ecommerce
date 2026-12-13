package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.AddCartItemRequest;
import com.ecommerce.dto.UpdateCartItemRequest;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.service.CartService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    // Constructor injection
    public CartController(CartService cartService) {

        this.cartService = cartService;
    }

    // 1. Retrieve shopping cart
    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            Authentication authentication) {

        String email = authentication.getName();

        CartResponse response =
                cartService.getCart(email);

        return ResponseEntity.ok(response);
    }

    // 2. Add product to shopping cart
    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItemToCart(
            Authentication authentication,
            @Valid @RequestBody AddCartItemRequest request) {

        String email = authentication.getName();

        CartResponse response =
                cartService.addItemToCart(email, request);

        return ResponseEntity.ok(response);
    }

    // 3. Update cart item quantity
    @PutMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> updateCartItemQuantity(
            Authentication authentication,
            @PathVariable("itemId") Long itemId,
            @Valid @RequestBody UpdateCartItemRequest request) {

        String email = authentication.getName();

        CartResponse response =
                cartService.updateCartItemQuantity(
                        email, itemId, request);

        return ResponseEntity.ok(response);
    }

    // 4. Remove individual cart item
    @DeleteMapping("/items/{itemId}")
    public ResponseEntity<CartResponse> removeCartItem(
            Authentication authentication,
            @PathVariable("itemId") Long itemId) {

        String email = authentication.getName();

        CartResponse response =
                cartService.removeCartItem(email, itemId);

        return ResponseEntity.ok(response);
    }

    // 5. Clear entire shopping cart
    @DeleteMapping
    public ResponseEntity<CartResponse> clearCart(
            Authentication authentication) {

        String email = authentication.getName();

        CartResponse response =
                cartService.clearCart(email);

        return ResponseEntity.ok(response);
    }
}