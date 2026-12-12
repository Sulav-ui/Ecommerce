package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;

public final class ProductPagination {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "name",
                    "price",
                    "brand",
                    "createdAt",
                    "updatedAt"
            );

    private ProductPagination() {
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