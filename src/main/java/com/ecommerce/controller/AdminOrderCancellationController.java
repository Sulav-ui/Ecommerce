package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.ecommerce.dto.AdminCancellationRequest;
import com.ecommerce.dto.AdminOrderCancellationResponse;
import com.ecommerce.dto.CancellationRetryRequest;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;

import com.ecommerce.service.OrderCancellationService;
import com.ecommerce.service.OrderCancellationQueryService;

import com.ecommerce.service.CancellationTransactionService
        .CancellationPreparation;

@RestController
@RequestMapping("/api/admin/order-cancellations")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderCancellationController {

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

    public AdminOrderCancellationController(
            OrderCancellationService orderCancellationService,
            OrderCancellationQueryService orderCancellationQueryService) {

        this.orderCancellationService =
                orderCancellationService;

        this.orderCancellationQueryService =
                orderCancellationQueryService;
    }


    // ==========================================
    // 3. REQUEST ADMIN ORDER CANCELLATION
    // ==========================================

    @PostMapping
    public ResponseEntity<AdminOrderCancellationResponse>
            requestCancellation(

                    Authentication authentication,

                    @Valid
                    @RequestBody
                    AdminCancellationRequest request) {

        String email =
                authentication.getName();

        // Process administrator cancellation request.

        CancellationPreparation preparation =
                orderCancellationService
                        .requestAdminCancellation(

                                email,

                                request
                        );

        // Retrieve administrator-specific response.

        AdminOrderCancellationResponse response =
                orderCancellationQueryService
                        .getAdminCancellationById(

                                email,

                                preparation.cancellationId()
                        );

        return buildCancellationResponse(response);
    }


    // ==========================================
    // 4. GET CANCELLATION BY ID
    // ==========================================

    @GetMapping("/{cancellationId}")
    public ResponseEntity<AdminOrderCancellationResponse>
            getCancellationById(

                    Authentication authentication,

                    @PathVariable
                    Long cancellationId) {

        String email =
                authentication.getName();

        AdminOrderCancellationResponse response =
                orderCancellationQueryService
                        .getAdminCancellationById(

                                email,

                                cancellationId
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET CANCELLATION BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<AdminOrderCancellationResponse>
            getCancellationByOrderId(

                    Authentication authentication,

                    @PathVariable
                    Long orderId) {

        String email =
                authentication.getName();

        AdminOrderCancellationResponse response =
                orderCancellationQueryService
                        .getAdminCancellationByOrderId(

                                email,

                                orderId
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. GET CANCELLATION BY NUMBER
    // ==========================================

    @GetMapping("/number/{cancellationNumber}")
    public ResponseEntity<AdminOrderCancellationResponse>
            getCancellationByNumber(

                    Authentication authentication,

                    @PathVariable
                    String cancellationNumber) {

        String email =
                authentication.getName();

        AdminOrderCancellationResponse response =
                orderCancellationQueryService
                        .getAdminCancellationByNumber(

                                email,

                                cancellationNumber
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 7. SEARCH AND FILTER CANCELLATIONS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<AdminOrderCancellationResponse>>
            getCancellations(

                    Authentication authentication,

                    @RequestParam(required = false)
                    OrderCancellationStatus status,

                    @RequestParam(required = false)
                    CancellationRequestedBy requesterType,

                    @RequestParam(required = false)
                    CancellationReason reason,

                    @RequestParam(required = false)
                    String keyword,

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

        PageResponse<AdminOrderCancellationResponse> response =
                orderCancellationQueryService
                        .getAdminCancellations(

                                email,

                                status,

                                requesterType,

                                reason,

                                keyword,

                                page,

                                size,

                                sortBy,

                                sortDirection
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. GET MANUAL REVIEW CANCELLATIONS
    // ==========================================

    @GetMapping("/manual-review")
    public ResponseEntity<PageResponse<AdminOrderCancellationResponse>>
            getManualReviewCancellations(

                    Authentication authentication,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "20")
                    int size) {

        String email =
                authentication.getName();

        PageResponse<AdminOrderCancellationResponse> response =
                orderCancellationQueryService
                        .getManualReviewCancellations(

                                email,

                                page,

                                size
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 9. RETRY FAILED CANCELLATION
    // ==========================================

    @PostMapping("/{cancellationId}/retry")
    public ResponseEntity<AdminOrderCancellationResponse>
            retryCancellation(

                    Authentication authentication,

                    @PathVariable
                    Long cancellationId,

                    @Valid
                    @RequestBody
                    CancellationRetryRequest request) {

        String email =
                authentication.getName();

        // Execute controlled administrator retry.
        //
        // The service validates:
        // 1. Administrator access.
        // 2. Cancellation eligibility.
        // 3. Retry limit.
        // 4. Optimistic locking version.
        // 5. Manual review restrictions.
        // 6. Retry reason.

        CancellationPreparation preparation =
                orderCancellationService
                        .retryCancellation(

                                email,

                                cancellationId,

                                request
                        );

        AdminOrderCancellationResponse response =
                orderCancellationQueryService
                        .getAdminCancellationById(

                                email,

                                preparation.cancellationId()
                        );

        return buildCancellationResponse(response);
    }


    // ==========================================
    // 10. BUILD CANCELLATION HTTP RESPONSE
    // ==========================================

    private ResponseEntity<AdminOrderCancellationResponse>
            buildCancellationResponse(

                    AdminOrderCancellationResponse response) {

        OrderCancellationStatus status =
                response.cancellationStatus();

        // Processing remains incomplete.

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