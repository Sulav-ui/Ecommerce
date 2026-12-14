package com.ecommerce.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.WishlistRequest;
import com.ecommerce.dto.WishlistItemResponse;
import com.ecommerce.dto.WishlistResponse;

import com.ecommerce.service.WishlistService;

import jakarta.validation.Valid;

import com.ecommerce.dto.CartResponse;

@RestController
@RequestMapping("/api/wishlist")
@PreAuthorize("hasRole('CUSTOMER')")
public class WishlistController {

    private final WishlistService wishlistService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public WishlistController(
            WishlistService wishlistService) {

        this.wishlistService = wishlistService;
    }


    // ==========================================
    // 2. ADD PRODUCT TO WISHLIST
    // ==========================================

    @PostMapping
    public ResponseEntity<WishlistItemResponse> addToWishlist(

            Authentication authentication,

            @Valid @RequestBody WishlistRequest request) {

        WishlistItemResponse response =
                wishlistService.addToWishlist(
                        authentication.getName(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // ==========================================
    // 3. GET CUSTOMER WISHLIST
    // ==========================================

    @GetMapping
    public ResponseEntity<WishlistResponse> getWishlist(

            Authentication authentication) {

        WishlistResponse response =
                wishlistService.getWishlist(
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. REMOVE PRODUCT FROM WISHLIST
    // ==========================================

    @DeleteMapping("/{productId}")
    public ResponseEntity<Map<String, String>> removeFromWishlist(

            Authentication authentication,

            @PathVariable("productId") Long productId) {

        wishlistService.removeFromWishlist(
                authentication.getName(),
                productId
        );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Product removed from wishlist successfully"
                )
        );
    }


    // ==========================================
    // 5. CLEAR CUSTOMER WISHLIST
    // ==========================================

    @DeleteMapping
    public ResponseEntity<Map<String, String>> clearWishlist(

            Authentication authentication) {

        wishlistService.clearWishlist(
                authentication.getName()
        );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Wishlist cleared successfully"
                )
        );
    }


    // ==========================================
    // 6. GET WISHLIST COUNT
    // ==========================================

    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> getWishlistCount(

            Authentication authentication) {

        long count = wishlistService.getWishlistCount(
                authentication.getName()
        );

        return ResponseEntity.ok(
                Map.of("count", count)
        );
    }


    // ==========================================
    // 7. CHECK IF PRODUCT EXISTS IN WISHLIST
    // ==========================================

    @GetMapping("/check/{productId}")
    public ResponseEntity<Map<String, Object>> checkWishlistProduct(

            Authentication authentication,

            @PathVariable("productId") Long productId) {

        boolean exists =
                wishlistService.isProductInWishlist(
                        authentication.getName(),
                        productId
                );

        return ResponseEntity.ok(
                Map.of(
                        "productId", productId,
                        "inWishlist", exists
                )
        );
    }
    
 // ==========================================
 // 8. MOVE WISHLIST PRODUCT TO CART
 // ==========================================

	 @PostMapping("/{productId}/move-to-cart")
	 public ResponseEntity<CartResponse> moveToCart(
	
	         Authentication authentication,
	
	         @PathVariable("productId") Long productId) {
	
	     CartResponse response =
	             wishlistService.moveToCart(
	                     authentication.getName(),
	                     productId
	             );
	
	     return ResponseEntity.ok(response);
	 }

}