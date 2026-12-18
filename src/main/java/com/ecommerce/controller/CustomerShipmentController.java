package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ShipmentResponse;
import com.ecommerce.dto.ShipmentTrackingHistoryResponse;
import com.ecommerce.dto.ShipmentTrackingResponse;

import com.ecommerce.enums.ShipmentStatus;

import com.ecommerce.service.ShipmentService;
import com.ecommerce.service.ShipmentTrackingService;

@RestController
@RequestMapping("/api/customers/shipments")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerShipmentController {

    private final ShipmentService shipmentService;

    private final ShipmentTrackingService shipmentTrackingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CustomerShipmentController(
            ShipmentService shipmentService,
            ShipmentTrackingService shipmentTrackingService) {

        this.shipmentService = shipmentService;

        this.shipmentTrackingService =
                shipmentTrackingService;
    }


    // ==========================================
    // 2. GET CUSTOMER SHIPMENTS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ShipmentResponse>>
            getCustomerShipments(

                    @RequestParam(required = false)
                    ShipmentStatus shipmentStatus,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection,

                    Authentication authentication) {

        PageResponse<ShipmentResponse> response =
                shipmentService.getCustomerShipments(
                        authentication.getName(),
                        shipmentStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 3. GET CUSTOMER SHIPMENT BY ID
    // ==========================================

    @GetMapping("/{shipmentId}")
    public ResponseEntity<ShipmentResponse>
            getCustomerShipmentById(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        ShipmentResponse response =
                shipmentService.getCustomerShipmentById(
                        authentication.getName(),
                        shipmentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET CUSTOMER SHIPMENT BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ShipmentResponse>
            getCustomerShipmentByOrderId(

                    @PathVariable
                    Long orderId,

                    Authentication authentication) {

        ShipmentResponse response =
                shipmentService.getCustomerShipmentByOrderId(
                        authentication.getName(),
                        orderId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. TRACK SHIPMENT BY SHIPMENT ID
    // ==========================================

    @GetMapping("/{shipmentId}/tracking")
    public ResponseEntity<ShipmentTrackingResponse>
            trackShipment(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        ShipmentTrackingResponse response =
                shipmentTrackingService.trackShipment(
                        authentication.getName(),
                        shipmentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. TRACK SHIPMENT BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}/tracking")
    public ResponseEntity<ShipmentTrackingResponse>
            trackShipmentByOrderId(

                    @PathVariable
                    Long orderId,

                    Authentication authentication) {

        ShipmentTrackingResponse response =
                shipmentTrackingService.trackShipmentByOrderId(
                        authentication.getName(),
                        orderId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 7. TRACK SHIPMENT BY SHIPMENT NUMBER
    // ==========================================

    @GetMapping("/number/{shipmentNumber}/tracking")
    public ResponseEntity<ShipmentTrackingResponse>
            trackShipmentByNumber(

                    @PathVariable
                    String shipmentNumber,

                    Authentication authentication) {

        ShipmentTrackingResponse response =
                shipmentTrackingService.trackShipmentByNumber(
                        authentication.getName(),
                        shipmentNumber
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. GET CUSTOMER SHIPMENT TRACKING HISTORY
    // ==========================================

    @GetMapping("/{shipmentId}/history")
    public ResponseEntity<
            PageResponse<ShipmentTrackingHistoryResponse>>
            getCustomerShipmentHistory(

                    @PathVariable
                    Long shipmentId,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    @RequestParam(defaultValue = "eventTime")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection,

                    Authentication authentication) {

        PageResponse<ShipmentTrackingHistoryResponse> response =
                shipmentTrackingService
                        .getCustomerShipmentHistory(
                                authentication.getName(),
                                shipmentId,
                                page,
                                size,
                                sortBy,
                                sortDirection
                        );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 9. GET LATEST CUSTOMER TRACKING EVENT
    // ==========================================

    @GetMapping("/{shipmentId}/history/latest")
    public ResponseEntity<ShipmentTrackingHistoryResponse>
            getLatestCustomerTrackingEvent(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        ShipmentTrackingHistoryResponse response =
                shipmentTrackingService
                        .getLatestCustomerTrackingEvent(
                                authentication.getName(),
                                shipmentId
                        );

        if (response == null) {

            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(response);
    }
}