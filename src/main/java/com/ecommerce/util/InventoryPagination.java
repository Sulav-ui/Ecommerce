package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;

public final class InventoryPagination {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "totalQuantity",
                    "reservedQuantity",
                    "lowStockThreshold",
                    "createdAt",
                    "updatedAt"
            );

    private InventoryPagination() {
    }

    public static Pageable createPageable(
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        return PaginationUtil.createPageable(
                page,
                size,
                sortBy,
                sortDirection,
                ALLOWED_SORT_FIELDS
        );
    }
}