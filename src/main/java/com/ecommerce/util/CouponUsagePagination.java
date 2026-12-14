package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;

public final class CouponUsagePagination {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "couponCode",
                    "discountAmount",
                    "usageStatus",
                    "reservedAt",
                    "redeemedAt",
                    "releasedAt",
                    "createdAt",
                    "updatedAt"
            );

    private CouponUsagePagination() {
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