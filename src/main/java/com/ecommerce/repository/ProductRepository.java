package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.domain.Specification;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Product;

import jakarta.persistence.LockModeType;


@Repository
public interface ProductRepository
        extends JpaRepository<Product, Long>,
                JpaSpecificationExecutor<Product> {


    // ==========================================
    // 1. SKU VALIDATION
    // ==========================================

    boolean existsBySkuIgnoreCase(
            String sku
    );


    boolean existsBySkuIgnoreCaseAndIdNot(

            String sku,

            Long id
    );


    // ==========================================
    // 2. ADMINISTRATOR PRODUCT QUERIES
    // ==========================================

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByDeletedFalse(
            Pageable pageable
    );


    @EntityGraph(attributePaths = {"category"})
    Optional<Product> findByIdAndDeletedFalse(
            Long id
    );


    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByCategoryIdAndDeletedFalse(

            Long categoryId,

            Pageable pageable
    );


    // ==========================================
    // 3. PUBLIC PRODUCT QUERIES
    // ==========================================

    @EntityGraph(attributePaths = {"category"})
    Page<Product>
            findByActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                    Pageable pageable
            );


    @EntityGraph(attributePaths = {"category"})
    Optional<Product>
            findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                    Long id
            );


    @EntityGraph(attributePaths = {"category"})
    Page<Product>
            findByCategoryIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(

                    Long categoryId,

                    Pageable pageable
            );


    // ==========================================
    // 4. ADVANCED SPECIFICATION QUERIES
    // ==========================================

    @Override
    @EntityGraph(attributePaths = {"category"})
    Page<Product> findAll(

            Specification<Product> specification,

            Pageable pageable
    );


    // ==========================================
    // 5. GET MULTIPLE PRODUCTS BY IDS
    // ==========================================

    @Query("""
            SELECT p
            FROM Product p
            JOIN FETCH p.category
            WHERE p.id IN :productIds
            AND p.deleted = false
            """)
    List<Product> findProductsByIds(
            @Param("productIds") List<Long> productIds
    );


    // ==========================================
    // 6. GET MULTIPLE PUBLIC PRODUCTS BY IDS
    // ==========================================

    @Query("""
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            WHERE p.id IN :productIds
            AND p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            """)
    List<Product> findPublicProductsByIds(
            @Param("productIds") List<Long> productIds
    );


    // ==========================================
    // 7. GET PRODUCT BY SKU
    // ==========================================

    @EntityGraph(attributePaths = {"category"})
    Optional<Product> findBySkuIgnoreCaseAndDeletedFalse(
            String sku
    );


    // ==========================================
    // 8. GET ACTIVE OR INACTIVE PRODUCTS
    // ==========================================

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByActiveAndDeletedFalse(

            boolean active,

            Pageable pageable
    );


    // ==========================================
    // 9. GET SOFT-DELETED PRODUCTS
    // ==========================================

    @EntityGraph(attributePaths = {"category"})
    Page<Product> findByDeletedTrue(
            Pageable pageable
    );


    // ==========================================
    // 10. GET AVAILABLE PRODUCT BRANDS
    // ==========================================

    @Query("""
            SELECT DISTINCT p.brand
            FROM Product p
            JOIN p.category c
            WHERE p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            AND p.brand IS NOT NULL
            AND TRIM(p.brand) <> ''
            ORDER BY p.brand ASC
            """)
    List<String> findAvailableBrands();


    // ==========================================
    // 11. GET AVAILABLE BRANDS BY CATEGORY
    // ==========================================

    @Query("""
            SELECT DISTINCT p.brand
            FROM Product p
            JOIN p.category c
            WHERE c.id = :categoryId
            AND p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            AND p.brand IS NOT NULL
            AND TRIM(p.brand) <> ''
            ORDER BY p.brand ASC
            """)
    List<String> findAvailableBrandsByCategoryId(
            @Param("categoryId") Long categoryId
    );


    // ==========================================
    // 12. PRODUCT EXISTENCE CHECK
    // ==========================================

    boolean existsByIdAndDeletedFalse(
            Long productId
    );


    // ==========================================
    // 13. PUBLIC PRODUCT EXISTENCE CHECK
    // ==========================================

    boolean
            existsByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                    Long productId
            );


    // ==========================================
    // 14. PRODUCT COUNTS
    // ==========================================

    long countByDeletedFalse();


    long countByDeletedTrue();


    long countByActiveTrueAndDeletedFalse();


    long countByActiveFalseAndDeletedFalse();


    long countByCategoryIdAndDeletedFalse(
            Long categoryId
    );


    // ==========================================
    // 15. LOCK NON-DELETED PRODUCT
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM Product p
            WHERE p.id = :id
            AND p.deleted = false
            """)
    Optional<Product> findByIdAndDeletedFalseForUpdate(
            @Param("id") Long id
    );


    // ==========================================
    // 16. LOCK PRODUCT FOR INVENTORY OPERATIONS
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM Product p
            WHERE p.id = :id
            """)
    Optional<Product> findByIdForInventoryUpdate(
            @Param("id") Long id
    );

}