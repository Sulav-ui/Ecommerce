package com.ecommerce.specification;

import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.data.jpa.domain.Specification;

import com.ecommerce.entity.Product;

public final class ProductSpecification {

    private ProductSpecification() {
    }

    // Public product visibility
    public static Specification<Product> isAvailable() {

        return (root, query, cb) -> cb.and(

                cb.isTrue(root.get("active")),

                cb.isFalse(root.get("deleted")),

                cb.isTrue(root.get("category").get("active")),

                cb.isFalse(root.get("category").get("deleted"))
        );
    }

    // Keyword search
    public static Specification<Product> hasKeyword(
            String keyword) {

        return (root, query, cb) -> {

            if (keyword == null || keyword.isBlank()) {
                return cb.conjunction();
            }

            String pattern = "%"
                    + escapeLike(keyword.trim()
                            .toLowerCase(Locale.ROOT))
                    + "%";

            return cb.or(

                    cb.like(
                            cb.lower(root.<String>get("name")),
                            pattern, '\\'),

                    cb.like(
                            cb.lower(root.<String>get("description")),
                            pattern, '\\'),

                    cb.like(
                            cb.lower(root.<String>get("sku")),
                            pattern, '\\')
            );
        };
    }

    // Category filter
    public static Specification<Product> hasCategory(
            Long categoryId) {

        return (root, query, cb) -> {

            if (categoryId == null) {
                return cb.conjunction();
            }

            return cb.equal(
                    root.get("category").get("id"),
                    categoryId);
        };
    }

    // Brand filter
    public static Specification<Product> hasBrand(
            String brand) {

        return (root, query, cb) -> {

            if (brand == null || brand.isBlank()) {
                return cb.conjunction();
            }

            return cb.equal(
                    cb.lower(root.<String>get("brand")),
                    brand.trim().toLowerCase(Locale.ROOT));
        };
    }

    // Minimum price filter
    public static Specification<Product> hasMinPrice(
            BigDecimal minPrice) {

        return (root, query, cb) -> {

            if (minPrice == null) {
                return cb.conjunction();
            }

            return cb.greaterThanOrEqualTo(
                    root.<BigDecimal>get("price"),
                    minPrice);
        };
    }

    // Maximum price filter
    public static Specification<Product> hasMaxPrice(
            BigDecimal maxPrice) {

        return (root, query, cb) -> {

            if (maxPrice == null) {
                return cb.conjunction();
            }

            return cb.lessThanOrEqualTo(
                    root.<BigDecimal>get("price"),
                    maxPrice);
        };
    }

    // Escape SQL LIKE wildcard characters
    private static String escapeLike(String value) {

        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}