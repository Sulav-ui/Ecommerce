package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;

public final class CouponPagination {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "code",
                    "discountType",
                    "discountValue",
                    "minimumOrderAmount",
                    "usageLimit",
                    "startDate",
                    "endDate",
                    "active",
                    "createdAt",
                    "updatedAt"
            );

    private CouponPagination() {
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