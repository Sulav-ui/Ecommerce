package com.ecommerce.service;

import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.AdminOrderCancellationResponse;
import com.ecommerce.dto.CustomerOrderCancellationResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.OrderCancellation;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.Role;

import com.ecommerce.exception.OrderCancellationNotFoundException;

import com.ecommerce.mapper.OrderCancellationMapper;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderCancellationRepository;

import com.ecommerce.util.PaginationUtil;

@Service
@Transactional(readOnly = true)
public class OrderCancellationQueryService {

    // ==========================================
    // 1. ALLOWED SORT FIELDS
    // ==========================================

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(

                    "id",

                    "cancellationNumber",

                    "cancellationStatus",

                    "refundAmount",

                    "requestedAt",

                    "completedAt",

                    "failedAt",

                    "nextRetryAt",

                    "lastReconciledAt"
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final CustomerRepository
            customerRepository;

    private final OrderCancellationMapper
            orderCancellationMapper;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public OrderCancellationQueryService(
            OrderCancellationRepository orderCancellationRepository,
            CustomerRepository customerRepository,
            OrderCancellationMapper orderCancellationMapper) {

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.customerRepository =
                customerRepository;

        this.orderCancellationMapper =
                orderCancellationMapper;
    }


    // ==========================================
    // 4. VALIDATE IDENTIFIER
    // ==========================================

    private void validateId(
            Long id,
            String fieldName) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(
                    "Valid " + fieldName + " is required"
            );
        }
    }


    // ==========================================
    // 5. NORMALIZE OPTIONAL VALUE
    // ==========================================

    private String normalizeOptional(
            String value) {

        if (value == null || value.isBlank()) {

            return null;
        }

        return value.strip();
    }


    // ==========================================
    // 6. NORMALIZE REQUIRED VALUE
    // ==========================================

    private String normalizeRequired(
            String value,
            String fieldName) {

        String normalized =
                normalizeOptional(value);

        if (normalized == null) {

            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        return normalized;
    }


    // ==========================================
    // 7. GET AUTHENTICATED ACCOUNT
    // ==========================================

    private Customer getAuthenticatedAccount(
            String email) {

        String normalizedEmail =
                normalizeRequired(
                        email,
                        "Email"
                ).toLowerCase(Locale.ROOT);

        Customer customer =
                customerRepository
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
    // 8. GET ACTIVE CUSTOMER
    // ==========================================

    private Customer getActiveCustomer(
            String email) {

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
    // 9. GET ACTIVE ADMINISTRATOR
    // ==========================================

    private Customer getActiveAdministrator(
            String email) {

        Customer administrator =
                getAuthenticatedAccount(email);

        if (administrator.getRole() != Role.ADMIN) {

            throw new AccessDeniedException(
                    "Administrator access is required"
            );
        }

        return administrator;
    }


    // ==========================================
    // 10. GET CUSTOMER CANCELLATION BY ID
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CustomerOrderCancellationResponse
            getCustomerCancellationById(

                    String email,

                    Long cancellationId) {

        validateId(
                cancellationId,
                "cancellation ID"
        );

        Customer customer =
                getActiveCustomer(email);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByIdAndOrderCustomerId(

                                cancellationId,

                                customer.getId()
                        )
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        return orderCancellationMapper
                .toCustomerResponse(cancellation);
    }


    // ==========================================
    // 11. GET CUSTOMER CANCELLATION BY ORDER ID
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CustomerOrderCancellationResponse
            getCustomerCancellationByOrderId(

                    String email,

                    Long orderId) {

        validateId(
                orderId,
                "order ID"
        );

        Customer customer =
                getActiveCustomer(email);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByOrderIdAndOrderCustomerId(

                                orderId,

                                customer.getId()
                        )
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        "Cancellation not found for order ID: "
                                                + orderId
                                )
                        );

        return orderCancellationMapper
                .toCustomerResponse(cancellation);
    }


    // ==========================================
    // 12. GET CUSTOMER CANCELLATION BY NUMBER
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CustomerOrderCancellationResponse
            getCustomerCancellationByNumber(

                    String email,

                    String cancellationNumber) {

        Customer customer =
                getActiveCustomer(email);

        String normalizedNumber =
                normalizeRequired(

                        cancellationNumber,

                        "Cancellation number"

                ).toUpperCase(Locale.ROOT);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByCancellationNumberAndOrderCustomerId(

                                normalizedNumber,

                                customer.getId()
                        )
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        "Cancellation not found"
                                )
                        );

        return orderCancellationMapper
                .toCustomerResponse(cancellation);
    }


    // ==========================================
    // 13. GET CUSTOMER CANCELLATIONS
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PageResponse<CustomerOrderCancellationResponse>
            getCustomerCancellations(

                    String email,

                    OrderCancellationStatus status,

                    int page,

                    int size,

                    String sortBy,

                    String sortDirection) {

        Customer customer =
                getActiveCustomer(email);

        Pageable pageable =
                PaginationUtil.createPageable(

                        page,

                        size,

                        sortBy,

                        sortDirection,

                        ALLOWED_SORT_FIELDS
                );

        Page<OrderCancellation> cancellations;

        if (status == null) {

            cancellations =
                    orderCancellationRepository
                            .findByOrderCustomerId(

                                    customer.getId(),

                                    pageable
                            );

        } else {

            cancellations =
                    orderCancellationRepository
                            .findByOrderCustomerIdAndCancellationStatus(

                                    customer.getId(),

                                    status,

                                    pageable
                            );
        }

        return new PageResponse<>(

                cancellations.map(
                        orderCancellationMapper::toCustomerResponse
                )
        );
    }


    // ==========================================
    // 14. GET ADMIN CANCELLATION BY ID
    // ==========================================

    @PreAuthorize(
            "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public AdminOrderCancellationResponse
            getAdminCancellationById(

                    String email,

                    Long cancellationId) {

        validateId(
                cancellationId,
                "cancellation ID"
        );

        getActiveAdministrator(email);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findById(cancellationId)
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        return orderCancellationMapper
                .toAdminResponse(cancellation);
    }


    // ==========================================
    // 15. GET ADMIN CANCELLATION BY ORDER ID
    // ==========================================

    @PreAuthorize(
            "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public AdminOrderCancellationResponse
            getAdminCancellationByOrderId(

                    String email,

                    Long orderId) {

        validateId(
                orderId,
                "order ID"
        );

        getActiveAdministrator(email);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByOrderId(orderId)
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        "Cancellation not found for order ID: "
                                                + orderId
                                )
                        );

        return orderCancellationMapper
                .toAdminResponse(cancellation);
    }


    // ==========================================
    // 16. GET ADMIN CANCELLATION BY NUMBER
    // ==========================================

    @PreAuthorize(
            "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public AdminOrderCancellationResponse
            getAdminCancellationByNumber(

                    String email,

                    String cancellationNumber) {

        getActiveAdministrator(email);

        String normalizedNumber =
                normalizeRequired(

                        cancellationNumber,

                        "Cancellation number"

                ).toUpperCase(Locale.ROOT);

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByCancellationNumber(
                                normalizedNumber
                        )
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        "Cancellation not found"
                                )
                        );

        return orderCancellationMapper
                .toAdminResponse(cancellation);
    }


    // ==========================================
    // 17. SEARCH ADMIN CANCELLATIONS
    // ==========================================

    @PreAuthorize(
            "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public PageResponse<AdminOrderCancellationResponse>
            getAdminCancellations(

                    String email,

                    OrderCancellationStatus status,

                    CancellationRequestedBy requesterType,

                    CancellationReason reason,

                    String keyword,

                    int page,

                    int size,

                    String sortBy,

                    String sortDirection) {

        getActiveAdministrator(email);

        Pageable pageable =
                PaginationUtil.createPageable(

                        page,

                        size,

                        sortBy,

                        sortDirection,

                        ALLOWED_SORT_FIELDS
                );

        Page<OrderCancellation> cancellations =
                orderCancellationRepository
                        .searchCancellations(

                                status,

                                requesterType,

                                reason,

                                normalizeOptional(keyword),

                                pageable
                        );

        return new PageResponse<>(

                cancellations.map(
                        orderCancellationMapper::toAdminResponse
                )
        );
    }


    // ==========================================
    // 18. GET MANUAL REVIEW CANCELLATIONS
    // ==========================================

    @PreAuthorize(
            "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public PageResponse<AdminOrderCancellationResponse>
            getManualReviewCancellations(

                    String email,

                    int page,

                    int size) {

        getActiveAdministrator(email);

        Pageable pageable =
                PaginationUtil.createPageable(

                        page,

                        size,

                        "requestedAt",

                        "asc",

                        ALLOWED_SORT_FIELDS
                );

        Page<OrderCancellation> cancellations =
                orderCancellationRepository
                        .findByManualReviewRequiredTrue(
                                pageable
                        );

        return new PageResponse<>(

                cancellations.map(
                        orderCancellationMapper::toAdminResponse
                )
        );
    }

}