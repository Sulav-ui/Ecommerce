package com.ecommerce.service;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.OptimisticLockingFailureException;

import com.ecommerce.dto.CancelShipmentRequest;
import com.ecommerce.dto.CreateShipmentRequest;
import com.ecommerce.dto.OrderAddressResponse;
import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ShipmentResponse;
import com.ecommerce.dto.UpdateShipmentRequest;
import com.ecommerce.dto.UpdateShipmentStatusRequest;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderAddress;
import com.ecommerce.entity.Shipment;
import com.ecommerce.entity.ShipmentTrackingHistory;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.Role;
import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;

import com.ecommerce.exception.DuplicateShipmentException;
import com.ecommerce.exception.DuplicateTrackingNumberException;
import com.ecommerce.exception.InvalidShipmentStatusException;
import com.ecommerce.exception.OrderNotFoundException;
import com.ecommerce.exception.ShipmentNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderAddressRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ShipmentRepository;
import com.ecommerce.repository.ShipmentTrackingHistoryRepository;

import org.springframework.context.ApplicationEventPublisher;
import com.ecommerce.event.OrderNotificationEvent;

import com.ecommerce.util.PaginationUtil;

import org.springframework.security.access.AccessDeniedException;

@Service
@Transactional(readOnly = true)
public class ShipmentService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "shipmentNumber",
            "shipmentStatus",
            "shippingCarrier",
            "estimatedDeliveryDate",
            "createdAt",
            "updatedAt",
            "shippedAt",
            "deliveredAt"
    );

    private static final Set<ShipmentStatus> TERMINAL_STATUSES =
            EnumSet.of(
                    ShipmentStatus.DELIVERED,
                    ShipmentStatus.CANCELLED
            );

    private final ShipmentRepository shipmentRepository;

    private final ShipmentTrackingHistoryRepository
            shipmentTrackingHistoryRepository;

    private final OrderRepository orderRepository;

    private final OrderAddressRepository orderAddressRepository;

    private final CustomerRepository customerRepository;
    
    private final ApplicationEventPublisher eventPublisher;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public ShipmentService(
            ShipmentRepository shipmentRepository,
            ShipmentTrackingHistoryRepository
                    shipmentTrackingHistoryRepository,
            OrderRepository orderRepository,
            OrderAddressRepository orderAddressRepository,
            CustomerRepository customerRepository, ApplicationEventPublisher eventPublisher) {

        this.shipmentRepository = shipmentRepository;

        this.shipmentTrackingHistoryRepository =
                shipmentTrackingHistoryRepository;

        this.orderRepository = orderRepository;

        this.orderAddressRepository = orderAddressRepository;

        this.customerRepository = customerRepository;
        
        this.eventPublisher = eventPublisher;
    }


    // ==========================================
    // 2. CREATE SHIPMENT
    // ==========================================

    @Transactional
    public ShipmentResponse createShipment(
            String email,
            CreateShipmentRequest request) {

        Customer operator = getOperationsUser(email);

        Order order = orderRepository
                .findByIdForUpdate(request.getOrderId())
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found with ID: "
                                + request.getOrderId()
                        )
                );

        validateOrderForShipmentCreation(order);

        if (shipmentRepository.existsByOrderId(order.getId())) {

            throw new DuplicateShipmentException(order.getId());
        }

        orderAddressRepository.findByOrderId(order.getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Order shipping address is missing"
                        )
                );

        Shipment shipment = new Shipment();

        shipment.setOrder(order);

        shipment.setShipmentNumber(generateShipmentNumber());

        shipment.setShipmentStatus(ShipmentStatus.PENDING);

        shipment.setDeliveryAttempts(0);

        shipment.setCreatedBy(operator.getEmail());

        shipment.setUpdatedBy(operator.getEmail());

        applyShipmentInformation(
                shipment,
                request.getShippingCarrier(),
                request.getCarrierName(),
                request.getTrackingNumber(),
                request.getTrackingUrl(),
                request.getEstimatedDeliveryDate(),
                request.getCurrentLocation(),
                request.getShipmentNotes()
        );

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        recordTrackingEvent(
                savedShipment,
                null,
                "Shipment created and awaiting packing",
                true,
                operator.getEmail()
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 3. UPDATE SHIPMENT INFORMATION
    // ==========================================

    @Transactional
    public ShipmentResponse updateShipment(
            String email,
            Long shipmentId,
            UpdateShipmentRequest request) {

        Customer operator = getOperationsUser(email);

        Shipment shipment = getLockedShipment(shipmentId);

        validateVersion(shipment, request.getVersion());

        validateOrderForShipmentOperation(shipment.getOrder());

        if (!shipment.isTrackingUpdateAllowed()) {

            throw new InvalidShipmentStatusException(
                    "Shipment information cannot be modified "
                    + "after dispatch or cancellation"
            );
        }

        String previousLocation = shipment.getCurrentLocation();

        applyShipmentInformation(
                shipment,
                request.getShippingCarrier(),
                request.getCarrierName(),
                request.getTrackingNumber(),
                request.getTrackingUrl(),
                request.getEstimatedDeliveryDate(),
                request.getCurrentLocation(),
                request.getShipmentNotes()
        );

        shipment.setUpdatedBy(operator.getEmail());

        shipment.setLastTrackingUpdateAt(LocalDateTime.now());

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        boolean locationChanged = !Objects.equals(
                previousLocation,
                savedShipment.getCurrentLocation()
        );

        recordTrackingEvent(
                savedShipment,
                savedShipment.getShipmentStatus(),
                locationChanged
                        ? "Shipment location information updated"
                        : "Shipment information updated",
                false,
                operator.getEmail()
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 4. UPDATE SHIPMENT STATUS
    // ==========================================

    @Transactional
    public ShipmentResponse updateShipmentStatus(
            String email,
            Long shipmentId,
            UpdateShipmentStatusRequest request) {

        Customer operator = getOperationsUser(email);

        Shipment shipment = getLockedShipment(shipmentId);

        validateVersion(shipment, request.getVersion());

        validateOrderForShipmentOperation(shipment.getOrder());

        ShipmentStatus previousStatus =
                shipment.getShipmentStatus();

        ShipmentStatus requestedStatus =
                request.getShipmentStatus();

        if (requestedStatus == null) {

            throw new IllegalArgumentException(
                    "Shipment status is required"
            );
        }

        if (requestedStatus == ShipmentStatus.CANCELLED) {

            throw new InvalidShipmentStatusException(
                    "Use the shipment cancellation endpoint"
            );
        }

        if (requestedStatus == previousStatus) {

            return updateTrackingInformation(
                    shipment,
                    request,
                    operator.getEmail()
            );
        }

        validateStatusTransition(
                previousStatus,
                requestedStatus
        );

        validateStatusRequest(
                shipment,
                request
        );

        LocalDateTime now = LocalDateTime.now();

        shipment.setShipmentStatus(requestedStatus);

        shipment.setUpdatedBy(operator.getEmail());

        shipment.setLastTrackingUpdateAt(now);

        if (request.getLocation() != null) {

            shipment.setCurrentLocation(
                    normalizeOptional(request.getLocation())
            );
        }

        if (request.getEstimatedDeliveryDate() != null) {

            validateEstimatedDeliveryDate(
                    request.getEstimatedDeliveryDate()
            );

            shipment.setEstimatedDeliveryDate(
                    request.getEstimatedDeliveryDate()
            );
        }

        applyStatusTimestamps(
                shipment,
                requestedStatus,
                request,
                now
        );

        synchronizeOrderStatus(
                shipment,
                requestedStatus,
                now
        );

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        String description =
                getDefaultStatusDescription(requestedStatus);

        // Lifecycle descriptions are server-generated.
        // This prevents internal notes from being exposed.

        recordTrackingEvent(
                savedShipment,
                previousStatus,
                description,
                true,
                operator.getEmail()
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 5. UPDATE TRACKING WITHOUT STATUS CHANGE
    // ==========================================

    private ShipmentResponse updateTrackingInformation(
            Shipment shipment,
            UpdateShipmentStatusRequest request,
            String operatorEmail) {

        if (shipment.isTerminal()) {

            throw new InvalidShipmentStatusException(
                    "Tracking cannot be updated for a terminal shipment"
            );
        }

        if (normalizeOptional(request.getLocation()) == null
                && normalizeOptional(request.getDescription()) == null
                && request.getEstimatedDeliveryDate() == null) {

            throw new IllegalArgumentException(
                    "Provide a location, description "
                    + "or estimated delivery date"
            );
        }

        if (normalizeOptional(request.getFailureReason()) != null
                || normalizeOptional(request.getReceivedBy()) != null) {

            throw new IllegalArgumentException(
                    "Failure reason and recipient information "
                    + "require an appropriate status transition"
            );
        }

        if (request.getLocation() != null) {

            shipment.setCurrentLocation(
                    normalizeOptional(request.getLocation())
            );
        }

        if (request.getEstimatedDeliveryDate() != null) {

            validateEstimatedDeliveryDate(
                    request.getEstimatedDeliveryDate()
            );

            shipment.setEstimatedDeliveryDate(
                    request.getEstimatedDeliveryDate()
            );
        }

        shipment.setUpdatedBy(operatorEmail);

        shipment.setLastTrackingUpdateAt(LocalDateTime.now());

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        String description =
                normalizeOptional(request.getDescription());

        if (description == null) {

            description = "Shipment tracking information updated";
        }

        recordTrackingEvent(
                savedShipment,
                savedShipment.getShipmentStatus(),
                description,
                request.isCustomerVisible(),
                operatorEmail
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 6. CANCEL SHIPMENT
    // ==========================================

    @Transactional
    public ShipmentResponse cancelShipment(
            String email,
            Long shipmentId,
            CancelShipmentRequest request) {

        Customer operator = getOperationsUser(email);

        Shipment shipment = getLockedShipment(shipmentId);

        validateVersion(shipment, request.getVersion());

        validateOrderForShipmentOperation(shipment.getOrder());

        if (!shipment.isCancellationAllowed()) {

            throw new InvalidShipmentStatusException(
                    "Only pending or packed shipments "
                    + "can be cancelled"
            );
        }

        String cancellationReason =
                normalizeOptional(request.getCancellationReason());

        if (cancellationReason == null
                || cancellationReason.length() < 3
                || cancellationReason.length() > 500) {

            throw new IllegalArgumentException(
                    "Cancellation reason must contain "
                    + "3 to 500 characters"
            );
        }

        ShipmentStatus previousStatus =
                shipment.getShipmentStatus();

        LocalDateTime now = LocalDateTime.now();

        shipment.setShipmentStatus(ShipmentStatus.CANCELLED);

        shipment.setCancellationReason(cancellationReason);

        shipment.setCancelledAt(now);

        shipment.setLastTrackingUpdateAt(now);

        shipment.setUpdatedBy(operator.getEmail());

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        recordTrackingEvent(
                savedShipment,
                previousStatus,
                "Shipment cancelled before dispatch",
                true,
                operator.getEmail()
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 7. REACTIVATE SHIPMENT
    // ==========================================

    @Transactional
    public ShipmentResponse reactivateShipment(
            String email,
            Long shipmentId,
            Long version) {

        Customer operator = getOperationsUser(email);

        Shipment shipment = getLockedShipment(shipmentId);

        validateVersion(shipment, version);

        validateOrderForShipmentCreation(shipment.getOrder());

        if (!shipment.isReactivationAllowed()) {

            throw new InvalidShipmentStatusException(
                    "Shipment is not eligible for reactivation"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        shipment.setShipmentStatus(ShipmentStatus.PENDING);

        shipment.setCancellationReason(null);

        shipment.setCancelledAt(null);

        shipment.setPackedAt(null);

        shipment.setDeliveryFailureReason(null);

        shipment.setDeliveryAttempts(0);

        shipment.setReceivedBy(null);

        shipment.setReactivatedAt(now);

        shipment.setLastTrackingUpdateAt(now);

        shipment.setUpdatedBy(operator.getEmail());

        if (shipment.getEstimatedDeliveryDate() != null
                && shipment.getEstimatedDeliveryDate()
                        .isBefore(LocalDate.now())) {

            shipment.setEstimatedDeliveryDate(null);
        }

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        recordTrackingEvent(
                savedShipment,
                ShipmentStatus.CANCELLED,
                "Shipment reactivated and awaiting packing",
                true,
                operator.getEmail()
        );

        return mapToShipmentResponse(savedShipment, false);
    }


    // ==========================================
    // 8. GET SHIPMENT BY ID
    // ==========================================

    public ShipmentResponse getShipmentById(
            String email,
            Long shipmentId) {

        getOperationsUser(email);

        Shipment shipment = shipmentRepository
                .findById(shipmentId)
                .orElseThrow(() ->
                        new ShipmentNotFoundException(shipmentId)
                );

        return mapToShipmentResponse(shipment, false);
    }


    // ==========================================
    // 9. GET SHIPMENT BY ORDER ID
    // ==========================================

    public ShipmentResponse getShipmentByOrderId(
            String email,
            Long orderId) {

        getOperationsUser(email);

        Shipment shipment = shipmentRepository
                .findByOrderId(orderId)
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                "Shipment not found for order ID: "
                                + orderId
                        )
                );

        return mapToShipmentResponse(shipment, false);
    }


    // ==========================================
    // 10. GET SHIPMENT BY SHIPMENT NUMBER
    // ==========================================

    public ShipmentResponse getShipmentByNumber(
            String email,
            String shipmentNumber) {

        getOperationsUser(email);

        Shipment shipment = shipmentRepository
                .findByShipmentNumber(
                        normalizeRequired(
                                shipmentNumber,
                                "Shipment number"
                        ).toUpperCase(Locale.ROOT)
                )
                .orElseThrow(() ->
                        new ShipmentNotFoundException(
                                "Shipment not found"
                        )
                );

        return mapToShipmentResponse(shipment, false);
    }


    // ==========================================
    // 11. GET ALL SHIPMENTS
    // ==========================================

    public PageResponse<ShipmentResponse> getAllShipments(
            String email,
            ShipmentStatus shipmentStatus,
            ShippingCarrier shippingCarrier,
            String keyword,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        getOperationsUser(email);

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                sortBy,
                sortDirection,
                ALLOWED_SORT_FIELDS
        );

        Page<Shipment> shipments =
                shipmentRepository.searchShipments(
                        shipmentStatus,
                        shippingCarrier,
                        normalizeOptional(keyword),
                        pageable
                );

        return new PageResponse<>(
                shipments.map(shipment ->
                        mapToShipmentResponse(shipment, false)
                )
        );
    }


    // ==========================================
    // 12. GET DELAYED SHIPMENTS
    // ==========================================

    public PageResponse<ShipmentResponse> getDelayedShipments(
            String email,
            int page,
            int size) {

        getOperationsUser(email);

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                "estimatedDeliveryDate",
                "asc",
                ALLOWED_SORT_FIELDS
        );

        Page<Shipment> shipments =
                shipmentRepository.findDelayedShipments(
                        LocalDate.now(),
                        TERMINAL_STATUSES,
                        pageable
                );

        return new PageResponse<>(
                shipments.map(shipment ->
                        mapToShipmentResponse(shipment, false)
                )
        );
    }


    // ==========================================
    // 13. GET SHIPMENTS READY FOR DISPATCH
    // ==========================================

    public PageResponse<ShipmentResponse>
            getShipmentsReadyForDispatch(
                    String email,
                    int page,
                    int size) {

        getOperationsUser(email);

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                "createdAt",
                "asc",
                ALLOWED_SORT_FIELDS
        );

        Page<Shipment> shipments =
                shipmentRepository.findShipmentsReadyForDispatch(
                        ShipmentStatus.PACKED,
                        ShippingCarrier.OTHER,
                        pageable
                );

        return new PageResponse<>(
                shipments.map(shipment ->
                        mapToShipmentResponse(shipment, false)
                )
        );
    }


    // ==========================================
    // 14. GET CUSTOMER SHIPMENTS
    // ==========================================

    public PageResponse<ShipmentResponse> getCustomerShipments(
            String email,
            ShipmentStatus shipmentStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Customer customer = getActiveCustomer(email);

        Pageable pageable = PaginationUtil.createPageable(
                page,
                size,
                sortBy,
                sortDirection,
                ALLOWED_SORT_FIELDS
        );

        Page<Shipment> shipments;

        if (shipmentStatus == null) {

            shipments = shipmentRepository.findByOrderCustomerId(
                    customer.getId(),
                    pageable
            );

        } else {

            shipments = shipmentRepository
                    .findByOrderCustomerIdAndShipmentStatus(
                            customer.getId(),
                            shipmentStatus,
                            pageable
                    );
        }

        return new PageResponse<>(
                shipments.map(shipment ->
                        mapToShipmentResponse(shipment, true)
                )
        );
    }


    // ==========================================
    // 15. GET CUSTOMER SHIPMENT BY ID
    // ==========================================

    public ShipmentResponse getCustomerShipmentById(
            String email,
            Long shipmentId) {

        Customer customer = getActiveCustomer(email);

        Shipment shipment = shipmentRepository
                .findByIdAndOrderCustomerId(
                        shipmentId,
                        customer.getId()
                )
                .orElseThrow(() ->
                        new ShipmentNotFoundException(shipmentId)
                );

        return mapToShipmentResponse(shipment, true);
    }


    // ==========================================
    // 16. GET CUSTOMER SHIPMENT BY ORDER
    // ==========================================

    public ShipmentResponse getCustomerShipmentByOrderId(
            String email,
            Long orderId) {

        Customer customer = getActiveCustomer(email);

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

        return mapToShipmentResponse(shipment, true);
    }


    // ==========================================
    // 17. GET LOCKED SHIPMENT
    // ==========================================

    private Shipment getLockedShipment(Long shipmentId) {

        if (shipmentId == null || shipmentId <= 0) {

            throw new IllegalArgumentException(
                    "Valid shipment ID is required"
            );
        }

        Long orderId = shipmentRepository
                .findOrderIdByShipmentId(shipmentId)
                .orElseThrow(() ->
                        new ShipmentNotFoundException(shipmentId)
                );

        // Always lock the order before the shipment.

        orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Associated order not found"
                        )
                );

        return shipmentRepository
                .findByIdForUpdate(shipmentId)
                .orElseThrow(() ->
                        new ShipmentNotFoundException(shipmentId)
                );
    }


    // ==========================================
    // 18. VALIDATE ORDER FOR SHIPMENT CREATION
    // ==========================================

    private void validateOrderForShipmentCreation(Order order) {

        validateOrderForShipmentOperation(order);

        if (order.getOrderStatus() != OrderStatus.PROCESSING) {

            throw new InvalidShipmentStatusException(
                    "Order must be in PROCESSING status "
                    + "before shipment creation or reactivation"
            );
        }
    }


    // ==========================================
    // 19. VALIDATE ORDER PAYMENT AND STATUS
    // ==========================================

    private void validateOrderForShipmentOperation(Order order) {

        if (order.getPaymentStatus() != PaymentStatus.SUCCESS) {

            throw new InvalidShipmentStatusException(
                    "Shipment operations require a successfully paid order"
            );
        }

        if (order.getOrderStatus() == OrderStatus.CANCELLED) {

            throw new InvalidShipmentStatusException(
                    "Shipment operations are not allowed "
                    + "for cancelled orders"
            );
        }

        if (order.getOrderStatus() == OrderStatus.DELIVERED) {

            throw new InvalidShipmentStatusException(
                    "Order has already been delivered"
            );
        }
    }


    // ==========================================
    // 20. VALIDATE OPTIMISTIC LOCKING VERSION
    // ==========================================

    private void validateVersion(
            Shipment shipment,
            Long expectedVersion) {

        if (expectedVersion == null || expectedVersion < 0) {

            throw new IllegalArgumentException(
                    "Valid shipment version is required"
            );
        }

        if (!Objects.equals(
                shipment.getVersion(),
                expectedVersion)) {

            throw new OptimisticLockingFailureException(
                    "Shipment was modified by another operation. "
                    + "Retrieve the latest shipment and try again."
            );
        }
    }


    // ==========================================
    // 21. APPLY SHIPMENT INFORMATION
    // ==========================================

    private void applyShipmentInformation(
            Shipment shipment,
            ShippingCarrier shippingCarrier,
            String carrierName,
            String trackingNumber,
            String trackingUrl,
            LocalDate estimatedDeliveryDate,
            String currentLocation,
            String shipmentNotes) {

        String normalizedCarrierName =
                normalizeOptional(carrierName);

        String normalizedTrackingNumber =
                normalizeTrackingNumber(trackingNumber);

        String normalizedTrackingUrl =
                normalizeOptional(trackingUrl);

        validateCarrierInformation(
                shippingCarrier,
                normalizedCarrierName,
                normalizedTrackingNumber,
                normalizedTrackingUrl
        );

        validateTrackingNumberUniqueness(
                shipment.getId(),
                shippingCarrier,
                normalizedTrackingNumber
        );

        validateEstimatedDeliveryDate(
                estimatedDeliveryDate
        );

        validateTrackingUrl(normalizedTrackingUrl);

        shipment.setShippingCarrier(shippingCarrier);

        shipment.setCarrierName(
                shippingCarrier == ShippingCarrier.OTHER
                        ? normalizedCarrierName
                        : null
        );

        shipment.setTrackingNumber(normalizedTrackingNumber);

        shipment.setTrackingUrl(normalizedTrackingUrl);

        shipment.setEstimatedDeliveryDate(
                estimatedDeliveryDate
        );

        shipment.setCurrentLocation(
                normalizeOptional(currentLocation)
        );

        shipment.setShipmentNotes(
                normalizeOptional(shipmentNotes)
        );
    }


    // ==========================================
    // 22. VALIDATE CARRIER INFORMATION
    // ==========================================

    private void validateCarrierInformation(
            ShippingCarrier shippingCarrier,
            String carrierName,
            String trackingNumber,
            String trackingUrl) {

        if (shippingCarrier == null) {

            if (carrierName != null
                    || trackingNumber != null
                    || trackingUrl != null) {

                throw new IllegalArgumentException(
                        "Shipping carrier is required "
                        + "when providing tracking information"
                );
            }

            return;
        }

        if (shippingCarrier == ShippingCarrier.OTHER
                && carrierName == null) {

            throw new IllegalArgumentException(
                    "Custom carrier name is required "
                    + "when carrier is OTHER"
            );
        }

        if (shippingCarrier != ShippingCarrier.OTHER
                && carrierName != null) {

            throw new IllegalArgumentException(
                    "Custom carrier name is only allowed "
                    + "when carrier is OTHER"
            );
        }

        if (trackingUrl != null && trackingNumber == null) {

            throw new IllegalArgumentException(
                    "Tracking number is required "
                    + "when providing a tracking URL"
            );
        }
    }


    // ==========================================
    // 23. VALIDATE TRACKING NUMBER UNIQUENESS
    // ==========================================

    private void validateTrackingNumberUniqueness(
            Long shipmentId,
            ShippingCarrier shippingCarrier,
            String trackingNumber) {

        if (shippingCarrier == null || trackingNumber == null) {

            return;
        }

        boolean duplicate;

        if (shipmentId == null) {

            duplicate = shipmentRepository
                    .existsByShippingCarrierAndTrackingNumber(
                            shippingCarrier,
                            trackingNumber
                    );

        } else {

            duplicate = shipmentRepository
                    .existsByShippingCarrierAndTrackingNumberAndIdNot(
                            shippingCarrier,
                            trackingNumber,
                            shipmentId
                    );
        }

        if (duplicate) {

            throw new DuplicateTrackingNumberException(
                    shippingCarrier,
                    trackingNumber
            );
        }
    }


    // ==========================================
    // 24. VALIDATE TRACKING URL
    // ==========================================

    private void validateTrackingUrl(String trackingUrl) {

        if (trackingUrl == null) {

            return;
        }

        if (trackingUrl.length() > 1000) {

            throw new IllegalArgumentException(
                    "Tracking URL is too long"
            );
        }

        URI uri;

        try {

            uri = URI.create(trackingUrl);

        } catch (IllegalArgumentException ex) {

            throw new IllegalArgumentException(
                    "Invalid tracking URL"
            );
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getUserInfo() != null
                || uri.getFragment() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)) {

            throw new IllegalArgumentException(
                    "Tracking URL must be a valid HTTPS URL"
            );
        }

        String host = uri.getHost().toLowerCase(Locale.ROOT);

        if (!host.contains(".")
                || host.endsWith(".local")
                || host.endsWith(".internal")
                || host.matches("[0-9.]+")
                || host.contains(":")) {

            throw new IllegalArgumentException(
                    "Tracking URL must use a valid public domain"
            );
        }
    }


    // ==========================================
    // 25. VALIDATE ESTIMATED DELIVERY DATE
    // ==========================================

    private void validateEstimatedDeliveryDate(
            LocalDate estimatedDeliveryDate) {

        if (estimatedDeliveryDate != null
                && estimatedDeliveryDate.isBefore(LocalDate.now())) {

            throw new IllegalArgumentException(
                    "Estimated delivery date cannot be in the past"
            );
        }
    }


    // ==========================================
    // 26. VALIDATE STATUS TRANSITION
    // ==========================================

    private void validateStatusTransition(
            ShipmentStatus currentStatus,
            ShipmentStatus requestedStatus) {

        boolean valid = switch (currentStatus) {

            case PENDING ->
                    requestedStatus == ShipmentStatus.PACKED;

            case PACKED ->
                    requestedStatus == ShipmentStatus.SHIPPED;

            case SHIPPED ->
                    requestedStatus == ShipmentStatus.IN_TRANSIT
                    || requestedStatus ==
                            ShipmentStatus.OUT_FOR_DELIVERY;

            case IN_TRANSIT ->
                    requestedStatus ==
                            ShipmentStatus.OUT_FOR_DELIVERY;

            case OUT_FOR_DELIVERY ->
                    requestedStatus == ShipmentStatus.DELIVERED
                    || requestedStatus ==
                            ShipmentStatus.DELIVERY_FAILED;

            case DELIVERY_FAILED ->
                    requestedStatus ==
                            ShipmentStatus.OUT_FOR_DELIVERY;

            case DELIVERED, CANCELLED -> false;
        };

        if (!valid) {

            throw new InvalidShipmentStatusException(
                    currentStatus,
                    requestedStatus
            );
        }
    }


    // ==========================================
    // 27. VALIDATE STATUS REQUEST
    // ==========================================

    private void validateStatusRequest(
            Shipment shipment,
            UpdateShipmentStatusRequest request) {

        ShipmentStatus requestedStatus =
                request.getShipmentStatus();

        if (requestedStatus == ShipmentStatus.SHIPPED
                && !shipment.isReadyForDispatch()) {

            throw new InvalidShipmentStatusException(
                    "Shipment must be packed and contain "
                    + "valid carrier and tracking information"
            );
        }

        if (requestedStatus == ShipmentStatus.DELIVERY_FAILED) {

            String failureReason =
                    normalizeOptional(request.getFailureReason());

            if (failureReason == null) {

                throw new IllegalArgumentException(
                        "Delivery failure reason is required"
                );
            }

        } else if (normalizeOptional(
                request.getFailureReason()) != null) {

            throw new IllegalArgumentException(
                    "Failure reason is only allowed "
                    + "for DELIVERY_FAILED status"
            );
        }

        if (requestedStatus != ShipmentStatus.DELIVERED
                && normalizeOptional(
                        request.getReceivedBy()) != null) {

            throw new IllegalArgumentException(
                    "Recipient information is only allowed "
                    + "for DELIVERED status"
            );
        }
    }


    // ==========================================
    // 28. APPLY STATUS TIMESTAMPS
    // ==========================================

    private void applyStatusTimestamps(
            Shipment shipment,
            ShipmentStatus requestedStatus,
            UpdateShipmentStatusRequest request,
            LocalDateTime now) {

        switch (requestedStatus) {

            case PACKED -> {

                shipment.setPackedAt(now);
            }

            case SHIPPED -> {

                shipment.setShippedAt(now);
            }

            case IN_TRANSIT -> {

                shipment.setInTransitAt(now);
            }

            case OUT_FOR_DELIVERY -> {

                shipment.setOutForDeliveryAt(now);

                shipment.setDeliveryAttempts(
                        Math.addExact(
                                shipment.getDeliveryAttempts(),
                                1
                        )
                );

                shipment.setDeliveryFailureReason(null);
            }

            case DELIVERED -> {

                shipment.setDeliveredAt(now);

                shipment.setReceivedBy(
                        normalizeOptional(request.getReceivedBy())
                );

                shipment.setDeliveryFailureReason(null);
            }

            case DELIVERY_FAILED -> {

                shipment.setDeliveryFailedAt(now);

                shipment.setDeliveryFailureReason(
                        normalizeOptional(request.getFailureReason())
                );
            }

            default -> throw new InvalidShipmentStatusException(
                    "Unsupported shipment status transition"
            );
        }
    }


    // ==========================================
    // 29. SYNCHRONIZE ORDER STATUS
    // ==========================================

    private void synchronizeOrderStatus(
            Shipment shipment,
            ShipmentStatus shipmentStatus,
            LocalDateTime now) {

        Order order = shipment.getOrder();

        OrderStatus currentOrderStatus =
                order.getOrderStatus();

        switch (shipmentStatus) {

            case PACKED -> {

                requireOrderStatus(
                        order,
                        OrderStatus.PROCESSING
                );
            }

            case SHIPPED -> {

                requireOrderStatus(
                        order,
                        OrderStatus.PROCESSING
                );

                order.setOrderStatus(OrderStatus.SHIPPED);

                order.setShippedAt(now);
            }

            case IN_TRANSIT -> {

                requireOrderStatus(
                        order,
                        OrderStatus.SHIPPED
                );
            }

            case OUT_FOR_DELIVERY -> {

                if (currentOrderStatus == OrderStatus.SHIPPED) {

                    order.setOrderStatus(
                            OrderStatus.OUT_FOR_DELIVERY
                    );

                    order.setOutForDeliveryAt(now);

                } else {

                    requireOrderStatus(
                            order,
                            OrderStatus.OUT_FOR_DELIVERY
                    );
                }
            }

            case DELIVERY_FAILED -> {

                requireOrderStatus(
                        order,
                        OrderStatus.OUT_FOR_DELIVERY
                );
            }

            case DELIVERED -> {

                requireOrderStatus(
                        order,
                        OrderStatus.OUT_FOR_DELIVERY
                );

                order.setOrderStatus(OrderStatus.DELIVERED);

                order.setDeliveredAt(now);
            }

            default -> {

                // No order status change required.
            }
        }

        if (currentOrderStatus != order.getOrderStatus()) {

            orderRepository.save(order);
            publishOrderNotification(order);
        }
    }


    // ==========================================
    // 30. REQUIRE EXPECTED ORDER STATUS
    // ==========================================

    private void requireOrderStatus(
            Order order,
            OrderStatus expectedStatus) {

        if (order.getOrderStatus() != expectedStatus) {

            throw new InvalidShipmentStatusException(
                    "Associated order must be in "
                    + expectedStatus
                    + " status. Current order status: "
                    + order.getOrderStatus()
            );
        }
    }


    // ==========================================
    // 31. RECORD TRACKING EVENT
    // ==========================================

    private void recordTrackingEvent(
            Shipment shipment,
            ShipmentStatus previousStatus,
            String description,
            boolean customerVisible,
            String operatorEmail) {

        ShipmentTrackingHistory history =
                new ShipmentTrackingHistory();

        history.setShipment(shipment);

        history.setPreviousStatus(previousStatus);

        history.setShipmentStatus(
                shipment.getShipmentStatus()
        );

        history.setLocation(shipment.getCurrentLocation());

        history.setDescription(description);

        history.setDeliveryAttempt(
                shipment.getDeliveryAttempts()
        );

        history.setCustomerVisible(customerVisible);

        history.setUpdatedBy(operatorEmail);

        history.setEventTime(LocalDateTime.now());

        if (shipment.getShipmentStatus()
                == ShipmentStatus.DELIVERY_FAILED) {

            history.setFailureReason(
                    shipment.getDeliveryFailureReason()
            );
        }

        if (shipment.getShipmentStatus()
                == ShipmentStatus.CANCELLED) {

            history.setCancellationReason(
                    shipment.getCancellationReason()
            );
        }

        if (shipment.getShipmentStatus()
                == ShipmentStatus.DELIVERED) {

            history.setReceivedBy(
                    shipment.getReceivedBy()
            );
        }

        shipmentTrackingHistoryRepository.save(history);
    }


    // ==========================================
    // 32. DEFAULT STATUS DESCRIPTION
    // ==========================================

    private String getDefaultStatusDescription(
            ShipmentStatus shipmentStatus) {

        return switch (shipmentStatus) {

            case PENDING ->
                    "Shipment is awaiting packing";

            case PACKED ->
                    "Order items have been packed";

            case SHIPPED ->
                    "Shipment has been dispatched";

            case IN_TRANSIT ->
                    "Shipment is in transit";

            case OUT_FOR_DELIVERY ->
                    "Shipment is out for delivery";

            case DELIVERED ->
                    "Shipment has been delivered successfully";

            case DELIVERY_FAILED ->
                    "Delivery attempt was unsuccessful";

            case CANCELLED ->
                    "Shipment has been cancelled";
        };
    }


    // ==========================================
    // 33. GENERATE UNIQUE SHIPMENT NUMBER
    // ==========================================

    private String generateShipmentNumber() {

        String shipmentNumber;

        do {

            shipmentNumber = "SHP-"
                    + UUID.randomUUID()
                            .toString()
                            .replace("-", "")
                            .toUpperCase(Locale.ROOT);

        } while (
                shipmentRepository.existsByShipmentNumber(
                        shipmentNumber
                )
        );

        return shipmentNumber;
    }


    // ==========================================
    // 34. GET OPERATIONS USER
    // ==========================================

    private Customer getOperationsUser(String email) {

        Customer customer = getAuthenticatedAccount(email);

        if (customer.getRole() != Role.ADMIN
                && customer.getRole() != Role.OPERATIONS) {

            throw new AccessDeniedException(
                    "Shipment management requires "
                    + "administrator or operations access"
            );
        }

        return customer;
    }


    // ==========================================
    // 35. GET ACTIVE CUSTOMER
    // ==========================================

    private Customer getActiveCustomer(String email) {

        Customer customer = getAuthenticatedAccount(email);

        if (customer.getRole() != Role.CUSTOMER) {

            throw new AccessDeniedException(
                    "Customer account is required"
            );
        }

        return customer;
    }


    // ==========================================
    // 36. GET AUTHENTICATED ACCOUNT
    // ==========================================

    private Customer getAuthenticatedAccount(String email) {

        String normalizedEmail = normalizeRequired(
                email,
                "Email"
        ).toLowerCase(Locale.ROOT);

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
    // 37. NORMALIZE TRACKING NUMBER
    // ==========================================

    private String normalizeTrackingNumber(
            String trackingNumber) {

        String normalized =
                normalizeOptional(trackingNumber);

        if (normalized == null) {

            return null;
        }

        normalized = normalized.toUpperCase(Locale.ROOT);

        if (normalized.length() > 100
                || !normalized.matches("^[A-Z0-9_-]+$")) {

            throw new IllegalArgumentException(
                    "Tracking number contains invalid characters"
            );
        }

        return normalized;
    }


    // ==========================================
    // 38. NORMALIZE OPTIONAL STRING
    // ==========================================

    private String normalizeOptional(String value) {

        if (value == null || value.isBlank()) {

            return null;
        }

        return value.trim();
    }


    // ==========================================
    // 39. NORMALIZE REQUIRED STRING
    // ==========================================

    private String normalizeRequired(
            String value,
            String fieldName) {

        String normalized = normalizeOptional(value);

        if (normalized == null) {

            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        return normalized;
    }


    // ==========================================
    // 40. MAP ORDER SHIPPING ADDRESS
    // ==========================================

    private OrderAddressResponse mapShippingAddress(
            Long orderId) {

        OrderAddress address = orderAddressRepository
                .findByOrderId(orderId)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Order shipping address is missing"
                        )
                );

        OrderAddressResponse response =
                new OrderAddressResponse();

        response.setFullName(address.getFullName());

        response.setPhone(address.getPhone());

        response.setAddressLine1(address.getAddressLine1());

        response.setAddressLine2(address.getAddressLine2());

        response.setCity(address.getCity());

        response.setState(address.getState());

        response.setPostalCode(address.getPostalCode());

        response.setCountry(address.getCountry());

        return response;
    }


    // ==========================================
    // 41. MAP SHIPMENT RESPONSE
    // ==========================================

    private ShipmentResponse mapToShipmentResponse(
            Shipment shipment,
            boolean customerView) {

        Order order = shipment.getOrder();

        ShipmentResponse response = new ShipmentResponse();

        // ==========================================
        // SHIPMENT INFORMATION
        // ==========================================

        response.setId(shipment.getId());

        response.setShipmentNumber(
                shipment.getShipmentNumber()
        );

        response.setOrderId(order.getId());

        response.setOrderNumber(order.getOrderNumber());

        response.setOrderStatus(order.getOrderStatus());

        response.setPaymentStatus(order.getPaymentStatus());

        // ==========================================
        // CUSTOMER INFORMATION
        // ==========================================

        response.setCustomerId(order.getCustomer().getId());

        response.setCustomerFirstName(
                order.getCustomerFirstName()
        );

        response.setCustomerLastName(
                order.getCustomerLastName()
        );

        response.setCustomerEmail(
                order.getCustomerEmail()
        );

        // ==========================================
        // CARRIER AND TRACKING INFORMATION
        // ==========================================

        response.setShippingCarrier(
                shipment.getShippingCarrier()
        );

        response.setCarrierName(
                shipment.getCarrierName()
        );

        response.setCarrierDisplayName(
                shipment.getCarrierDisplayName()
        );

        response.setTrackingNumber(
                shipment.getTrackingNumber()
        );

        response.setTrackingUrl(
                shipment.getTrackingUrl()
        );

        response.setShipmentStatus(
                shipment.getShipmentStatus()
        );

        // ==========================================
        // SHIPPING ADDRESS
        // ==========================================

        response.setShippingAddress(
                mapShippingAddress(order.getId())
        );

        // ==========================================
        // DELIVERY INFORMATION
        // ==========================================

        response.setEstimatedDeliveryDate(
                shipment.getEstimatedDeliveryDate()
        );

        response.setDeliveryAttempts(
                shipment.getDeliveryAttempts()
        );

        response.setReceivedBy(
                shipment.getReceivedBy()
        );

        // ==========================================
        // SHIPMENT TIMESTAMPS
        // ==========================================

        response.setPackedAt(
                shipment.getPackedAt()
        );

        response.setShippedAt(
                shipment.getShippedAt()
        );

        response.setInTransitAt(
                shipment.getInTransitAt()
        );

        response.setOutForDeliveryAt(
                shipment.getOutForDeliveryAt()
        );

        response.setDeliveredAt(
                shipment.getDeliveredAt()
        );

        response.setDeliveryFailedAt(
                shipment.getDeliveryFailedAt()
        );

        response.setCancelledAt(
                shipment.getCancelledAt()
        );

        response.setReactivatedAt(
                shipment.getReactivatedAt()
        );

        // ==========================================
        // SHIPMENT STATUS FLAGS
        // ==========================================

        response.setTrackingInformationAvailable(
                shipment.hasTrackingInformation()
        );

        response.setDispatched(
                shipment.isDispatched()
        );

        response.setDelivered(
                shipment.isDelivered()
        );

        response.setDeliveryDelayed(
                shipment.isDeliveryDelayed()
        );

        response.setTerminal(
                shipment.isTerminal()
        );

        response.setCreatedAt(
                shipment.getCreatedAt()
        );

        // ==========================================
        // CUSTOMER-SPECIFIC RESPONSE
        // ==========================================

        if (customerView) {

            response.setTotalTrackingEvents(
                    shipmentTrackingHistoryRepository
                            .countByShipmentIdAndCustomerVisibleTrue(
                                    shipment.getId()
                            )
            );

            shipmentTrackingHistoryRepository
                    .findFirstByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(
                            shipment.getId(),
                            order.getCustomer().getId()
                    )
                    .ifPresent(history -> {

                        response.setCurrentLocation(
                                history.getLocation()
                        );

                        response.setLastTrackingUpdateAt(
                                history.getEventTime()
                        );
                    });

            if (shipment.isDeliveryFailed()) {

                response.setDeliveryFailureReason(
                        "Delivery attempt was unsuccessful"
                );
            }

            if (shipment.isCancelled()) {

                response.setCancellationReason(
                        "Shipment was cancelled before dispatch"
                );
            }

            // Protect customer-facing shipment information.

            protectCustomerShipmentResponse(
                    shipment,
                    response
            );

            if (!shipment.isDispatched()) {
                response.setDeliveryDelayed(false);
            }

        } else {

            // ==========================================
            // ADMIN AND OPERATIONS RESPONSE
            // ==========================================

            response.setCurrentLocation(
                    shipment.getCurrentLocation()
            );

            response.setLastTrackingUpdateAt(
                    shipment.getLastTrackingUpdateAt()
            );

            response.setShipmentNotes(
                    shipment.getShipmentNotes()
            );

            response.setCancellationReason(
                    shipment.getCancellationReason()
            );

            response.setDeliveryFailureReason(
                    shipment.getDeliveryFailureReason()
            );

            response.setTrackingUpdateAllowed(
                    shipment.isTrackingUpdateAllowed()
            );

            response.setCancellationAllowed(
                    shipment.isCancellationAllowed()
            );

            response.setReactivationAllowed(
                    shipment.isReactivationAllowed()
            );

            response.setReadyForDispatch(
                    shipment.isReadyForDispatch()
            );

            response.setTotalTrackingEvents(
                    shipmentTrackingHistoryRepository
                            .countByShipmentId(shipment.getId())
            );

            response.setCreatedBy(
                    shipment.getCreatedBy()
            );

            response.setUpdatedBy(
                    shipment.getUpdatedBy()
            );

            response.setUpdatedAt(
                    shipment.getUpdatedAt()
            );

            response.setVersion(
                    shipment.getVersion()
            );
        }

        return response;
    }
    
    
    private void publishOrderNotification(Order order) {

        OrderStatus status = order.getOrderStatus();

        if (status != OrderStatus.SHIPPED
                && status != OrderStatus.OUT_FOR_DELIVERY
                && status != OrderStatus.DELIVERED) {

            return;
        }

        eventPublisher.publishEvent(
                new OrderNotificationEvent(
                        order.getCustomer().getId(),
                        order.getId(),
                        order.getOrderNumber(),
                        status));
    }
    
    private void protectCustomerShipmentResponse(
            Shipment shipment,
            ShipmentResponse response) {

        // Hide internal operational information.

        response.setShipmentNotes(null);

        response.setCreatedBy(null);

        response.setUpdatedBy(null);

        response.setVersion(null);

        response.setReceivedBy(null);

        // Hide external URLs until carrier validation is implemented.

        response.setTrackingUrl(null);

        // Hide tracking information before dispatch.

        if (!shipment.isDispatched()) {

            response.setShippingCarrier(null);

            response.setCarrierName(null);

            response.setCarrierDisplayName(null);

            response.setTrackingNumber(null);

            response.setEstimatedDeliveryDate(null);

            response.setTrackingInformationAvailable(false);
        }

        // Replace internal failure reasons.

        response.setDeliveryFailureReason(
                shipment.getShipmentStatus()
                        == ShipmentStatus.DELIVERY_FAILED
                        ? "Delivery attempt was unsuccessful."
                        : null);

        // Replace internal cancellation reasons.

        response.setCancellationReason(
                shipment.getShipmentStatus()
                        == ShipmentStatus.CANCELLED
                        ? "Shipment has been cancelled."
                        : null);

        // Customers cannot perform operational actions.

        response.setTrackingUpdateAllowed(false);

        response.setCancellationAllowed(false);

        response.setReactivationAllowed(false);

        response.setReadyForDispatch(false);
    }
}