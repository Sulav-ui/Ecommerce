package com.ecommerce.util;

import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class PaginationUtil {

    private static final int MAX_PAGE_SIZE = 100;

    private PaginationUtil() {
    }

    public static Pageable createPageable(
            int page,
            int size,
            String sortBy,
            String sortDirection,
            Set<String> allowedSortFields) {

        // Validate page number
        if (page < 0) {
            throw new IllegalArgumentException(
                    "Page number cannot be negative");
        }

        // Validate page size
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Page size must be between 1 and 100");
        }

        // Validate sorting field
        if (sortBy == null
                || !allowedSortFields.contains(sortBy)) {

            throw new IllegalArgumentException(
                    "Invalid sorting field: " + sortBy);
        }

        // Validate sorting direction
        if (!"asc".equalsIgnoreCase(sortDirection)
                && !"desc".equalsIgnoreCase(sortDirection)) {

            throw new IllegalArgumentException(
                    "Sort direction must be ASC or DESC");
        }

        Sort.Direction direction =
                Sort.Direction.fromString(sortDirection);

        Sort sort = Sort.by(direction, sortBy);

        // Ensure consistent ordering
        if (!"id".equals(sortBy)) {
            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
        }

        return PageRequest.of(page, size, sort);
    }
}