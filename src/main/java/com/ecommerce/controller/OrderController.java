package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.CancelOrderRequest;
import com.ecommerce.dto.CheckoutRequest;
import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
@PreAuthorize("hasRole('CUSTOMER')")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {

        this.orderService = orderService;
    }

    // 1. Checkout

    @PostMapping("/checkout")
    public ResponseEntity<OrderResponse> checkout(
            Authentication authentication,
            @Valid @RequestBody CheckoutRequest request) {

        String email = authentication.getName();

        OrderResponse response =
                orderService.checkout(email, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. Retrieve customer order history

    @GetMapping
    public ResponseEntity<PageResponse<OrderResponse>>
            getCustomerOrders(
                    Authentication authentication,

                    @RequestParam(required = false)
                    OrderStatus orderStatus,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection) {

        String email = authentication.getName();

        PageResponse<OrderResponse> response =
                orderService.getCustomerOrders(
                        email,
                        orderStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection);

        return ResponseEntity.ok(response);
    }

    // 3. Retrieve individual customer order

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getCustomerOrderById(
            Authentication authentication,
            @PathVariable Long orderId) {

        String email = authentication.getName();

        OrderResponse response =
                orderService.getCustomerOrderById(
                        email,
                        orderId);

        return ResponseEntity.ok(response);
    }

    // 4. Cancel customer order

    @PatchMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelCustomerOrder(
            Authentication authentication,
            @PathVariable Long orderId,
            @Valid @RequestBody CancelOrderRequest request) {

        String email = authentication.getName();

        OrderResponse response =
                orderService.cancelCustomerOrder(
                        email,
                        orderId,
                        request);

        return ResponseEntity.ok(response);
    }
}