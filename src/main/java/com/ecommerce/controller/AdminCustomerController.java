package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.AdminCustomerRequest;
import com.ecommerce.dto.AdminCustomerResponse;
import com.ecommerce.dto.AdminCustomerStatisticsResponse;
import com.ecommerce.dto.CustomerOrderSummaryResponse;
import com.ecommerce.dto.CustomerStatusRequest;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.enums.OrderStatus;

import com.ecommerce.service.AdminCustomerService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;


@RestController
@RequestMapping("/api/admin/customers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminCustomerController {


    private final AdminCustomerService adminCustomerService;


    // ==========================================
    // 1. GET ALL CUSTOMERS
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<AdminCustomerResponse>>
            getAllCustomers(

                    @RequestParam(required = false)
                    String keyword,

                    @RequestParam(required = false)
                    Boolean active,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "20")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection
            ) {

        return ResponseEntity.ok(
                adminCustomerService.getAllCustomers(
                        keyword,
                        active,
                        page,
                        size,
                        sortBy,
                        sortDirection
                )
        );

    }


    // ==========================================
    // 2. GET CUSTOMER BY ID
    // ==========================================

    @GetMapping("/{customerId}")
    public ResponseEntity<AdminCustomerResponse>
            getCustomerById(

                    @PathVariable
                    Long customerId
            ) {

        return ResponseEntity.ok(
                adminCustomerService.getCustomerById(
                        customerId
                )
        );

    }


    // ==========================================
    // 3. UPDATE CUSTOMER INFORMATION
    // ==========================================

    @PutMapping("/{customerId}")
    public ResponseEntity<AdminCustomerResponse>
            updateCustomer(

                    @PathVariable
                    Long customerId,

                    @Valid
                    @RequestBody
                    AdminCustomerRequest request
            ) {

        return ResponseEntity.ok(
                adminCustomerService.updateCustomer(
                        customerId,
                        request
                )
        );

    }


    // ==========================================
    // 4. UPDATE CUSTOMER ACCOUNT STATUS
    // ==========================================

    @PatchMapping("/{customerId}/status")
    public ResponseEntity<AdminCustomerResponse>
            updateCustomerStatus(

                    @PathVariable
                    Long customerId,

                    @Valid
                    @RequestBody
                    CustomerStatusRequest request
            ) {

        return ResponseEntity.ok(
                adminCustomerService.updateCustomerStatus(
                        customerId,
                        request
                )
        );

    }


    // ==========================================
    // 5. ACTIVATE CUSTOMER
    // ==========================================

    @PatchMapping("/{customerId}/activate")
    public ResponseEntity<AdminCustomerResponse>
            activateCustomer(

                    @PathVariable
                    Long customerId
            ) {

        return ResponseEntity.ok(
                adminCustomerService.activateCustomer(
                        customerId
                )
        );

    }


    // ==========================================
    // 6. DEACTIVATE CUSTOMER
    // ==========================================

    @PatchMapping("/{customerId}/deactivate")
    public ResponseEntity<AdminCustomerResponse>
            deactivateCustomer(

                    @PathVariable
                    Long customerId
            ) {

        return ResponseEntity.ok(
                adminCustomerService.deactivateCustomer(
                        customerId
                )
        );

    }


    // ==========================================
    // 7. GET CUSTOMER ORDER HISTORY
    // ==========================================

    @GetMapping("/{customerId}/orders")
    public ResponseEntity<PageResponse<CustomerOrderSummaryResponse>>
            getCustomerOrders(

                    @PathVariable
                    Long customerId,

                    @RequestParam(required = false)
                    OrderStatus orderStatus,

                    @RequestParam(defaultValue = "0")
                    int page,

                    @RequestParam(defaultValue = "20")
                    int size,

                    @RequestParam(defaultValue = "createdAt")
                    String sortBy,

                    @RequestParam(defaultValue = "desc")
                    String sortDirection
            ) {

        return ResponseEntity.ok(
                adminCustomerService.getCustomerOrders(
                        customerId,
                        orderStatus,
                        page,
                        size,
                        sortBy,
                        sortDirection
                )
        );

    }


    // ==========================================
    // 8. GET CUSTOMER STATISTICS
    // ==========================================

    @GetMapping("/statistics")
    public ResponseEntity<AdminCustomerStatisticsResponse>
            getCustomerStatistics() {

        return ResponseEntity.ok(
                adminCustomerService.getCustomerStatistics()
        );

    }

}