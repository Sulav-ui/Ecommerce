package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.service.OrderService;

@RestController
@RequestMapping("/api/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
public class OrderAdminController {

    private final OrderService orderService;

    public OrderAdminController(OrderService orderService) {

        this.orderService = orderService;
    }

    // 1. Retrieve all customer orders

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

    // 2. Retrieve individual order details

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrderById(
            @PathVariable Long orderId) {

        OrderResponse response =
                orderService.getOrderById(orderId);

        return ResponseEntity.ok(response);
    }
}