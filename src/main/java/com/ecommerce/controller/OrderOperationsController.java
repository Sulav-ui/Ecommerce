package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.UpdateOrderStatusRequest;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.service.OrderService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/operations/orders")
@PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
public class OrderOperationsController {

    private final OrderService orderService;

    public OrderOperationsController(
            OrderService orderService) {

        this.orderService = orderService;
    }

    // 1. Retrieve all orders

    @GetMapping
    public ResponseEntity<PageResponse<OrderResponse>>
            getAllOrders(

                    @RequestParam(required = false)
                    OrderStatus orderStatus,

                    @RequestParam(required = false)
                    PaymentStatus paymentStatus,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection) {

        PageResponse<OrderResponse> response =
                orderService.getAllOrders(
                        orderStatus,
                        paymentStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection);

        return ResponseEntity.ok(response);
    }

    // 2. Retrieve individual order

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long orderId) {

        OrderResponse response =
                orderService.getOrderById(orderId);

        return ResponseEntity.ok(response);
    }

    // 3. Update order fulfillment status

    @PatchMapping("/{orderId}/status")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateOrderStatusRequest request) {

        OrderResponse response =
                orderService.updateOrderStatus(
                        orderId,
                        request);

        return ResponseEntity.ok(response);
    }
}