package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.AdminCustomerRequest;
import com.ecommerce.dto.AdminCustomerResponse;
import com.ecommerce.dto.AdminCustomerStatisticsResponse;
import com.ecommerce.dto.CustomerOrderSummaryResponse;
import com.ecommerce.dto.CustomerStatusRequest;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;

import com.ecommerce.enums.Role;
import com.ecommerce.enums.OrderStatus;

import com.ecommerce.projection.report.CustomerPurchaseStatisticsProjection;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.CustomerPurchaseRepository;
import com.ecommerce.repository.OrderRepository;

import com.ecommerce.util.PaginationUtil;

import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminCustomerService {


    private final CustomerRepository customerRepository;

    private final CustomerPurchaseRepository
            customerPurchaseRepository;

    private final OrderRepository orderRepository;


    private static final String CURRENCY = "USD";

    private static final BigDecimal ZERO_AMOUNT =
            BigDecimal.ZERO.setScale(2);


    private static final Set<String> CUSTOMER_SORT_FIELDS =
            Set.of(
                    "id",
                    "firstName",
                    "lastName",
                    "email",
                    "active",
                    "createdAt",
                    "updatedAt"
            );


    private static final Set<String> ORDER_SORT_FIELDS =
            Set.of(
                    "id",
                    "orderNumber",
                    "totalAmount",
                    "orderStatus",
                    "paymentStatus",
                    "placedAt",
                    "createdAt",
                    "updatedAt"
            );


    // ==========================================
    // 1. GET ALL CUSTOMERS
    // ==========================================

    public PageResponse<AdminCustomerResponse> getAllCustomers(

            String keyword,

            Boolean active,

            int page,

            int size,

            String sortBy,

            String sortDirection
    ) {

        String normalizedKeyword =
                normalizeKeyword(keyword);


        Pageable pageable =
                PaginationUtil.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection,
                        CUSTOMER_SORT_FIELDS
                );


        Page<Customer> customerPage =
                customerRepository.searchCustomers(
                        Role.CUSTOMER,
                        normalizedKeyword,
                        active,
                        pageable
                );


        Map<Long, CustomerPurchaseStatisticsProjection>
                statisticsMap =
                getPurchaseStatisticsMap(
                        customerPage.getContent()
                );


        Page<AdminCustomerResponse> responsePage =
                customerPage.map(customer ->
                        mapToResponse(
                                customer,
                                statisticsMap.get(
                                        customer.getId()
                                )
                        )
                );


        return new PageResponse<>(responsePage);

    }


    // ==========================================
    // 2. GET CUSTOMER BY ID
    // ==========================================

    public AdminCustomerResponse getCustomerById(
            Long customerId
    ) {

        Customer customer =
                findCustomer(customerId);


        return buildCustomerResponse(customer);

    }


    // ==========================================
    // 3. UPDATE CUSTOMER INFORMATION
    // ==========================================

    @Transactional
    public AdminCustomerResponse updateCustomer(

            Long customerId,

            AdminCustomerRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Customer update request is required"
            );

        }


        Customer customer =
                findCustomerForUpdate(customerId);


        customer.setFirstName(
                normalizeRequiredText(
                        request.getFirstName(),
                        "First name"
                )
        );


        customer.setLastName(
                normalizeRequiredText(
                        request.getLastName(),
                        "Last name"
                )
        );


        customer.setPhone(
                normalizeRequiredText(
                        request.getPhone(),
                        "Phone number"
                )
        );


        Customer updatedCustomer =
                customerRepository.saveAndFlush(customer);


        return buildCustomerResponse(updatedCustomer);

    }


    // ==========================================
    // 4. UPDATE CUSTOMER ACCOUNT STATUS
    // ==========================================

    @Transactional
    public AdminCustomerResponse updateCustomerStatus(

            Long customerId,

            CustomerStatusRequest request
    ) {

        if (request == null
                || request.getActive() == null) {

            throw new IllegalArgumentException(
                    "Account status is required"
            );

        }


        return changeCustomerStatus(
                customerId,
                request.getActive()
        );

    }


    // ==========================================
    // 5. ACTIVATE CUSTOMER
    // ==========================================

    @Transactional
    public AdminCustomerResponse activateCustomer(
            Long customerId
    ) {

        return changeCustomerStatus(
                customerId,
                true
        );

    }


    // ==========================================
    // 6. DEACTIVATE CUSTOMER
    // ==========================================

    @Transactional
    public AdminCustomerResponse deactivateCustomer(
            Long customerId
    ) {

        return changeCustomerStatus(
                customerId,
                false
        );

    }


    // ==========================================
    // 7. GET CUSTOMER ORDER HISTORY
    // ==========================================

    public PageResponse<CustomerOrderSummaryResponse>
            getCustomerOrders(

                    Long customerId,

                    OrderStatus orderStatus,

                    int page,

                    int size,

                    String sortBy,

                    String sortDirection
            ) {

        findCustomer(customerId);


        Pageable pageable =
                PaginationUtil.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection,
                        ORDER_SORT_FIELDS
                );


        Page<Order> orderPage;


        if (orderStatus == null) {

            orderPage =
                    orderRepository.findByCustomerId(
                            customerId,
                            pageable
                    );

        } else {

            orderPage =
                    orderRepository
                            .findByCustomerIdAndOrderStatus(
                                    customerId,
                                    orderStatus,
                                    pageable
                            );

        }


        Page<CustomerOrderSummaryResponse> responsePage =
                orderPage.map(this::mapToOrderSummary);


        return new PageResponse<>(responsePage);

    }


    // ==========================================
    // 8. GET CUSTOMER STATISTICS
    // ==========================================

    public AdminCustomerStatisticsResponse
            getCustomerStatistics() {

        LocalDate today = LocalDate.now();


        LocalDateTime startOfToday =
                today.atStartOfDay();


        LocalDateTime endOfToday =
                today.plusDays(1).atStartOfDay();


        LocalDateTime startOfMonth =
                today.withDayOfMonth(1)
                        .atStartOfDay();


        LocalDateTime endOfMonth =
                today.withDayOfMonth(1)
                        .plusMonths(1)
                        .atStartOfDay();


        long totalCustomers =
                customerRepository.countByRole(
                        Role.CUSTOMER
                );


        long activeCustomers =
                customerRepository.countByRoleAndActiveTrue(
                        Role.CUSTOMER
                );


        long inactiveCustomers =
                customerRepository.countByRoleAndActiveFalse(
                        Role.CUSTOMER
                );


        long newCustomersToday =
                customerRepository.countNewCustomers(
                        Role.CUSTOMER,
                        startOfToday,
                        endOfToday
                );


        long newCustomersThisMonth =
                customerRepository.countNewCustomers(
                        Role.CUSTOMER,
                        startOfMonth,
                        endOfMonth
                );


        long customersWithOrders =
                customerRepository.countCustomersWithOrders(
                        Role.CUSTOMER
                );


        long customersWithoutOrders =
                customerRepository.countCustomersWithoutOrders(
                        Role.CUSTOMER
                );


        return new AdminCustomerStatisticsResponse(

                totalCustomers,

                activeCustomers,

                inactiveCustomers,

                newCustomersToday,

                newCustomersThisMonth,

                customersWithOrders,

                customersWithoutOrders,

                LocalDateTime.now()
        );

    }


    // ==========================================
    // 9. CHANGE CUSTOMER STATUS
    // ==========================================

    private AdminCustomerResponse changeCustomerStatus(

            Long customerId,

            boolean active
    ) {

        Customer customer =
                findCustomerForUpdate(customerId);


        // Idempotent account status update
        if (customer.isActive() == active) {

            return buildCustomerResponse(customer);

        }


        customer.setActive(active);


        Customer updatedCustomer =
                customerRepository.saveAndFlush(customer);


        return buildCustomerResponse(updatedCustomer);

    }


    // ==========================================
    // 10. FIND CUSTOMER
    // ==========================================

    private Customer findCustomer(
            Long customerId
    ) {

        validateCustomerId(customerId);


        return customerRepository
                .findByIdAndRole(
                        customerId,
                        Role.CUSTOMER
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Customer not found"
                        )
                );

    }


    // ==========================================
    // 11. FIND CUSTOMER WITH WRITE LOCK
    // ==========================================

    private Customer findCustomerForUpdate(
            Long customerId
    ) {

        validateCustomerId(customerId);


        return customerRepository
                .findByIdAndRoleForUpdate(
                        customerId,
                        Role.CUSTOMER
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Customer not found"
                        )
                );

    }


    // ==========================================
    // 12. GET BATCH PURCHASE STATISTICS
    // ==========================================

    private Map<Long, CustomerPurchaseStatisticsProjection>
            getPurchaseStatisticsMap(
                    List<Customer> customers
            ) {

        if (customers == null || customers.isEmpty()) {

            return Collections.emptyMap();

        }


        List<Long> customerIds =
                customers.stream()
                        .map(Customer::getId)
                        .toList();


        List<CustomerPurchaseStatisticsProjection>
                statistics =
                customerPurchaseRepository
                        .findPurchaseStatisticsByCustomerIds(
                                customerIds,
                                CURRENCY
                        );


        return statistics.stream()
                .collect(
                        Collectors.toMap(
                                CustomerPurchaseStatisticsProjection
                                        ::getCustomerId,
                                Function.identity()
                        )
                );

    }


    // ==========================================
    // 13. BUILD SINGLE CUSTOMER RESPONSE
    // ==========================================

    private AdminCustomerResponse buildCustomerResponse(
            Customer customer
    ) {

        CustomerPurchaseStatisticsProjection statistics =
                customerPurchaseRepository
                        .findPurchaseStatisticsByCustomerId(
                                customer.getId(),
                                CURRENCY
                        )
                        .orElse(null);


        return mapToResponse(
                customer,
                statistics
        );

    }


    // ==========================================
    // 14. MAP CUSTOMER TO RESPONSE
    // ==========================================

    private AdminCustomerResponse mapToResponse(

            Customer customer,

            CustomerPurchaseStatisticsProjection statistics
    ) {

        AdminCustomerResponse response =
                new AdminCustomerResponse();


        response.setId(customer.getId());

        response.setFirstName(customer.getFirstName());

        response.setLastName(customer.getLastName());

        response.setFullName(
                customer.getFirstName()
                        + " "
                        + customer.getLastName()
        );

        response.setEmail(customer.getEmail());

        response.setPhone(customer.getPhone());

        response.setRole(customer.getRole());

        response.setActive(customer.isActive());

        response.setCurrency(CURRENCY);

        response.setCreatedAt(customer.getCreatedAt());

        response.setUpdatedAt(customer.getUpdatedAt());


        if (statistics == null) {

            response.setTotalOrders(0);

            response.setDeliveredOrders(0);

            response.setCancelledOrders(0);

            response.setTotalPaidAmount(ZERO_AMOUNT);

            response.setTotalRefundedAmount(ZERO_AMOUNT);

            response.setNetSpending(ZERO_AMOUNT);

            response.setLastOrderDate(null);

            return response;

        }


        long totalOrders =
                safeCount(statistics.getTotalOrders());


        long deliveredOrders =
                safeCount(statistics.getDeliveredOrders());


        long cancelledOrders =
                safeCount(statistics.getCancelledOrders());


        BigDecimal totalPaidAmount =
                normalizeAmount(
                        statistics.getTotalPaidAmount()
                );


        BigDecimal totalRefundedAmount =
                normalizeAmount(
                        statistics.getTotalRefundedAmount()
                );


        BigDecimal netSpending =
                totalPaidAmount.subtract(
                        totalRefundedAmount
                ).setScale(
                        2,
                        RoundingMode.HALF_UP
                );


        response.setTotalOrders(totalOrders);

        response.setDeliveredOrders(deliveredOrders);

        response.setCancelledOrders(cancelledOrders);

        response.setTotalPaidAmount(totalPaidAmount);

        response.setTotalRefundedAmount(totalRefundedAmount);

        response.setNetSpending(netSpending);

        response.setLastOrderDate(
                statistics.getLastOrderDate()
        );


        return response;

    }


    // ==========================================
    // 15. MAP ORDER TO SUMMARY RESPONSE
    // ==========================================

    private CustomerOrderSummaryResponse mapToOrderSummary(
            Order order
    ) {

        CustomerOrderSummaryResponse response =
                new CustomerOrderSummaryResponse();


        response.setOrderId(order.getId());

        response.setOrderNumber(order.getOrderNumber());

        response.setSubtotal(
                normalizeAmount(order.getSubtotal())
        );

        response.setDiscountAmount(
                normalizeAmount(order.getDiscountAmount())
        );

        response.setShippingCharge(
                normalizeAmount(order.getShippingCharge())
        );

        response.setTaxAmount(
                normalizeAmount(order.getTaxAmount())
        );

        response.setTotalAmount(
                normalizeAmount(order.getTotalAmount())
        );

        response.setCurrency(order.getCurrency());

        response.setOrderStatus(order.getOrderStatus());

        response.setPaymentStatus(order.getPaymentStatus());

        response.setPaymentMethod(order.getPaymentMethod());

        response.setPlacedAt(order.getPlacedAt());

        response.setDeliveredAt(order.getDeliveredAt());

        response.setCancelledAt(order.getCancelledAt());

        response.setCreatedAt(order.getCreatedAt());


        return response;

    }


    // ==========================================
    // 16. VALIDATE CUSTOMER ID
    // ==========================================

    private void validateCustomerId(
            Long customerId
    ) {

        if (customerId == null || customerId <= 0) {

            throw new IllegalArgumentException(
                    "Customer ID must be greater than zero"
            );

        }

    }


    // ==========================================
    // 17. NORMALIZE SEARCH KEYWORD
    // ==========================================

    private String normalizeKeyword(
            String keyword
    ) {

        if (keyword == null || keyword.isBlank()) {

            return null;

        }


        String normalizedKeyword = keyword.trim();


        if (normalizedKeyword.length() > 200) {

            throw new IllegalArgumentException(
                    "Search keyword cannot exceed 200 characters"
            );

        }


        return normalizedKeyword;

    }


    // ==========================================
    // 18. NORMALIZE REQUIRED TEXT
    // ==========================================

    private String normalizeRequiredText(

            String value,

            String fieldName
    ) {

        if (value == null || value.isBlank()) {

            throw new IllegalArgumentException(
                    fieldName + " is required"
            );

        }


        return value.trim();

    }


    // ==========================================
    // 19. NORMALIZE MONETARY AMOUNT
    // ==========================================

    private BigDecimal normalizeAmount(
            BigDecimal amount
    ) {

        if (amount == null) {

            return ZERO_AMOUNT;

        }


        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );

    }


    // ==========================================
    // 20. HANDLE NULL COUNTS
    // ==========================================

    private long safeCount(
            Long count
    ) {

        return count == null ? 0L : count;

    }

}