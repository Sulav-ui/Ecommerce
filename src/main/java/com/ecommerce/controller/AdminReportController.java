package com.ecommerce.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.report.*;

import com.ecommerce.enums.ReportPeriod;

import com.ecommerce.service.ReportService;


@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {

    private final ReportService reportService;


    // ==========================================
    // 1. ADMIN DASHBOARD
    // ==========================================

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse>
            getDashboard() {

        return ResponseEntity.ok(
                reportService.getDashboard()
        );
    }


    // ==========================================
    // 2. SALES REPORT
    // ==========================================

    @GetMapping("/sales")
    public ResponseEntity<List<SalesReportResponse>>
            getSalesReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate,

                    @RequestParam(
                            name = "period",
                            defaultValue = "DAILY"
                    )
                    ReportPeriod period

            ) {

        return ResponseEntity.ok(

                reportService.getSalesReport(

                        startDate,

                        endDate,

                        period
                )
        );
    }


    // ==========================================
    // 3. SALES SUMMARY
    // ==========================================

    @GetMapping("/sales/summary")
    public ResponseEntity<SalesSummaryResponse>
            getSalesSummary(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate,

                    @RequestParam(
                            name = "period",
                            defaultValue = "DAILY"
                    )
                    ReportPeriod period

            ) {

        return ResponseEntity.ok(

                reportService.getSalesSummary(

                        startDate,

                        endDate,

                        period
                )
        );
    }


    // ==========================================
    // 4. ORDER REPORT
    // ==========================================

    @GetMapping("/orders")
    public ResponseEntity<OrderReportResponse>
            getOrderReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getOrderReport(

                        startDate,

                        endDate
                )
        );
    }


    // ==========================================
    // 5. ORDER STATUS REPORT
    // ==========================================

    @GetMapping("/orders/status")
    public ResponseEntity<List<OrderStatusReportResponse>>
            getOrderStatusReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getOrderStatusReport(

                        startDate,

                        endDate
                )
        );
    }


    // ==========================================
    // 6. PRODUCT REPORT
    // ==========================================

    @GetMapping("/products")
    public ResponseEntity<ProductReportResponse>
            getProductReport() {

        return ResponseEntity.ok(

                reportService.getProductReport()
        );
    }


    // ==========================================
    // 7. BEST-SELLING PRODUCTS
    // ==========================================

    @GetMapping("/products/best-selling")
    public ResponseEntity<
            PageResponse<BestSellingProductResponse>>
            getBestSellingProducts(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate,

                    @RequestParam(
                            name = "page",
                            defaultValue = "0"
                    )
                    int page,

                    @RequestParam(
                            name = "size",
                            defaultValue = "20"
                    )
                    int size

            ) {

        return ResponseEntity.ok(

                reportService.getBestSellingProducts(

                        startDate,

                        endDate,

                        page,

                        size
                )
        );
    }


    // ==========================================
    // 8. ALL-TIME BEST-SELLING PRODUCTS
    // ==========================================

    @GetMapping("/products/best-selling/all-time")
    public ResponseEntity<
            PageResponse<BestSellingProductResponse>>
            getAllTimeBestSellingProducts(

                    @RequestParam(
                            name = "page",
                            defaultValue = "0"
                    )
                    int page,

                    @RequestParam(
                            name = "size",
                            defaultValue = "20"
                    )
                    int size

            ) {

        return ResponseEntity.ok(

                reportService.getAllTimeBestSellingProducts(

                        page,

                        size
                )
        );
    }


    // ==========================================
    // 9. INVENTORY REPORT
    // ==========================================

    @GetMapping("/inventory")
    public ResponseEntity<
            PageResponse<InventoryReportResponse>>
            getInventoryReport(

                    @RequestParam(
                            name = "stockStatus",
                            required = false
                    )
                    String stockStatus,

                    @RequestParam(
                            name = "categoryId",
                            required = false
                    )
                    Long categoryId,

                    @RequestParam(
                            name = "active",
                            required = false
                    )
                    Boolean active,

                    @RequestParam(
                            name = "includeDeleted",
                            defaultValue = "false"
                    )
                    boolean includeDeleted,

                    @RequestParam(
                            name = "page",
                            defaultValue = "0"
                    )
                    int page,

                    @RequestParam(
                            name = "size",
                            defaultValue = "20"
                    )
                    int size

            ) {

        return ResponseEntity.ok(

                reportService.getInventoryReport(

                        stockStatus,

                        categoryId,

                        active,

                        includeDeleted,

                        page,

                        size
                )
        );
    }


    // ==========================================
    // 10. CUSTOMER REPORT
    // ==========================================

    @GetMapping("/customers")
    public ResponseEntity<CustomerReportResponse>
            getCustomerReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getCustomerReport(

                        startDate,

                        endDate
                )
        );
    }


    // ==========================================
    // 11. TOP CUSTOMERS
    // ==========================================

    @GetMapping("/customers/top")
    public ResponseEntity<PageResponse<TopCustomerResponse>>
            getTopCustomers(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate,

                    @RequestParam(
                            name = "page",
                            defaultValue = "0"
                    )
                    int page,

                    @RequestParam(
                            name = "size",
                            defaultValue = "20"
                    )
                    int size

            ) {

        return ResponseEntity.ok(

                reportService.getTopCustomers(

                        startDate,

                        endDate,

                        page,

                        size
                )
        );
    }


    // ==========================================
    // 12. ALL-TIME TOP CUSTOMERS
    // ==========================================

    @GetMapping("/customers/top/all-time")
    public ResponseEntity<PageResponse<TopCustomerResponse>>
            getAllTimeTopCustomers(

                    @RequestParam(
                            name = "page",
                            defaultValue = "0"
                    )
                    int page,

                    @RequestParam(
                            name = "size",
                            defaultValue = "20"
                    )
                    int size

            ) {

        return ResponseEntity.ok(

                reportService.getAllTimeTopCustomers(

                        page,

                        size
                )
        );
    }


    // ==========================================
    // 13. PAYMENT REPORT
    // ==========================================

    @GetMapping("/payments")
    public ResponseEntity<PaymentReportResponse>
            getPaymentReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getPaymentReport(

                        startDate,

                        endDate
                )
        );
    }


    // ==========================================
    // 14. REFUND REPORT
    // ==========================================

    @GetMapping("/refunds")
    public ResponseEntity<RefundReportResponse>
            getRefundReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getRefundReport(

                        startDate,

                        endDate
                )
        );
    }


    // ==========================================
    // 15. COUPON REPORT
    // ==========================================

    @GetMapping("/coupons")
    public ResponseEntity<CouponReportResponse>
            getCouponReport(

                    @RequestParam(
                            name = "startDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate startDate,

                    @RequestParam(
                            name = "endDate",
                            required = false
                    )
                    @DateTimeFormat(iso = ISO.DATE)
                    LocalDate endDate

            ) {

        return ResponseEntity.ok(

                reportService.getCouponReport(

                        startDate,

                        endDate
                )
        );
    }

}