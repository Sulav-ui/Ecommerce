package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;

import lombok.RequiredArgsConstructor;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.report.*;

import com.ecommerce.enums.*;
import com.ecommerce.projection.report.*;
import com.ecommerce.repository.report.*;

import com.ecommerce.util.ReportDateRangeUtil;
import com.ecommerce.util.ReportDateRangeUtil.DateRange;
import com.ecommerce.util.ReportValidationUtil;

import com.ecommerce.repository.report.SalesReportRepository;


@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportService {

    private static final String CURRENCY = "USD";

    private static final BigDecimal ZERO =
            BigDecimal.ZERO.setScale(2);

    private static final BigDecimal HUNDRED =
            BigDecimal.valueOf(100);

    private final SalesReportRepository salesReportRepository;

    private final OrderReportRepository orderReportRepository;

    private final ProductReportRepository productReportRepository;

    private final CustomerReportRepository customerReportRepository;

    private final PaymentReportRepository paymentReportRepository;

    private final CouponReportRepository couponReportRepository;

    private final EntityManager entityManager;


    // ==========================================
    // 1. ADMIN DASHBOARD
    // ==========================================

    public DashboardResponse getDashboard() {

        DateRange today =
                ReportDateRangeUtil.getTodayRange();

        DateRange month =
                ReportDateRangeUtil.getCurrentMonthRange();

        CustomerStatisticsProjection customers =
                customerReportRepository.getCustomerStatistics(
                        today.startDateTime(),
                        today.endDateTime()
                );

        ProductStatisticsProjection products =
                productReportRepository.getProductStatistics();

        InventoryStatisticsProjection inventory =
                productReportRepository.getInventoryStatistics();

        SalesReportProjection sales =
                salesReportRepository.getAllTimeSalesSummary(
                        CURRENCY
                );

        RefundSummaryProjection refunds =
                salesReportRepository.getAllTimeRefundSummary(
                        CURRENCY
                );

        SalesReportProjection todaySales =
                salesReportRepository.getSalesSummary(
                        today.startDateTime(),
                        today.endDateTime(),
                        CURRENCY
                );

        SalesReportProjection monthlySales =
                salesReportRepository.getSalesSummary(
                        month.startDateTime(),
                        month.endDateTime(),
                        CURRENCY
                );

        Map<OrderStatus, Long> orderCounts =
                getOrderCounts(
                        orderReportRepository
                                .getAllTimeOrderStatusReport()
                );

        BigDecimal grossSales =
                money(sales.getGrossSales());

        BigDecimal totalRefunds =
                money(refunds.getTotalRefunds());

        DashboardResponse response =
                new DashboardResponse();

        response.setTotalCustomers(
                number(customers.getTotalCustomers())
        );

        response.setActiveCustomers(
                number(customers.getActiveCustomers())
        );

        response.setInactiveCustomers(
                number(customers.getInactiveCustomers())
        );

        response.setNewCustomersToday(
                number(customers.getNewCustomers())
        );

        response.setTotalProducts(
                number(products.getTotalProducts())
        );

        response.setActiveProducts(
                number(products.getActiveProducts())
        );

        response.setInactiveProducts(
                number(products.getInactiveProducts())
        );

        response.setDeletedProducts(
                number(products.getDeletedProducts())
        );

        response.setTotalCategories(
                productReportRepository.countAllCategories()
        );

        response.setLowStockProducts(
                number(inventory.getLowStockProducts())
        );

        response.setOutOfStockProducts(
                number(inventory.getOutOfStockProducts())
        );

        response.setTotalStockQuantity(
                number(inventory.getTotalStockQuantity())
        );

        response.setReservedStockQuantity(
                number(inventory.getReservedStockQuantity())
        );

        response.setAvailableStockQuantity(
                number(inventory.getAvailableStockQuantity())
        );

        response.setTotalOrders(
                sumCounts(orderCounts)
        );

        response.setPendingPaymentOrders(
                count(orderCounts, OrderStatus.PENDING_PAYMENT)
        );

        response.setPendingOrders(
                getPendingOrderCount(orderCounts)
        );

        response.setShippedOrders(
                count(orderCounts, OrderStatus.SHIPPED)
                + count(
                        orderCounts,
                        OrderStatus.OUT_FOR_DELIVERY
                )
        );

        response.setDeliveredOrders(
                count(orderCounts, OrderStatus.DELIVERED)
        );

        response.setCancelledOrders(
                count(orderCounts, OrderStatus.CANCELLED)
        );

        response.setOrdersToday(
                orderReportRepository.countOrdersByDateRange(
                        today.startDateTime(),
                        today.endDateTime()
                )
        );

        response.setGrossSales(grossSales);

        response.setTotalRefunds(totalRefunds);

        response.setNetCollections(
                money(grossSales.subtract(totalRefunds))
        );

        response.setTodaySales(
                money(todaySales.getGrossSales())
        );

        response.setMonthlySales(
                money(monthlySales.getGrossSales())
        );

        response.setAverageOrderValue(
                average(
                        grossSales,
                        number(sales.getPaidOrders())
                )
        );

        response.setActiveCoupons(
                couponReportRepository.countActiveCoupons()
        );

        response.setPendingReviews(
                countPendingReviews()
        );

        response.setCurrency(CURRENCY);

        response.setGeneratedAt(LocalDateTime.now());

        return response;
    }


    // ==========================================
    // 2. SALES REPORT
    // ==========================================

    public List<SalesReportResponse> getSalesReport(

            LocalDate startDate,

            LocalDate endDate,

            ReportPeriod reportPeriod

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        ReportPeriod period =
                ReportDateRangeUtil.resolveReportPeriod(
                        reportPeriod
                );

        return buildSalesBreakdown(range, period);
    }


    // ==========================================
    // 3. SALES SUMMARY
    // ==========================================

    public SalesSummaryResponse getSalesSummary(

            LocalDate startDate,

            LocalDate endDate,

            ReportPeriod reportPeriod

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        ReportPeriod period =
                ReportDateRangeUtil.resolveReportPeriod(
                        reportPeriod
                );

        List<SalesReportResponse> breakdown =
                buildSalesBreakdown(range, period);

        SalesAccumulator total =
                new SalesAccumulator();

        for (SalesReportResponse row : breakdown) {

            total.add(row);
        }

        SalesSummaryResponse response =
                new SalesSummaryResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setReportPeriod(period);

        response.setTotalPaidOrders(total.paidOrders);

        response.setTotalItemsSold(total.totalItemsSold);

        response.setTotalSuccessfulPayments(
                total.successfulPayments
        );

        response.setTotalSuccessfulRefunds(
                total.successfulRefunds
        );

        response.setGrossSales(money(total.grossSales));

        response.setTotalDiscounts(
                money(total.totalDiscounts)
        );

        response.setTotalShippingCharges(
                money(total.totalShippingCharges)
        );

        response.setTotalTax(money(total.totalTax));

        response.setTotalRefunds(
                money(total.totalRefunds)
        );

        response.setNetCollections(
                money(
                        total.grossSales.subtract(
                                total.totalRefunds
                        )
                )
        );

        response.setAverageOrderValue(
                average(
                        total.grossSales,
                        total.paidOrders
                )
        );

        response.setCurrency(CURRENCY);

        response.setSalesBreakdown(breakdown);

        return response;
    }


    // ==========================================
    // 4. BUILD SALES PERIOD BREAKDOWN
    // ==========================================

    private List<SalesReportResponse> buildSalesBreakdown(

            DateRange range,

            ReportPeriod period

    ) {

        List<SalesReportProjection> dailySales =
                salesReportRepository.getDailySalesReport(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        List<RefundSummaryProjection> dailyRefunds =
                salesReportRepository.getDailyRefundReport(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        Map<LocalDate, SalesAccumulator> grouped =
                new HashMap<>();

        for (SalesReportProjection sale : dailySales) {

            LocalDate key =
                    ReportDateRangeUtil.getPeriodStart(
                            sale.getSalesDate(),
                            period
                    );

            grouped.computeIfAbsent(
                    key,
                    ignored -> new SalesAccumulator()
            ).add(sale);
        }

        for (RefundSummaryProjection refund : dailyRefunds) {

            LocalDate key =
                    ReportDateRangeUtil.getPeriodStart(
                            refund.getRefundDate(),
                            period
                    );

            grouped.computeIfAbsent(
                    key,
                    ignored -> new SalesAccumulator()
            ).add(refund);
        }

        List<SalesReportResponse> responses =
                new ArrayList<>();

        LocalDate cursor =
                ReportDateRangeUtil.getPeriodStart(
                        range.startDate(),
                        period
                );

        while (!cursor.isAfter(range.endDate())) {

            SalesAccumulator totals =
                    grouped.getOrDefault(
                            cursor,
                            new SalesAccumulator()
                    );

            LocalDate periodEnd =
                    ReportDateRangeUtil.getPeriodEnd(
                            cursor,
                            period
                    );

            SalesReportResponse response =
                    new SalesReportResponse();

            response.setReportPeriod(period);

            response.setPeriodLabel(
                    ReportDateRangeUtil.getPeriodLabel(
                            cursor,
                            period
                    )
            );

            response.setPeriodStart(
                    ReportDateRangeUtil.getEffectivePeriodStart(
                            cursor,
                            range.startDate()
                    )
            );

            response.setPeriodEnd(
                    ReportDateRangeUtil.getEffectivePeriodEnd(
                            periodEnd,
                            range.endDate()
                    )
            );

            response.setPaidOrders(totals.paidOrders);

            response.setTotalItemsSold(
                    totals.totalItemsSold
            );

            response.setSuccessfulPayments(
                    totals.successfulPayments
            );

            response.setSuccessfulRefunds(
                    totals.successfulRefunds
            );

            response.setGrossSales(
                    money(totals.grossSales)
            );

            response.setTotalDiscounts(
                    money(totals.totalDiscounts)
            );

            response.setTotalShippingCharges(
                    money(totals.totalShippingCharges)
            );

            response.setTotalTax(
                    money(totals.totalTax)
            );

            response.setTotalRefunds(
                    money(totals.totalRefunds)
            );

            response.setNetCollections(
                    money(
                            totals.grossSales.subtract(
                                    totals.totalRefunds
                            )
                    )
            );

            response.setAverageOrderValue(
                    average(
                            totals.grossSales,
                            totals.paidOrders
                    )
            );

            response.setCurrency(CURRENCY);

            responses.add(response);

            cursor =
                    ReportDateRangeUtil.getNextPeriodStart(
                            cursor,
                            period
                    );
        }

        return responses;
    }


    // ==========================================
    // 5. ORDER REPORT
    // ==========================================

    public OrderReportResponse getOrderReport(

            LocalDate startDate,

            LocalDate endDate

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        List<OrderStatusProjection> rows =
                orderReportRepository.getOrderStatusReport(
                        range.startDateTime(),
                        range.endDateTime()
                );

        Map<OrderStatus, Long> counts =
                getOrderCounts(rows);

        long totalOrders = sumCounts(counts);

        long deliveredOrders =
                count(counts, OrderStatus.DELIVERED);

        long cancelledOrders =
                count(counts, OrderStatus.CANCELLED);

        long paidOrders =
                orderReportRepository.countPaidOrders(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        long refundedOrders =
                orderReportRepository.countRefundedOrders(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        long placedOrdersInCohort =
                countPlacedOrdersInCohort(range);

        BigDecimal totalOrderAmount =
                orderReportRepository.getTotalOrderAmount(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        BigDecimal totalPaidAmount =
                orderReportRepository.getTotalPaidOrderAmount(
                        range.startDateTime(),
                        range.endDateTime(),
                        CURRENCY
                );

        OrderReportResponse response =
                new OrderReportResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setTotalOrders(totalOrders);

        response.setPendingPaymentOrders(
                count(counts, OrderStatus.PENDING_PAYMENT)
        );

        response.setPlacedOrders(
                count(counts, OrderStatus.PLACED)
        );

        response.setConfirmedOrders(
                count(counts, OrderStatus.CONFIRMED)
        );

        response.setProcessingOrders(
                count(counts, OrderStatus.PROCESSING)
        );

        response.setPendingOrders(
                getPendingOrderCount(counts)
        );

        response.setShippedOrders(
                count(counts, OrderStatus.SHIPPED)
        );

        response.setOutForDeliveryOrders(
                count(counts, OrderStatus.OUT_FOR_DELIVERY)
        );

        response.setDeliveredOrders(deliveredOrders);

        response.setCancelledOrders(cancelledOrders);

        response.setPaidOrders(paidOrders);

        response.setRefundedOrders(refundedOrders);

        response.setTotalOrderAmount(
                money(totalOrderAmount)
        );

        response.setAveragePaidOrderValue(
                average(totalPaidAmount, paidOrders)
        );

        response.setDeliveryRate(
                percentage(
                        deliveredOrders,
                        placedOrdersInCohort
                )
        );

        response.setCancellationRate(
                percentage(
                        cancelledOrders,
                        totalOrders
                )
        );

        response.setCurrency(CURRENCY);

        response.setStatusBreakdown(
                buildOrderStatusBreakdown(rows)
        );

        return response;
    }


    // ==========================================
    // 6. ORDER STATUS REPORT
    // ==========================================

    public List<OrderStatusReportResponse>
            getOrderStatusReport(

                    LocalDate startDate,

                    LocalDate endDate

            ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        return buildOrderStatusBreakdown(

                orderReportRepository.getOrderStatusReport(
                        range.startDateTime(),
                        range.endDateTime()
                )
        );
    }


    // ==========================================
    // 7. BUILD ORDER STATUS BREAKDOWN
    // ==========================================

    private List<OrderStatusReportResponse>
            buildOrderStatusBreakdown(

                    List<OrderStatusProjection> rows

            ) {

        Map<OrderStatus, OrderStatusProjection> grouped =
                new EnumMap<>(OrderStatus.class);

        long totalOrders = 0;

        for (OrderStatusProjection row : rows) {

            grouped.put(row.getOrderStatus(), row);

            totalOrders += number(row.getOrderCount());
        }

        List<OrderStatusReportResponse> result =
                new ArrayList<>();

        for (OrderStatus status : OrderStatus.values()) {

            OrderStatusProjection row =
                    grouped.get(status);

            long orderCount = row == null

                    ? 0

                    : number(row.getOrderCount());

            BigDecimal amount = row == null

                    ? ZERO

                    : money(row.getTotalOrderAmount());

            result.add(

                    new OrderStatusReportResponse(

                            status,

                            orderCount,

                            amount,

                            percentage(
                                    orderCount,
                                    totalOrders
                            )
                    )
            );
        }

        return result;
    }


    // ==========================================
    // 8. PRODUCT STATISTICS REPORT
    // ==========================================

    public ProductReportResponse getProductReport() {

        ProductStatisticsProjection products =
                productReportRepository.getProductStatistics();

        InventoryStatisticsProjection inventory =
                productReportRepository.getInventoryStatistics();

        ProductReportResponse response =
                new ProductReportResponse();

        response.setTotalProducts(
                number(products.getTotalProducts())
        );

        response.setActiveProducts(
                number(products.getActiveProducts())
        );

        response.setInactiveProducts(
                number(products.getInactiveProducts())
        );

        response.setDeletedProducts(
                number(products.getDeletedProducts())
        );

        response.setTotalCategories(
                productReportRepository.countAllCategories()
        );

        response.setActiveCategories(
                productReportRepository.countActiveCategories()
        );

        response.setInactiveCategories(
                productReportRepository.countInactiveCategories()
        );

        response.setDeletedCategories(
                productReportRepository.countDeletedCategories()
        );

        response.setProductsWithInventory(
                number(products.getProductsWithInventory())
        );

        response.setProductsWithoutInventory(
                number(products.getProductsWithoutInventory())
        );

        response.setInStockProducts(
                number(inventory.getInStockProducts())
        );

        response.setLowStockProducts(
                number(inventory.getLowStockProducts())
        );

        response.setOutOfStockProducts(
                number(inventory.getOutOfStockProducts())
        );

        response.setAverageProductPrice(
                money(products.getAverageProductPrice())
        );

        response.setMinimumProductPrice(
                money(products.getMinimumProductPrice())
        );

        response.setMaximumProductPrice(
                money(products.getMaximumProductPrice())
        );

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 9. BEST-SELLING PRODUCTS
    // ==========================================

    public PageResponse<BestSellingProductResponse>
            getBestSellingProducts(

                    LocalDate startDate,

                    LocalDate endDate,

                    int page,

                    int size

            ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        Pageable pageable =
                ReportValidationUtil.createPageable(
                        page,
                        size
                );

        return new PageResponse<>(

                productReportRepository.getBestSellingProducts(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY,

                        pageable

                ).map(this::mapBestSellingProduct)
        );
    }


    // ==========================================
    // 10. ALL-TIME BEST-SELLING PRODUCTS
    // ==========================================

    public PageResponse<BestSellingProductResponse>
            getAllTimeBestSellingProducts(

                    int page,

                    int size

            ) {

        Pageable pageable =
                ReportValidationUtil.createPageable(
                        page,
                        size
                );

        return new PageResponse<>(

                productReportRepository
                        .getAllTimeBestSellingProducts(

                                CURRENCY,

                                pageable

                        ).map(this::mapBestSellingProduct)
        );
    }


    // ==========================================
    // 11. MAP BEST-SELLING PRODUCT
    // ==========================================

    private BestSellingProductResponse mapBestSellingProduct(

            BestSellingProductProjection row

    ) {

        BestSellingProductResponse response =
                new BestSellingProductResponse();

        response.setProductId(row.getProductId());

        response.setProductName(row.getProductName());

        response.setSku(row.getSku());

        response.setImageUrl(row.getImageUrl());

        response.setTotalQuantitySold(
                number(row.getTotalQuantitySold())
        );

        response.setTotalOrders(
                number(row.getTotalOrders())
        );

        response.setGrossItemSales(
                money(row.getGrossItemSales())
        );

        response.setAverageSellingPrice(
                average(
                        row.getGrossItemSales(),
                        number(row.getTotalQuantitySold())
                )
        );

        response.setActive(
                Boolean.TRUE.equals(row.getActive())
        );

        response.setDeleted(
                Boolean.TRUE.equals(row.getDeleted())
        );

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 12. INVENTORY REPORT
    // ==========================================

    public PageResponse<InventoryReportResponse>
            getInventoryReport(

                    String stockStatus,

                    Long categoryId,

                    Boolean active,

                    boolean includeDeleted,

                    int page,

                    int size

            ) {

        String normalizedStatus =
                ReportValidationUtil.normalizeStockStatus(
                        stockStatus
                );

        ReportValidationUtil.validateOptionalId(
                categoryId,
                "Category ID"
        );

        Pageable pageable =
                ReportValidationUtil.createPageable(
                        page,
                        size
                );

        return new PageResponse<>(

                productReportRepository.getInventoryReport(

                        normalizedStatus,

                        categoryId,

                        active,

                        includeDeleted,

                        pageable

                ).map(this::mapInventoryReport)
        );
    }


    // ==========================================
    // 13. MAP INVENTORY REPORT
    // ==========================================

    private InventoryReportResponse mapInventoryReport(

            InventoryReportProjection row

    ) {

        InventoryReportResponse response =
                new InventoryReportResponse();

        response.setInventoryId(row.getInventoryId());

        response.setProductId(row.getProductId());

        response.setProductName(row.getProductName());

        response.setSku(row.getSku());

        response.setCategoryName(row.getCategoryName());

        response.setTotalQuantity(
                integer(row.getTotalQuantity())
        );

        response.setReservedQuantity(
                integer(row.getReservedQuantity())
        );

        response.setAvailableQuantity(
                integer(row.getAvailableQuantity())
        );

        response.setLowStockThreshold(
                integer(row.getLowStockThreshold())
        );

        response.setStockStatus(row.getStockStatus());

        response.setUnitSellingPrice(
                money(row.getUnitSellingPrice())
        );

        response.setTotalStockRetailValue(
                money(row.getTotalStockRetailValue())
        );

        response.setAvailableStockRetailValue(
                money(row.getAvailableStockRetailValue())
        );

        response.setProductActive(
                Boolean.TRUE.equals(row.getProductActive())
        );

        response.setProductDeleted(
                Boolean.TRUE.equals(row.getProductDeleted())
        );

        response.setCurrency(CURRENCY);

        response.setUpdatedAt(row.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 14. CUSTOMER REPORT
    // ==========================================

    public CustomerReportResponse getCustomerReport(

            LocalDate startDate,

            LocalDate endDate

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        CustomerStatisticsProjection customers =
                customerReportRepository.getCustomerStatistics(
                        range.startDateTime(),
                        range.endDateTime()
                );

        CustomerPurchaseProjection purchases =
                customerReportRepository
                        .getCustomerPurchaseStatistics(

                                range.startDateTime(),

                                range.endDateTime(),

                                CURRENCY
                        );

        long purchasingCustomers =
                number(purchases.getPurchasingCustomers());

        long repeatCustomers =
                number(purchases.getRepeatCustomers());

        BigDecimal totalSpending =
                money(purchases.getTotalCustomerSpending());

        CustomerReportResponse response =
                new CustomerReportResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setTotalCustomers(
                number(customers.getTotalCustomers())
        );

        response.setActiveCustomers(
                number(customers.getActiveCustomers())
        );

        response.setInactiveCustomers(
                number(customers.getInactiveCustomers())
        );

        response.setNewCustomers(
                number(customers.getNewCustomers())
        );

        response.setPurchasingCustomers(
                purchasingCustomers
        );

        response.setRepeatCustomers(repeatCustomers);

        response.setRepeatCustomerRate(
                percentage(
                        repeatCustomers,
                        purchasingCustomers
                )
        );

        response.setAverageCustomerOrderValue(
                average(
                        totalSpending,
                        number(purchases.getTotalPaidOrders())
                )
        );

        response.setTotalCustomerSpending(totalSpending);

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 15. TOP CUSTOMERS
    // ==========================================

    public PageResponse<TopCustomerResponse> getTopCustomers(

            LocalDate startDate,

            LocalDate endDate,

            int page,

            int size

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        Pageable pageable =
                ReportValidationUtil.createPageable(
                        page,
                        size
                );

        return new PageResponse<>(

                customerReportRepository.getTopCustomers(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY,

                        pageable

                ).map(this::mapTopCustomer)
        );
    }


    // ==========================================
    // 16. ALL-TIME TOP CUSTOMERS
    // ==========================================

    public PageResponse<TopCustomerResponse>
            getAllTimeTopCustomers(

                    int page,

                    int size

            ) {

        Pageable pageable =
                ReportValidationUtil.createPageable(
                        page,
                        size
                );

        return new PageResponse<>(

                customerReportRepository
                        .getAllTimeTopCustomers(

                                CURRENCY,

                                pageable

                        ).map(this::mapTopCustomer)
        );
    }


    // ==========================================
    // 17. MAP TOP CUSTOMER
    // ==========================================

    private TopCustomerResponse mapTopCustomer(

            TopCustomerProjection row

    ) {

        BigDecimal paidAmount =
                money(row.getTotalPaidAmount());

        BigDecimal refundedAmount =
                money(row.getTotalRefundedAmount());

        long paidOrders =
                number(row.getTotalPaidOrders());

        TopCustomerResponse response =
                new TopCustomerResponse();

        response.setCustomerId(row.getCustomerId());

        response.setFirstName(row.getFirstName());

        response.setLastName(row.getLastName());

        response.setEmail(row.getEmail());

        response.setActive(
                Boolean.TRUE.equals(row.getActive())
        );

        response.setTotalPaidOrders(paidOrders);

        response.setDeliveredOrders(
                number(row.getDeliveredOrders())
        );

        response.setTotalItemsPurchased(
                number(row.getTotalItemsPurchased())
        );

        response.setTotalPaidAmount(paidAmount);

        response.setTotalRefundedAmount(refundedAmount);

        response.setNetSpending(
                money(
                        paidAmount.subtract(refundedAmount)
                )
        );

        response.setAverageOrderValue(
                average(paidAmount, paidOrders)
        );

        response.setFirstOrderDate(row.getFirstOrderDate());

        response.setLastOrderDate(row.getLastOrderDate());

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 18. PAYMENT REPORT
    // ==========================================

    public PaymentReportResponse getPaymentReport(

            LocalDate startDate,

            LocalDate endDate

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        List<PaymentStatusProjection> paymentRows =
                paymentReportRepository.getPaymentStatusReport(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY
                );

        List<PaymentTransactionProjection> transactionRows =
                paymentReportRepository
                        .getPaymentTransactionReport(

                                range.startDateTime(),

                                range.endDateTime(),

                                CURRENCY
                        );

        Map<PaymentStatus, Long> payments =
                new EnumMap<>(PaymentStatus.class);

        for (PaymentStatusProjection row : paymentRows) {

            payments.put(
                    row.getPaymentStatus(),
                    number(row.getPaymentCount())
            );
        }

        Map<PaymentTransactionStatus, Long> transactions =
                new EnumMap<>(PaymentTransactionStatus.class);

        for (PaymentTransactionProjection row
                : transactionRows) {

            transactions.put(

                    row.getTransactionStatus(),

                    number(row.getTransactionCount())
            );
        }

        long successfulTransactions =
                count(
                        transactions,
                        PaymentTransactionStatus.SUCCESS
                );

        long failedTransactions =
                count(
                        transactions,
                        PaymentTransactionStatus.FAILED
                );

        long cancelledTransactions =
                count(
                        transactions,
                        PaymentTransactionStatus.CANCELLED
                );

        long terminalTransactions =
                successfulTransactions
                + failedTransactions
                + cancelledTransactions;

        BigDecimal paidAmount =
                money(
                        paymentReportRepository.getTotalPaidAmount(

                                range.startDateTime(),

                                range.endDateTime(),

                                CURRENCY
                        )
                );

        BigDecimal refundedAmount =
                money(
                        paymentReportRepository
                                .getTotalSuccessfulRefundAmount(

                                        range.startDateTime(),

                                        range.endDateTime(),

                                        CURRENCY
                                )
                );

        long collectedPayments =
                paymentReportRepository.countCollectedPayments(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY
                );

        PaymentReportResponse response =
                new PaymentReportResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setTotalPayments(sumCounts(payments));

        response.setInitiatedPayments(
                count(payments, PaymentStatus.INITIATED)
        );

        response.setSuccessfulPayments(
                count(payments, PaymentStatus.SUCCESS)
        );

        response.setFailedPayments(
                count(payments, PaymentStatus.FAILED)
        );

        response.setCancelledPayments(
                count(payments, PaymentStatus.CANCELLED)
        );

        response.setFullyRefundedPayments(
                count(payments, PaymentStatus.REFUNDED)
        );

        response.setTotalTransactions(
                sumCounts(transactions)
        );

        response.setSuccessfulTransactions(
                successfulTransactions
        );

        response.setFailedTransactions(
                failedTransactions
        );

        response.setCancelledTransactions(
                cancelledTransactions
        );

        response.setProcessingTransactions(
                count(
                        transactions,
                        PaymentTransactionStatus.PROCESSING
                )
        );

        response.setRequiresActionTransactions(
                count(
                        transactions,
                        PaymentTransactionStatus.REQUIRES_ACTION
                )
        );

        response.setTotalPaidAmount(paidAmount);

        response.setTotalRefundedAmount(refundedAmount);

        response.setNetCollections(
                money(
                        paidAmount.subtract(refundedAmount)
                )
        );

        response.setAveragePaymentAmount(
                average(
                        paidAmount,
                        collectedPayments
                )
        );

        response.setPaymentSuccessRate(
                percentage(
                        successfulTransactions,
                        terminalTransactions
                )
        );

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 19. REFUND REPORT
    // ==========================================

    public RefundReportResponse getRefundReport(

            LocalDate startDate,

            LocalDate endDate

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        List<RefundStatusProjection> rows =
                paymentReportRepository.getRefundStatusReport(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY
                );

        Map<RefundStatus, Long> counts =
                new EnumMap<>(RefundStatus.class);

        Map<RefundStatus, BigDecimal> amounts =
                new EnumMap<>(RefundStatus.class);

        BigDecimal totalRequestedAmount = ZERO;

        for (RefundStatusProjection row : rows) {

            counts.put(

                    row.getRefundStatus(),

                    number(row.getRefundCount())
            );

            BigDecimal amount =
                    money(row.getTotalRefundAmount());

            amounts.put(row.getRefundStatus(), amount);

            totalRequestedAmount =
                    totalRequestedAmount.add(amount);
        }

        long successfulRefunds =
                count(counts, RefundStatus.SUCCESS);

        long failedRefunds =
                count(counts, RefundStatus.FAILED);

        long cancelledRefunds =
                count(counts, RefundStatus.CANCELLED);

        long terminalRefunds =
                successfulRefunds
                + failedRefunds
                + cancelledRefunds;

        BigDecimal successfulAmount =
                amounts.getOrDefault(
                        RefundStatus.SUCCESS,
                        ZERO
                );

        BigDecimal pendingAmount =
                amounts.getOrDefault(
                        RefundStatus.PENDING,
                        ZERO
                ).add(

                        amounts.getOrDefault(
                                RefundStatus.INITIATED,
                                ZERO
                        )
                );

        RefundReportResponse response =
                new RefundReportResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setTotalRefundRequests(
                sumCounts(counts)
        );

        response.setInitiatedRefunds(
                count(counts, RefundStatus.INITIATED)
        );

        response.setPendingRefunds(
                count(counts, RefundStatus.PENDING)
        );

        response.setSuccessfulRefunds(successfulRefunds);

        response.setFailedRefunds(failedRefunds);

        response.setCancelledRefunds(cancelledRefunds);

        response.setFullyRefundedPayments(

                paymentReportRepository.countFullyRefundedPayments(

                        range.startDateTime(),

                        range.endDateTime(),

                        CURRENCY
                )
        );

        response.setPartiallyRefundedPayments(

                paymentReportRepository
                        .countPartiallyRefundedPayments(

                                range.startDateTime(),

                                range.endDateTime(),

                                CURRENCY
                        )
        );

        response.setTotalRequestedAmount(
                money(totalRequestedAmount)
        );

        response.setTotalSuccessfulRefundAmount(
                money(successfulAmount)
        );

        response.setTotalPendingRefundAmount(
                money(pendingAmount)
        );

        response.setTotalFailedRefundAmount(
                money(
                        amounts.getOrDefault(
                                RefundStatus.FAILED,
                                ZERO
                        )
                )
        );

        response.setAverageRefundAmount(
                average(
                        successfulAmount,
                        successfulRefunds
                )
        );

        response.setRefundSuccessRate(
                percentage(
                        successfulRefunds,
                        terminalRefunds
                )
        );

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 20. COUPON REPORT
    // ==========================================

    public CouponReportResponse getCouponReport(

            LocalDate startDate,

            LocalDate endDate

    ) {

        DateRange range =
                ReportDateRangeUtil.resolveDateRange(
                        startDate,
                        endDate
                );

        CouponStatisticsProjection coupons =
                couponReportRepository.getCouponStatistics(
                        LocalDateTime.now()
                );

        List<CouponUsageProjection> rows =
                couponReportRepository.getCouponUsageReport(

                        range.startDateTime(),

                        range.endDateTime()
                );

        Map<CouponUsageStatus, Long> counts =
                new EnumMap<>(CouponUsageStatus.class);

        for (CouponUsageProjection row : rows) {

            counts.put(

                    row.getUsageStatus(),

                    number(row.getUsageCount())
            );
        }

        long totalUsages = sumCounts(counts);

        long redeemedUsages =
                count(counts, CouponUsageStatus.REDEEMED);

        long redemptionEvents =
                couponReportRepository.countRedeemedCoupons(

                        range.startDateTime(),

                        range.endDateTime()
                );

        BigDecimal redeemedDiscount =
                money(
                        couponReportRepository
                                .getTotalRedeemedDiscount(

                                        range.startDateTime(),

                                        range.endDateTime()
                                )
                );

        BigDecimal reservedDiscount =
                money(
                        couponReportRepository
                                .getTotalReservedDiscount(

                                        range.startDateTime(),

                                        range.endDateTime()
                                )
                );

        CouponReportResponse response =
                new CouponReportResponse();

        response.setStartDate(range.startDate());

        response.setEndDate(range.endDate());

        response.setTotalCoupons(
                number(coupons.getTotalCoupons())
        );

        response.setActiveCoupons(
                number(coupons.getActiveCoupons())
        );

        response.setInactiveCoupons(
                number(coupons.getInactiveCoupons())
        );

        response.setAvailableCoupons(
                number(coupons.getAvailableCoupons())
        );

        response.setExpiredCoupons(
                number(coupons.getExpiredCoupons())
        );

        response.setUpcomingCoupons(
                number(coupons.getUpcomingCoupons())
        );

        response.setDeletedCoupons(
                number(coupons.getDeletedCoupons())
        );

        response.setTotalCouponUsages(totalUsages);

        response.setReservedUsages(
                count(counts, CouponUsageStatus.RESERVED)
        );

        response.setRedeemedUsages(redeemedUsages);

        response.setReleasedUsages(
                count(counts, CouponUsageStatus.RELEASED)
        );

        response.setUniqueCustomers(

                couponReportRepository.countUniqueCouponCustomers(

                        range.startDateTime(),

                        range.endDateTime()
                )
        );

        response.setOrdersWithCoupons(

                couponReportRepository.countOrdersWithCoupons(

                        range.startDateTime(),

                        range.endDateTime()
                )
        );

        response.setTotalRedeemedDiscount(
                redeemedDiscount
        );

        response.setTotalReservedDiscount(
                reservedDiscount
        );

        response.setAverageRedeemedDiscount(
                average(
                        redeemedDiscount,
                        redemptionEvents
                )
        );

        response.setCouponRedemptionRate(
                percentage(
                        redeemedUsages,
                        totalUsages
                )
        );

        response.setCurrency(CURRENCY);

        return response;
    }


    // ==========================================
    // 21. GET ORDER STATUS COUNTS
    // ==========================================

    private Map<OrderStatus, Long> getOrderCounts(

            List<OrderStatusProjection> rows

    ) {

        Map<OrderStatus, Long> counts =
                new EnumMap<>(OrderStatus.class);

        for (OrderStatusProjection row : rows) {

            counts.put(

                    row.getOrderStatus(),

                    number(row.getOrderCount())
            );
        }

        return counts;
    }


    // ==========================================
    // 22. GET PENDING ORDER COUNT
    // ==========================================

    private long getPendingOrderCount(

            Map<OrderStatus, Long> counts

    ) {

        return count(counts, OrderStatus.PLACED)

                + count(counts, OrderStatus.CONFIRMED)

                + count(counts, OrderStatus.PROCESSING);
    }


    // ==========================================
    // 23. COUNT PLACED ORDERS IN CHECKOUT COHORT
    // ==========================================

    private long countPlacedOrdersInCohort(

            DateRange range

    ) {

        return entityManager.createQuery("""

                SELECT COUNT(o.id)

                FROM Order o

                WHERE o.createdAt >= :startDate

                    AND o.createdAt < :endDate

                    AND o.placedAt IS NOT NULL

                """, Long.class)

                .setParameter(
                        "startDate",
                        range.startDateTime()
                )

                .setParameter(
                        "endDate",
                        range.endDateTime()
                )

                .getSingleResult();
    }


    // ==========================================
    // 24. COUNT PENDING REVIEWS
    // ==========================================

    private long countPendingReviews() {

        return entityManager.createQuery("""

                SELECT COUNT(r.id)

                FROM Review r

                WHERE r.reviewStatus = :reviewStatus

                    AND r.deleted = false

                """, Long.class)

                .setParameter(
                        "reviewStatus",
                        ReviewStatus.PENDING
                )

                .getSingleResult();
    }


    // ==========================================
    // 25. GET ENUM COUNT
    // ==========================================

    private <E extends Enum<E>> long count(

            Map<E, Long> counts,

            E key

    ) {

        return counts.getOrDefault(key, 0L);
    }


    // ==========================================
    // 26. SUM ENUM COUNTS
    // ==========================================

    private long sumCounts(

            Map<?, Long> counts

    ) {

        return counts.values()

                .stream()

                .mapToLong(Long::longValue)

                .sum();
    }


    // ==========================================
    // 27. NULL-SAFE LONG
    // ==========================================

    private long number(Number value) {

        return value == null

                ? 0L

                : value.longValue();
    }


    // ==========================================
    // 28. NULL-SAFE INTEGER
    // ==========================================

    private int integer(Number value) {

        return value == null

                ? 0

                : Math.toIntExact(value.longValue());
    }


    // ==========================================
    // 29. NORMALIZE MONEY
    // ==========================================

    private BigDecimal money(BigDecimal value) {

        return value == null

                ? ZERO

                : value.setScale(
                        2,
                        RoundingMode.HALF_UP
                );
    }


    // ==========================================
    // 30. CALCULATE AVERAGE
    // ==========================================

    private BigDecimal average(

            BigDecimal amount,

            long count

    ) {

        if (amount == null || count <= 0) {

            return ZERO;
        }

        return amount.divide(

                BigDecimal.valueOf(count),

                2,

                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 31. CALCULATE PERCENTAGE
    // ==========================================

    private BigDecimal percentage(

            long numerator,

            long denominator

    ) {

        if (denominator <= 0) {

            return ZERO;
        }

        return BigDecimal.valueOf(numerator)

                .multiply(HUNDRED)

                .divide(

                        BigDecimal.valueOf(denominator),

                        2,

                        RoundingMode.HALF_UP
                );
    }


    // ==========================================
    // 32. INTERNAL SALES ACCUMULATOR
    // ==========================================

    private static final class SalesAccumulator {

        private long paidOrders;

        private long totalItemsSold;

        private long successfulPayments;

        private long successfulRefunds;

        private BigDecimal grossSales = ZERO;

        private BigDecimal totalDiscounts = ZERO;

        private BigDecimal totalShippingCharges = ZERO;

        private BigDecimal totalTax = ZERO;

        private BigDecimal totalRefunds = ZERO;


        private void add(SalesReportProjection row) {

            paidOrders += safeNumber(
                    row.getPaidOrders()
            );

            totalItemsSold += safeNumber(
                    row.getTotalItemsSold()
            );

            successfulPayments += safeNumber(
                    row.getSuccessfulPayments()
            );

            grossSales = grossSales.add(
                    safeMoney(row.getGrossSales())
            );

            totalDiscounts = totalDiscounts.add(
                    safeMoney(row.getTotalDiscounts())
            );

            totalShippingCharges =
                    totalShippingCharges.add(

                            safeMoney(
                                    row.getTotalShippingCharges()
                            )
                    );

            totalTax = totalTax.add(
                    safeMoney(row.getTotalTax())
            );
        }


        private void add(RefundSummaryProjection row) {

            successfulRefunds += safeNumber(
                    row.getSuccessfulRefunds()
            );

            totalRefunds = totalRefunds.add(
                    safeMoney(row.getTotalRefunds())
            );
        }


        private void add(SalesReportResponse row) {

            paidOrders += row.getPaidOrders();

            totalItemsSold += row.getTotalItemsSold();

            successfulPayments += row.getSuccessfulPayments();

            successfulRefunds += row.getSuccessfulRefunds();

            grossSales = grossSales.add(
                    safeMoney(row.getGrossSales())
            );

            totalDiscounts = totalDiscounts.add(
                    safeMoney(row.getTotalDiscounts())
            );

            totalShippingCharges =
                    totalShippingCharges.add(

                            safeMoney(
                                    row.getTotalShippingCharges()
                            )
                    );

            totalTax = totalTax.add(
                    safeMoney(row.getTotalTax())
            );

            totalRefunds = totalRefunds.add(
                    safeMoney(row.getTotalRefunds())
            );
        }


        private static long safeNumber(Number value) {

            return value == null

                    ? 0L

                    : value.longValue();
        }


        private static BigDecimal safeMoney(

                BigDecimal value

        ) {

            return value == null

                    ? ZERO

                    : value;
        }
    }

}