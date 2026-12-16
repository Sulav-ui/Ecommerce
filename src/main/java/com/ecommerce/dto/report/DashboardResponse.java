package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {

    // Customer statistics

    private long totalCustomers;

    private long activeCustomers;

    private long inactiveCustomers;

    private long newCustomersToday;


    // Product statistics

    private long totalProducts;

    private long activeProducts;

    private long inactiveProducts;

    private long deletedProducts;

    private long totalCategories;


    // Inventory statistics

    private long lowStockProducts;

    private long outOfStockProducts;

    private long totalStockQuantity;

    private long reservedStockQuantity;

    private long availableStockQuantity;


    // Order statistics

    private long totalOrders;

    private long pendingPaymentOrders;

    private long pendingOrders;

    private long shippedOrders;

    private long deliveredOrders;

    private long cancelledOrders;

    private long ordersToday;


    // Financial statistics

    private BigDecimal grossSales;

    private BigDecimal totalRefunds;

    private BigDecimal netCollections;

    private BigDecimal todaySales;

    private BigDecimal monthlySales;

    private BigDecimal averageOrderValue;


    // Additional statistics

    private long activeCoupons;

    private long pendingReviews;

    private String currency;

    private LocalDateTime generatedAt;

}