package com.ecommerce.util;

import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

public final class ReportValidationUtil {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> VALID_STOCK_STATUSES =
            Set.of(
                    "IN_STOCK",
                    "LOW_STOCK",
                    "OUT_OF_STOCK"
            );

    private ReportValidationUtil() {
    }


    // ==========================================
    // 1. VALIDATE PAGE NUMBER
    // ==========================================

    public static void validatePageNumber(int page) {

        if (page < 0) {

            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }
    }


    // ==========================================
    // 2. VALIDATE PAGE SIZE
    // ==========================================

    public static void validatePageSize(int size) {

        if (size <= 0) {

            throw new IllegalArgumentException(
                    "Page size must be greater than zero"
            );
        }

        if (size > MAX_PAGE_SIZE) {

            throw new IllegalArgumentException(
                    "Page size cannot exceed "
                    + MAX_PAGE_SIZE
            );
        }
    }


    // ==========================================
    // 3. CREATE REPORT PAGEABLE
    // ==========================================

    public static Pageable createPageable(

            int page,

            int size

    ) {

        validatePageNumber(page);

        validatePageSize(size);

        return PageRequest.of(page, size);
    }


    // ==========================================
    // 4. VALIDATE OPTIONAL ID
    // ==========================================

    public static void validateOptionalId(

            Long id,

            String fieldName

    ) {

        if (id != null && id <= 0) {

            throw new IllegalArgumentException(
                    fieldName
                    + " must be greater than zero"
            );
        }
    }


    // ==========================================
    // 5. VALIDATE REQUIRED ID
    // ==========================================

    public static void validateRequiredId(

            Long id,

            String fieldName

    ) {

        if (id == null) {

            throw new IllegalArgumentException(
                    fieldName + " is required"
            );
        }

        validateOptionalId(id, fieldName);
    }


    // ==========================================
    // 6. NORMALIZE STOCK STATUS
    // ==========================================

    public static String normalizeStockStatus(

            String stockStatus

    ) {

        if (stockStatus == null
                || stockStatus.isBlank()) {

            return null;
        }

        String normalizedStatus = stockStatus
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!VALID_STOCK_STATUSES.contains(
                normalizedStatus
        )) {

            throw new IllegalArgumentException(
                    "Invalid stock status. Allowed values: "
                    + "IN_STOCK, LOW_STOCK, OUT_OF_STOCK"
            );
        }

        return normalizedStatus;
    }


    // ==========================================
    // 7. VALIDATE CURRENCY
    // ==========================================

    public static String validateCurrency(

            String currency

    ) {

        if (currency == null || currency.isBlank()) {

            throw new IllegalArgumentException(
                    "Currency is required"
            );
        }

        String normalizedCurrency = currency
                .trim()
                .toUpperCase(Locale.ROOT);

        if (!"USD".equals(normalizedCurrency)) {

            throw new IllegalArgumentException(
                    "Only USD currency is currently supported"
            );
        }

        return normalizedCurrency;
    }

}