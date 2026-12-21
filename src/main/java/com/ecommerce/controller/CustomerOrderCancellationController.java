package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.ecommerce.dto.CustomerOrderCancellationResponse;
import com.ecommerce.dto.OrderCancellationRequest;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.OrderCancellationStatus;

import com.ecommerce.service.OrderCancellationService;
import com.ecommerce.service.OrderCancellationQueryService;

import com.ecommerce.service.CancellationTransactionService
        .CancellationPreparation;

@RestController
@RequestMapping("/api/customer/order-cancellations")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerOrderCancellationController {

    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final OrderCancellationService
            orderCancellationService;

    private final OrderCancellationQueryService
            orderCancellationQueryService;


    // ==========================================
    // 2. CONSTRUCTOR
    // ==========================================

    public CustomerOrderCancellationController(
            OrderCancellationService orderCancellationService,
            OrderCancellationQueryService orderCancellationQueryService) {

        this.orderCancellationService =
                orderCancellationService;

        this.orderCancellationQueryService =
                orderCancellationQueryService;
    }


    // ==========================================
    // 3. REQUEST ORDER CANCELLATION
    // ==========================================

    @PostMapping
    public ResponseEntity<CustomerOrderCancellationResponse>
            requestCancellation(

                    Authentication authentication,

                    @Valid
                    @RequestBody
                    OrderCancellationRequest request) {

        String email =
                authentication.getName();

        // Process cancellation request.

        CancellationPreparation preparation =
                orderCancellationService
                        .requestCustomerCancellation(

                                email,

                                request
                        );

        // Retrieve customer-safe response.

        CustomerOrderCancellationResponse response =
                orderCancellationQueryService
                        .getCustomerCancellationById(

                                email,

                                preparation.cancellationId()
                        );

        return buildCancellationResponse(response);
    }


    // ==========================================
    // 4. GET CANCELLATION BY ID
    // ==========================================

    @GetMapping("/{cancellationId}")
    public ResponseEntity<CustomerOrderCancellationResponse>
            getCancellationById(

                    Authentication authentication,

                    @PathVariable
                    Long cancellationId) {

        String email =
                authentication.getName();

        CustomerOrderCancellationResponse response =
                orderCancellationQueryService
                        .getCustomerCancellationById(

                                email,

                                cancellationId
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET CANCELLATION BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<CustomerOrderCancellationResponse>
            getCancellationByOrderId(

                    Authentication authentication,

                    @PathVariable
                    Long orderId) {

        String email =
                authentication.getName();

        CustomerOrderCancellationResponse response =
                orderCancellationQueryService
                        .getCustomerCancellationByOrderId(

                                email,

                                orderId
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. GET CANCELLATION BY NUMBER
    // ==========================================

    @GetMapping("/number/{cancellationNumber}")
    public ResponseEntity<CustomerOrderCancellationResponse>
            getCancellationByNumber(

                    Authentication authentication,

                    @PathVariable
                    String cancellationNumber) {

        String email =
                authentication.getName();

        CustomerOrderCancellationResponse response =
                orderCancellationQueryService
                        .getCustomerCancellationByNumber(

                                email,

                                cancellationNumber
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 7. GET CUSTOMER CANCELLATION HISTORY
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<CustomerOrderCancellationResponse>>
            getCustomerCancellations(

                    Authentication authentication,

                    @RequestParam(required = false)
                    OrderCancellationStatus status,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "20")
                    int size,

                    @RequestParam(defaultValue = "requestedAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection) {

        String email =
                authentication.getName();

        PageResponse<CustomerOrderCancellationResponse> response =
                orderCancellationQueryService
                        .getCustomerCancellations(

                                email,

                                status,

                                page,

                                size,

                                sortBy,

                                sortDirection
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. BUILD CANCELLATION HTTP RESPONSE
    // ==========================================

    private ResponseEntity<CustomerOrderCancellationResponse>
            buildCancellationResponse(

                    CustomerOrderCancellationResponse response) {

        OrderCancellationStatus status =
                response.cancellationStatus();

        // Cancellation has been accepted, but processing
        // is not yet complete.

        if (status == OrderCancellationStatus.REQUESTED
                || status == OrderCancellationStatus.PROCESSING
                || status == OrderCancellationStatus.REFUND_PENDING) {

            return ResponseEntity
                    .status(HttpStatus.ACCEPTED)
                    .body(response);
        }

        // Return the current persisted cancellation result.

        return ResponseEntity.ok(response);
    }
}