package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.Pageable;

public final class NotificationPagination {

    // ==========================================
    // 1. DEFAULT PAGINATION VALUES
    // ==========================================

    public static final int DEFAULT_PAGE = 0;

    public static final int DEFAULT_SIZE = 10;

    public static final String DEFAULT_SORT_BY =
            "createdAt";

    public static final String DEFAULT_SORT_DIRECTION =
            "desc";


    // ==========================================
    // 2. ALLOWED SORT FIELDS
    // ==========================================

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of(
                    "id",
                    "title",
                    "notificationType",
                    "notificationStatus",
                    "priority",
                    "readAt",
                    "createdAt",
                    "updatedAt"
            );


    // ==========================================
    // 3. PRIVATE CONSTRUCTOR
    // ==========================================

    private NotificationPagination() {
    }


    // ==========================================
    // 4. CREATE PAGEABLE
    // ==========================================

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
                ALLOWED_SORT_FIELDS);
    }


    // ==========================================
    // 5. CREATE DEFAULT PAGEABLE
    // ==========================================

    public static Pageable createDefaultPageable() {

        return createPageable(
                DEFAULT_PAGE,
                DEFAULT_SIZE,
                DEFAULT_SORT_BY,
                DEFAULT_SORT_DIRECTION);
    }


    // ==========================================
    // 6. CREATE PAGEABLE WITH DEFAULT SORTING
    // ==========================================

    public static Pageable createPageable(
            int page,
            int size) {

        return createPageable(
                page,
                size,
                DEFAULT_SORT_BY,
                DEFAULT_SORT_DIRECTION);
    }

}