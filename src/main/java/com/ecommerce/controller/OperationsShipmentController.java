package com.ecommerce.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.CancelShipmentRequest;
import com.ecommerce.dto.CreateShipmentRequest;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ShipmentResponse;
import com.ecommerce.dto.ShipmentTrackingHistoryResponse;
import com.ecommerce.dto.UpdateShipmentRequest;
import com.ecommerce.dto.UpdateShipmentStatusRequest;

import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;

import com.ecommerce.service.ShipmentService;
import com.ecommerce.service.ShipmentTrackingService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/operations/shipments")
@PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
public class OperationsShipmentController {

    private final ShipmentService shipmentService;

    private final ShipmentTrackingService shipmentTrackingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public OperationsShipmentController(
            ShipmentService shipmentService,
            ShipmentTrackingService shipmentTrackingService) {

        this.shipmentService = shipmentService;

        this.shipmentTrackingService = shipmentTrackingService;
    }


    // ==========================================
    // 2. CREATE SHIPMENT
    // ==========================================

    @PostMapping
    public ResponseEntity<ShipmentResponse> createShipment(

            @Valid
            @RequestBody
            CreateShipmentRequest request,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.createShipment(
                        authentication.getName(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // ==========================================
    // 3. GET ALL SHIPMENTS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ShipmentResponse>>
            getAllShipments(

                    @RequestParam(required = false)
                    ShipmentStatus shipmentStatus,

                    @RequestParam(required = false)
                    ShippingCarrier shippingCarrier,

                    @RequestParam(required = false)
                    String keyword,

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
                shipmentService.getAllShipments(
                        authentication.getName(),
                        shipmentStatus,
                        shippingCarrier,
                        keyword,
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 4. GET SHIPMENT BY ID
    // ==========================================

    @GetMapping("/{shipmentId}")
    public ResponseEntity<ShipmentResponse> getShipmentById(

            @PathVariable
            Long shipmentId,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.getShipmentById(
                        authentication.getName(),
                        shipmentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 5. GET SHIPMENT BY ORDER ID
    // ==========================================

    @GetMapping("/order/{orderId}")
    public ResponseEntity<ShipmentResponse> getShipmentByOrderId(

            @PathVariable
            Long orderId,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.getShipmentByOrderId(
                        authentication.getName(),
                        orderId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 6. GET SHIPMENT BY SHIPMENT NUMBER
    // ==========================================

    @GetMapping("/number/{shipmentNumber}")
    public ResponseEntity<ShipmentResponse> getShipmentByNumber(

            @PathVariable
            String shipmentNumber,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.getShipmentByNumber(
                        authentication.getName(),
                        shipmentNumber
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 7. UPDATE SHIPMENT INFORMATION
    // ==========================================

    @PutMapping("/{shipmentId}")
    public ResponseEntity<ShipmentResponse> updateShipment(

            @PathVariable
            Long shipmentId,

            @Valid
            @RequestBody
            UpdateShipmentRequest request,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.updateShipment(
                        authentication.getName(),
                        shipmentId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 8. UPDATE SHIPMENT STATUS
    // ==========================================

    @PatchMapping("/{shipmentId}/status")
    public ResponseEntity<ShipmentResponse> updateShipmentStatus(

            @PathVariable
            Long shipmentId,

            @Valid
            @RequestBody
            UpdateShipmentStatusRequest request,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.updateShipmentStatus(
                        authentication.getName(),
                        shipmentId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 9. CANCEL SHIPMENT
    // ==========================================

    @PatchMapping("/{shipmentId}/cancel")
    public ResponseEntity<ShipmentResponse> cancelShipment(

            @PathVariable
            Long shipmentId,

            @Valid
            @RequestBody
            CancelShipmentRequest request,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.cancelShipment(
                        authentication.getName(),
                        shipmentId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 10. REACTIVATE SHIPMENT
    // ==========================================

    @PatchMapping("/{shipmentId}/reactivate")
    public ResponseEntity<ShipmentResponse> reactivateShipment(

            @PathVariable
            Long shipmentId,

            @RequestParam
            Long version,

            Authentication authentication) {

        ShipmentResponse response =
                shipmentService.reactivateShipment(
                        authentication.getName(),
                        shipmentId,
                        version
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 11. GET DELAYED SHIPMENTS
    // ==========================================

    @GetMapping("/delayed")
    public ResponseEntity<PageResponse<ShipmentResponse>>
            getDelayedShipments(

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    Authentication authentication) {

        PageResponse<ShipmentResponse> response =
                shipmentService.getDelayedShipments(
                        authentication.getName(),
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 12. GET SHIPMENTS READY FOR DISPATCH
    // ==========================================

    @GetMapping("/ready-for-dispatch")
    public ResponseEntity<PageResponse<ShipmentResponse>>
            getShipmentsReadyForDispatch(

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "10")
                    int size,

                    Authentication authentication) {

        PageResponse<ShipmentResponse> response =
                shipmentService.getShipmentsReadyForDispatch(
                        authentication.getName(),
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 13. GET SHIPMENT TRACKING HISTORY
    // ==========================================

    @GetMapping("/{shipmentId}/history")
    public ResponseEntity<
            PageResponse<ShipmentTrackingHistoryResponse>>
            getShipmentHistory(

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
                shipmentTrackingService.getShipmentHistory(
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
    // 14. GET LATEST TRACKING EVENT
    // ==========================================

    @GetMapping("/{shipmentId}/history/latest")
    public ResponseEntity<ShipmentTrackingHistoryResponse>
            getLatestTrackingEvent(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        ShipmentTrackingHistoryResponse response =
                shipmentTrackingService.getLatestTrackingEvent(
                        authentication.getName(),
                        shipmentId
                );

        if (response == null) {

            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 15. GET STATUS TRANSITION HISTORY
    // ==========================================

    @GetMapping("/{shipmentId}/history/transitions")
    public ResponseEntity<List<ShipmentTrackingHistoryResponse>>
            getStatusTransitionHistory(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        List<ShipmentTrackingHistoryResponse> response =
                shipmentTrackingService.getStatusTransitionHistory(
                        authentication.getName(),
                        shipmentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 16. GET DELIVERY FAILURE HISTORY
    // ==========================================

    @GetMapping("/{shipmentId}/history/failures")
    public ResponseEntity<List<ShipmentTrackingHistoryResponse>>
            getDeliveryFailureHistory(

                    @PathVariable
                    Long shipmentId,

                    Authentication authentication) {

        List<ShipmentTrackingHistoryResponse> response =
                shipmentTrackingService.getDeliveryFailureHistory(
                        authentication.getName(),
                        shipmentId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // 17. GET TRACKING HISTORY BY DATE RANGE
    // ==========================================

    @GetMapping("/{shipmentId}/history/date-range")
    public ResponseEntity<List<ShipmentTrackingHistoryResponse>>
            getHistoryByDateRange(

                    @PathVariable
                    Long shipmentId,

                    @RequestParam
                    @DateTimeFormat(
                            iso = DateTimeFormat.ISO.DATE_TIME
                    )
                    LocalDateTime startDate,

                    @RequestParam
                    @DateTimeFormat(
                            iso = DateTimeFormat.ISO.DATE_TIME
                    )
                    LocalDateTime endDate,

                    Authentication authentication) {

        List<ShipmentTrackingHistoryResponse> response =
                shipmentTrackingService.getHistoryByDateRange(
                        authentication.getName(),
                        shipmentId,
                        startDate,
                        endDate
                );

        return ResponseEntity.ok(response);
    }
}