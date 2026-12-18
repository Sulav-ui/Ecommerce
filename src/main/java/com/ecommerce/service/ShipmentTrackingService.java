package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ShipmentResponse;
import com.ecommerce.dto.ShipmentTrackingHistoryResponse;
import com.ecommerce.dto.ShipmentTrackingResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Shipment;
import com.ecommerce.entity.ShipmentTrackingHistory;

import com.ecommerce.enums.Role;
import com.ecommerce.enums.ShipmentStatus;

import com.ecommerce.exception.ShipmentNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.ShipmentRepository;
import com.ecommerce.repository.ShipmentTrackingHistoryRepository;

import com.ecommerce.util.PaginationUtil;

@Service
@Transactional(readOnly = true)
public class ShipmentTrackingService {

    private static final int TOTAL_STAGES = 6;

    private static final int TRACKING_HISTORY_LIMIT = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "eventTime",
                    "createdAt",
                    "shipmentStatus",
                    "deliveryAttempt"
            );

    private final ShipmentRepository shipmentRepository;

    private final ShipmentTrackingHistoryRepository
            shipmentTrackingHistoryRepository;

    private final CustomerRepository customerRepository;

    private final ShipmentService shipmentService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public ShipmentTrackingService(
            ShipmentRepository shipmentRepository,
            ShipmentTrackingHistoryRepository
                    shipmentTrackingHistoryRepository,
            CustomerRepository customerRepository,
            ShipmentService shipmentService) {

        this.shipmentRepository = shipmentRepository;

        this.shipmentTrackingHistoryRepository =
                shipmentTrackingHistoryRepository;

        this.customerRepository = customerRepository;

        this.shipmentService = shipmentService;
    }


    // ==========================================
    // 2. GET OPERATIONS SHIPMENT HISTORY
    // ==========================================

    public PageResponse<ShipmentTrackingHistoryResponse>
            getShipmentHistory(
                    String email,
                    Long shipmentId,
                    int page,
                    int size,
                    String sortBy,
                    String sortDirection) {

        getOperationsUser(email);

        getShipment(shipmentId);

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                sortBy,
                sortDirection,
                ALLOWED_SORT_FIELDS
        );

        Page<ShipmentTrackingHistory> history =
                shipmentTrackingHistoryRepository
                        .findByShipmentId(
                                shipmentId,
                                pageable
                        );

        return new PageResponse<>(
                history.map(event ->
                        mapToHistoryResponse(event, false)
                )
        );
    }


    // ==========================================
    // 3. GET COMPLETE STATUS TRANSITION HISTORY
    // ==========================================

    public List<ShipmentTrackingHistoryResponse>
            getStatusTransitionHistory(
                    String email,
                    Long shipmentId) {

        getOperationsUser(email);

        getShipment(shipmentId);

        return shipmentTrackingHistoryRepository
                .findStatusTransitionHistory(shipmentId)
                .stream()
                .map(event ->
                        mapToHistoryResponse(event, false)
                )
                .toList();
    }


    // ==========================================
    // 4. GET DELIVERY FAILURE HISTORY
    // ==========================================

    public List<ShipmentTrackingHistoryResponse>
            getDeliveryFailureHistory(
                    String email,
                    Long shipmentId) {

        getOperationsUser(email);

        getShipment(shipmentId);

        return shipmentTrackingHistoryRepository
                .findDeliveryFailureHistory(
                        shipmentId,
                        ShipmentStatus.DELIVERY_FAILED
                )
                .stream()
                .map(event ->
                        mapToHistoryResponse(event, false)
                )
                .toList();
    }


    // ==========================================
    // 5. GET TRACKING HISTORY BY DATE RANGE
    // ==========================================

    public List<ShipmentTrackingHistoryResponse>
            getHistoryByDateRange(
                    String email,
                    Long shipmentId,
                    LocalDateTime startDate,
                    LocalDateTime endDate) {

        getOperationsUser(email);

        getShipment(shipmentId);

        validateDateRange(startDate, endDate);

        return shipmentTrackingHistoryRepository
                .findHistoryByDateRange(
                        shipmentId,
                        startDate,
                        endDate
                )
                .stream()
                .map(event ->
                        mapToHistoryResponse(event, false)
                )
                .toList();
    }


    // ==========================================
    // 6. GET LATEST OPERATIONS TRACKING EVENT
    // ==========================================

    public ShipmentTrackingHistoryResponse
            getLatestTrackingEvent(
                    String email,
                    Long shipmentId) {

        getOperationsUser(email);

        getShipment(shipmentId);

        return shipmentTrackingHistoryRepository
                .findFirstByShipmentIdOrderByEventTimeDescIdDesc(
                        shipmentId
                )
                .map(event ->
                        mapToHistoryResponse(event, false)
                )
                .orElse(null);
    }


    // ==========================================
    // 7. GET CUSTOMER SHIPMENT HISTORY
    // ==========================================

    public PageResponse<ShipmentTrackingHistoryResponse>
            getCustomerShipmentHistory(
                    String email,
                    Long shipmentId,
                    int page,
                    int size,
                    String sortBy,
                    String sortDirection) {

        Customer customer = getActiveCustomer(email);

        getCustomerOwnedShipment(
                shipmentId,
                customer.getId()
        );

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                sortBy,
                sortDirection,
                ALLOWED_SORT_FIELDS
        );

        Page<ShipmentTrackingHistory> history =
                shipmentTrackingHistoryRepository
                        .findByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrue(
                                shipmentId,
                                customer.getId(),
                                pageable
                        );

        return new PageResponse<>(
                history.map(event ->
                        mapToHistoryResponse(event, true)
                )
        );
    }


    // ==========================================
    // 8. GET LATEST CUSTOMER TRACKING EVENT
    // ==========================================

    public ShipmentTrackingHistoryResponse
            getLatestCustomerTrackingEvent(
                    String email,
                    Long shipmentId) {

        Customer customer = getActiveCustomer(email);

        getCustomerOwnedShipment(
                shipmentId,
                customer.getId()
        );

        return shipmentTrackingHistoryRepository
                .findFirstByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(
                        shipmentId,
                        customer.getId()
                )
                .map(event ->
                        mapToHistoryResponse(event, true)
                )
                .orElse(null);
    }


    // ==========================================
    // 9. TRACK CUSTOMER SHIPMENT BY ID
    // ==========================================

    public ShipmentTrackingResponse trackShipment(
            String email,
            Long shipmentId) {

        Customer customer = getActiveCustomer(email);

        Shipment shipment = getCustomerOwnedShipment(
                shipmentId,
                customer.getId()
        );

        ShipmentResponse shipmentResponse =
                shipmentService.getCustomerShipmentById(
                        email,
                        shipmentId
                );

        return buildTrackingResponse(
                shipment,
                shipmentResponse,
                customer.getId()
        );
    }


    // ==========================================
    // 10. TRACK CUSTOMER SHIPMENT BY ORDER ID
    // ==========================================

    public ShipmentTrackingResponse trackShipmentByOrderId(
            String email,
            Long orderId) {

        Customer customer = getActiveCustomer(email);

        validatePositiveId(orderId, "Order ID");

        Shipment shipment = shipmentRepository
                .findByOrderIdAndOrderCustomerId(
                        orderId,
                        customer.getId()
                )
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                "Shipment not found for order ID: "
                                + orderId
                        )
                );

        ShipmentResponse shipmentResponse =
                shipmentService.getCustomerShipmentById(
                        email,
                        shipment.getId()
                );

        return buildTrackingResponse(
                shipment,
                shipmentResponse,
                customer.getId()
        );
    }


    // ==========================================
    // 11. TRACK CUSTOMER SHIPMENT BY NUMBER
    // ==========================================

    public ShipmentTrackingResponse trackShipmentByNumber(
            String email,
            String shipmentNumber) {

        Customer customer = getActiveCustomer(email);

        if (shipmentNumber == null
                || shipmentNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Shipment number is required"
            );
        }

        String normalizedShipmentNumber =
                shipmentNumber.trim()
                        .toUpperCase(Locale.ROOT);

        Shipment shipment = shipmentRepository
                .findByShipmentNumberAndOrderCustomerId(
                        normalizedShipmentNumber,
                        customer.getId()
                )
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                "Shipment not found"
                        )
                );

        ShipmentResponse shipmentResponse =
                shipmentService.getCustomerShipmentById(
                        email,
                        shipment.getId()
                );

        return buildTrackingResponse(
                shipment,
                shipmentResponse,
                customer.getId()
        );
    }


    // ==========================================
    // 12. BUILD CONSOLIDATED TRACKING RESPONSE
    // ==========================================

    private ShipmentTrackingResponse buildTrackingResponse(
            Shipment shipment,
            ShipmentResponse shipmentResponse,
            Long customerId) {

        Pageable pageable = PaginationUtil.createPageable(
                0,
                TRACKING_HISTORY_LIMIT,
                "eventTime",
                "desc",
                ALLOWED_SORT_FIELDS
        );

        Page<ShipmentTrackingHistory> historyPage =
                shipmentTrackingHistoryRepository
                        .findByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrue(
                                shipment.getId(),
                                customerId,
                                pageable
                        );

        List<ShipmentTrackingHistoryResponse> history =
                historyPage.getContent()
                        .stream()
                        .map(event ->
                                mapToHistoryResponse(event, true)
                        )
                        .toList();

        ShipmentTrackingResponse response =
                new ShipmentTrackingResponse();


        // ------------------------------------------
        // SHIPMENT IDENTIFICATION
        // ------------------------------------------

        response.setShipmentId(
                shipmentResponse.getId()
        );

        response.setShipmentNumber(
                shipmentResponse.getShipmentNumber()
        );


        // ------------------------------------------
        // ORDER INFORMATION
        // ------------------------------------------

        response.setOrderId(
                shipmentResponse.getOrderId()
        );

        response.setOrderNumber(
                shipmentResponse.getOrderNumber()
        );

        response.setOrderStatus(
                shipmentResponse.getOrderStatus()
        );


        // ------------------------------------------
        // SHIPPING CARRIER
        // ------------------------------------------

        response.setShippingCarrier(
                shipmentResponse.getShippingCarrier()
        );

        response.setCarrierDisplayName(
                shipmentResponse.getCarrierDisplayName()
        );


        // ------------------------------------------
        // TRACKING INFORMATION
        // ------------------------------------------

        response.setTrackingNumber(
                shipmentResponse.getTrackingNumber()
        );

        response.setTrackingUrl(
                shipmentResponse.getTrackingUrl()
        );

        response.setCurrentLocation(
                shipmentResponse.getCurrentLocation()
        );


        // ------------------------------------------
        // SHIPMENT STATUS
        // ------------------------------------------

        response.setShipmentStatus(
                shipmentResponse.getShipmentStatus()
        );

        response.setStatusMessage(
                getStatusMessage(
                        shipment.getShipmentStatus()
                )
        );


        // ------------------------------------------
        // SHIPPING ADDRESS
        // ------------------------------------------

        response.setShippingAddress(
                shipmentResponse.getShippingAddress()
        );


        // ------------------------------------------
        // DELIVERY INFORMATION
        // ------------------------------------------

        response.setEstimatedDeliveryDate(
                shipmentResponse.getEstimatedDeliveryDate()
        );

        response.setDeliveryAttempts(
                shipmentResponse.getDeliveryAttempts()
        );

        response.setDeliveryFailureReason(
                shipmentResponse.getDeliveryFailureReason()
        );

        response.setReceivedBy(
                shipmentResponse.getReceivedBy()
        );


        // ------------------------------------------
        // SHIPMENT TIMESTAMPS
        // ------------------------------------------

        response.setPackedAt(
                shipmentResponse.getPackedAt()
        );

        response.setShippedAt(
                shipmentResponse.getShippedAt()
        );

        response.setInTransitAt(
                shipmentResponse.getInTransitAt()
        );

        response.setOutForDeliveryAt(
                shipmentResponse.getOutForDeliveryAt()
        );

        response.setDeliveredAt(
                shipmentResponse.getDeliveredAt()
        );

        response.setDeliveryFailedAt(
                shipmentResponse.getDeliveryFailedAt()
        );

        response.setCancelledAt(
                shipmentResponse.getCancelledAt()
        );

        response.setLastTrackingUpdateAt(
                shipmentResponse.getLastTrackingUpdateAt()
        );


        // ------------------------------------------
        // DELIVERY PROGRESS
        // ------------------------------------------

        response.setCurrentStage(
                calculateCurrentStage(
                        shipment.getShipmentStatus()
                )
        );

        response.setTotalStages(TOTAL_STAGES);

        response.setProgressPercentage(
                calculateProgressPercentage(
                        shipment.getShipmentStatus()
                )
        );


        // ------------------------------------------
        // TRACKING HISTORY
        // ------------------------------------------

        response.setTrackingHistory(history);

        response.setTotalTrackingEvents(
                historyPage.getTotalElements()
        );

        response.setLatestEvent(
                history.isEmpty()
                        ? null
                        : history.get(0)
        );


        // ------------------------------------------
        // SHIPMENT FLAGS
        // ------------------------------------------

        response.setTrackingInformationAvailable(
                shipmentResponse.isTrackingInformationAvailable()
        );

        response.setDispatched(
                shipment.isDispatched()
        );

        response.setDelivered(
                shipment.isDelivered()
        );

        response.setDeliveryDelayed(
                shipmentResponse.isDeliveryDelayed()
        );

        response.setDeliveryFailed(
                shipment.isDeliveryFailed()
        );

        response.setCancelled(
                shipment.isCancelled()
        );

        response.setTerminal(
                shipment.isTerminal()
        );


        // ------------------------------------------
        // RESPONSE TIMESTAMP
        // ------------------------------------------

        response.setRetrievedAt(
                LocalDateTime.now()
        );


        // ------------------------------------------
        // CUSTOMER RESPONSE PRIVACY
        // ------------------------------------------

        protectCustomerTrackingResponse(
                shipment,
                response
        );

        return response;
    }


    // ==========================================
    // 13. CALCULATE CURRENT SHIPMENT STAGE
    // ==========================================

    private int calculateCurrentStage(
            ShipmentStatus shipmentStatus) {

        return switch (shipmentStatus) {

            case PENDING -> 1;

            case PACKED -> 2;

            case SHIPPED -> 3;

            case IN_TRANSIT -> 4;

            case OUT_FOR_DELIVERY,
                 DELIVERY_FAILED -> 5;

            case DELIVERED -> 6;

            case CANCELLED -> 0;
        };
    }


    // ==========================================
    // 14. CALCULATE SHIPMENT PROGRESS
    // ==========================================

    private int calculateProgressPercentage(
            ShipmentStatus shipmentStatus) {

        int currentStage =
                calculateCurrentStage(shipmentStatus);

        if (currentStage <= 1) {

            return 0;
        }

        return ((currentStage - 1) * 100)
                / (TOTAL_STAGES - 1);
    }


    // ==========================================
    // 15. GET CUSTOMER-FRIENDLY STATUS MESSAGE
    // ==========================================

    private String getStatusMessage(
            ShipmentStatus shipmentStatus) {

        return switch (shipmentStatus) {

            case PENDING ->
                    "Your shipment is being prepared.";

            case PACKED ->
                    "Your order has been packed "
                    + "and is awaiting dispatch.";

            case SHIPPED ->
                    "Your order has been shipped.";

            case IN_TRANSIT ->
                    "Your shipment is on its way.";

            case OUT_FOR_DELIVERY ->
                    "Your shipment is out for delivery.";

            case DELIVERED ->
                    "Your order has been delivered successfully.";

            case DELIVERY_FAILED ->
                    "A delivery attempt was unsuccessful. "
                    + "Please check for further updates.";

            case CANCELLED ->
                    "Your shipment has been cancelled. "
                    + "Please contact customer support "
                    + "for further assistance.";
        };
    }


    // ==========================================
    // 16. MAP TRACKING HISTORY RESPONSE
    // ==========================================

    private ShipmentTrackingHistoryResponse
            mapToHistoryResponse(
                    ShipmentTrackingHistory history,
                    boolean customerView) {

        if (customerView && !history.isCustomerVisible()) {

            throw new AccessDeniedException(
                    "Tracking event is not available"
            );
        }

        ShipmentTrackingHistoryResponse response =
                new ShipmentTrackingHistoryResponse();


        // ------------------------------------------
        // EVENT IDENTIFICATION
        // ------------------------------------------

        response.setId(history.getId());

        response.setShipmentId(
                history.getShipment().getId()
        );

        response.setShipmentNumber(
                history.getShipment().getShipmentNumber()
        );


        // ------------------------------------------
        // STATUS INFORMATION
        // ------------------------------------------

        response.setPreviousStatus(
                history.getPreviousStatus()
        );

        response.setShipmentStatus(
                history.getShipmentStatus()
        );


        // ------------------------------------------
        // EVENT INFORMATION
        // ------------------------------------------

        response.setLocation(
                history.getLocation()
        );

        response.setDeliveryAttempt(
                history.getDeliveryAttempt()
        );

        response.setReceivedBy(
                history.getReceivedBy()
        );

        response.setCustomerVisible(
                history.isCustomerVisible()
        );


        // ------------------------------------------
        // EVENT CLASSIFICATION
        // ------------------------------------------

        response.setInitialEvent(
                history.isInitialEvent()
        );

        response.setStatusChanged(
                history.isStatusChanged()
        );

        response.setLocationUpdate(
                history.isLocationUpdate()
        );

        response.setPackingEvent(
                history.isPackingEvent()
        );

        response.setDispatchEvent(
                history.isDispatchEvent()
        );

        response.setTransitEvent(
                history.isTransitEvent()
        );

        response.setOutForDeliveryEvent(
                history.isOutForDeliveryEvent()
        );

        response.setDeliveryEvent(
                history.isDeliveryEvent()
        );

        response.setDeliveryFailureEvent(
                history.isDeliveryFailureEvent()
        );

        response.setCancellationEvent(
                history.isCancellationEvent()
        );

        response.setReactivationEvent(
                history.isReactivationEvent()
        );

        response.setDeliveryRetryEvent(
                history.isDeliveryRetryEvent()
        );


        // ------------------------------------------
        // EVENT TIMESTAMPS
        // ------------------------------------------

        response.setEventTime(
                history.getEventTime()
        );

        response.setCreatedAt(
                history.getCreatedAt()
        );


        // ------------------------------------------
        // CUSTOMER-SAFE INFORMATION
        // ------------------------------------------

        if (customerView) {

            response.setDescription(
                    getCustomerEventDescription(history)
            );

            protectCustomerTrackingHistory(response);

        } else {

            // Operations users can view internal information.

            response.setDescription(
                    history.getDescription()
            );

            response.setFailureReason(
                    history.getFailureReason()
            );

            response.setCancellationReason(
                    history.getCancellationReason()
            );

            response.setUpdatedBy(
                    history.getUpdatedBy()
            );
        }

        return response;
    }


    // ==========================================
    // 17. GET CUSTOMER-SAFE EVENT DESCRIPTION
    // ==========================================

    private String getCustomerEventDescription(
            ShipmentTrackingHistory history) {

        if (history.isInitialEvent()) {

            return "Shipment created and awaiting packing.";
        }

        if (history.isReactivationEvent()) {

            return "Shipment has been reactivated.";
        }

        if (history.isDeliveryRetryEvent()) {

            return "Another delivery attempt is underway.";
        }

        if (history.isStatusChanged()) {

            return getStatusMessage(
                    history.getShipmentStatus()
            );
        }

        if (history.isLocationUpdate()) {

            return "Shipment location information updated.";
        }

        return "Shipment tracking information updated.";
    }


    // ==========================================
    // 18. GET SHIPMENT
    // ==========================================

    private Shipment getShipment(Long shipmentId) {

        validatePositiveId(
                shipmentId,
                "Shipment ID"
        );

        return shipmentRepository
                .findById(shipmentId)
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                shipmentId
                        )
                );
    }


    // ==========================================
    // 19. GET CUSTOMER-OWNED SHIPMENT
    // ==========================================

    private Shipment getCustomerOwnedShipment(
            Long shipmentId,
            Long customerId) {

        validatePositiveId(
                shipmentId,
                "Shipment ID"
        );

        return shipmentRepository
                .findByIdAndOrderCustomerId(
                        shipmentId,
                        customerId
                )
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                shipmentId
                        )
                );
    }


    // ==========================================
    // 20. GET OPERATIONS USER
    // ==========================================

    private Customer getOperationsUser(String email) {

        Customer customer =
                getAuthenticatedAccount(email);

        if (customer.getRole() != Role.ADMIN
                && customer.getRole() != Role.OPERATIONS) {

            throw new AccessDeniedException(
                    "Shipment tracking management requires "
                    + "administrator or operations access"
            );
        }

        return customer;
    }


    // ==========================================
    // 21. GET ACTIVE CUSTOMER
    // ==========================================

    private Customer getActiveCustomer(String email) {

        Customer customer =
                getAuthenticatedAccount(email);

        if (customer.getRole() != Role.CUSTOMER) {

            throw new AccessDeniedException(
                    "Customer account is required"
            );
        }

        return customer;
    }


    // ==========================================
    // 22. GET AUTHENTICATED ACCOUNT
    // ==========================================

    private Customer getAuthenticatedAccount(
            String email) {

        if (email == null || email.isBlank()) {

            throw new AccessDeniedException(
                    "Authenticated account is required"
            );
        }

        String normalizedEmail =
                email.trim()
                        .toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new AccessDeniedException(
                                "Account is unavailable"
                        )
                );

        if (!customer.isActive()) {

            throw new AccessDeniedException(
                    "Account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 23. VALIDATE DATE RANGE
    // ==========================================

    private void validateDateRange(
            LocalDateTime startDate,
            LocalDateTime endDate) {

        if (startDate == null || endDate == null) {

            throw new IllegalArgumentException(
                    "Start date and end date are required"
            );
        }

        if (!startDate.isBefore(endDate)) {

            throw new IllegalArgumentException(
                    "Start date must be before end date"
            );
        }
    }


    // ==========================================
    // 24. VALIDATE POSITIVE ID
    // ==========================================

    private void validatePositiveId(
            Long id,
            String fieldName) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(
                    fieldName + " must be positive"
            );
        }
    }


    // ==========================================
    // 25. PROTECT CUSTOMER TRACKING HISTORY
    // ==========================================

    private void protectCustomerTrackingHistory(
            ShipmentTrackingHistoryResponse response) {

        // Hide internal employee information.

        response.setUpdatedBy(null);

        // Hide recipient information.

        response.setReceivedBy(null);

        // Replace internal delivery failure reasons.

        response.setFailureReason(
                response.getShipmentStatus()
                        == ShipmentStatus.DELIVERY_FAILED
                        ? "Delivery attempt was unsuccessful."
                        : null
        );

        // Replace internal cancellation reasons.

        response.setCancellationReason(
                response.getShipmentStatus()
                        == ShipmentStatus.CANCELLED
                        ? "Shipment has been cancelled."
                        : null
        );
    }


    // ==========================================
    // 26. PROTECT CUSTOMER TRACKING RESPONSE
    // ==========================================

    private void protectCustomerTrackingResponse(
            Shipment shipment,
            ShipmentTrackingResponse response) {

        // Hide external tracking URLs until trusted
        // carrier domain validation is implemented.

        response.setTrackingUrl(null);

        // Hide recipient information.

        response.setReceivedBy(null);

        // Hide carrier and tracking information
        // before shipment dispatch.

        if (!shipment.isDispatched()) {

            response.setShippingCarrier(null);

            response.setCarrierDisplayName(null);

            response.setTrackingNumber(null);

            response.setEstimatedDeliveryDate(null);

            response.setTrackingInformationAvailable(false);

            response.setDeliveryDelayed(false);
        }

        // Replace internal delivery failure information.

        response.setDeliveryFailureReason(
                shipment.getShipmentStatus()
                        == ShipmentStatus.DELIVERY_FAILED
                        ? "Delivery attempt was unsuccessful."
                        : null
        );
    }
}