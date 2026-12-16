package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.ProductImage;

import jakarta.persistence.LockModeType;


public interface ProductImageRepository
        extends JpaRepository<ProductImage, Long> {


    // ==========================================
    // 1. GET ALL NON-DELETED PRODUCT IMAGES
    // ==========================================

    List<ProductImage>
            findByProductIdAndDeletedFalseOrderByDisplayOrderAscIdAsc(
                    Long productId
            );


    // ==========================================
    // 2. GET PRODUCT IMAGES WITH PAGINATION
    // ==========================================

    Page<ProductImage> findByProductIdAndDeletedFalse(

            Long productId,

            Pageable pageable
    );


    // ==========================================
    // 3. GET IMAGE BY ID
    // ==========================================

    Optional<ProductImage> findByIdAndDeletedFalse(
            Long imageId
    );


    // ==========================================
    // 4. GET IMAGE BY PRODUCT AND IMAGE ID
    // ==========================================

    Optional<ProductImage>
            findByIdAndProductIdAndDeletedFalse(

                    Long imageId,

                    Long productId
            );


    // ==========================================
    // 5. GET PRIMARY PRODUCT IMAGE
    // ==========================================

    Optional<ProductImage>
            findByProductIdAndPrimaryImageTrueAndDeletedFalse(
                    Long productId
            );


    // ==========================================
    // 6. GET FIRST AVAILABLE IMAGE
    // ==========================================

    Optional<ProductImage>
            findFirstByProductIdAndDeletedFalseOrderByDisplayOrderAscIdAsc(
                    Long productId
            );


    // ==========================================
    // 7. COUNT PRODUCT IMAGES
    // ==========================================

    long countByProductIdAndDeletedFalse(
            Long productId
    );


    // ==========================================
    // 8. COUNT DELETED PRODUCT IMAGES
    // ==========================================

    long countByProductIdAndDeletedTrue(
            Long productId
    );


    // ==========================================
    // 9. CHECK WHETHER PRODUCT HAS IMAGES
    // ==========================================

    boolean existsByProductIdAndDeletedFalse(
            Long productId
    );


    // ==========================================
    // 10. CHECK WHETHER PRIMARY IMAGE EXISTS
    // ==========================================

    boolean existsByProductIdAndPrimaryImageTrueAndDeletedFalse(
            Long productId
    );


    // ==========================================
    // 11. CHECK IMAGE URL DUPLICATION
    // ==========================================

    boolean existsByProductIdAndImageUrlAndDeletedFalse(

            Long productId,

            String imageUrl
    );


    // ==========================================
    // 12. CHECK STORAGE KEY
    // ==========================================

    boolean existsByStorageKey(
            String storageKey
    );


    // ==========================================
    // 13. GET IMAGE BY STORAGE KEY
    // ==========================================

    Optional<ProductImage> findByStorageKeyAndDeletedFalse(
            String storageKey
    );


    // ==========================================
    // 14. GET MAXIMUM DISPLAY ORDER
    // ==========================================

    @Query("""
            SELECT COALESCE(MAX(pi.displayOrder), -1)
            FROM ProductImage pi
            WHERE pi.product.id = :productId
            AND pi.deleted = false
            """)
    int findMaxDisplayOrder(
            @Param("productId") Long productId
    );


    // ==========================================
    // 15. GET PUBLIC PRODUCT IMAGES
    // ==========================================

    @Query("""
            SELECT pi
            FROM ProductImage pi
            JOIN pi.product p
            JOIN p.category c
            WHERE p.id = :productId
            AND pi.deleted = false
            AND p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            ORDER BY pi.displayOrder ASC, pi.id ASC
            """)
    List<ProductImage> findPublicImagesByProductId(
            @Param("productId") Long productId
    );


    // ==========================================
    // 16. GET PUBLIC PRIMARY IMAGE
    // ==========================================

    @Query("""
            SELECT pi
            FROM ProductImage pi
            JOIN pi.product p
            JOIN p.category c
            WHERE p.id = :productId
            AND pi.primaryImage = true
            AND pi.deleted = false
            AND p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            """)
    Optional<ProductImage> findPublicPrimaryImage(
            @Param("productId") Long productId
    );


    // ==========================================
    // 17. GET PUBLIC IMAGE BY STORAGE KEY
    // ==========================================

    @Query("""
            SELECT pi
            FROM ProductImage pi
            JOIN pi.product p
            JOIN p.category c
            WHERE pi.storageKey = :storageKey
            AND pi.deleted = false
            AND p.active = true
            AND p.deleted = false
            AND c.active = true
            AND c.deleted = false
            """)
    Optional<ProductImage> findPublicImageByStorageKey(
            @Param("storageKey") String storageKey
    );


    // ==========================================
    // 18. GET ALL IMAGES FOR MULTIPLE PRODUCTS
    // ==========================================

    @Query("""
            SELECT pi
            FROM ProductImage pi
            JOIN FETCH pi.product p
            WHERE p.id IN :productIds
            AND pi.deleted = false
            ORDER BY p.id ASC,
                     pi.displayOrder ASC,
                     pi.id ASC
            """)
    List<ProductImage> findImagesByProductIds(
            @Param("productIds") List<Long> productIds
    );


    // ==========================================
    // 19. GET PRIMARY IMAGES FOR MULTIPLE PRODUCTS
    // ==========================================

    @Query("""
            SELECT pi
            FROM ProductImage pi
            JOIN FETCH pi.product p
            WHERE p.id IN :productIds
            AND pi.primaryImage = true
            AND pi.deleted = false
            """)
    List<ProductImage> findPrimaryImagesByProductIds(
            @Param("productIds") List<Long> productIds
    );


    // ==========================================
    // 20. LOCK INDIVIDUAL PRODUCT IMAGE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT pi
            FROM ProductImage pi
            WHERE pi.id = :imageId
            AND pi.product.id = :productId
            AND pi.deleted = false
            """)
    Optional<ProductImage> findImageForUpdate(

            @Param("imageId") Long imageId,

            @Param("productId") Long productId
    );


    // ==========================================
    // 21. LOCK ALL NON-DELETED PRODUCT IMAGES
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT pi
            FROM ProductImage pi
            WHERE pi.product.id = :productId
            AND pi.deleted = false
            ORDER BY pi.id ASC
            """)
    List<ProductImage> findImagesForUpdate(
            @Param("productId") Long productId
    );


    // ==========================================
    // 22. LOCK CURRENT PRIMARY IMAGE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT pi
            FROM ProductImage pi
            WHERE pi.product.id = :productId
            AND pi.primaryImage = true
            AND pi.deleted = false
            """)
    Optional<ProductImage> findPrimaryImageForUpdate(
            @Param("productId") Long productId
    );


    // ==========================================
    // 23. GET DELETED PRODUCT IMAGES
    // ==========================================

    Page<ProductImage> findByProductIdAndDeletedTrue(

            Long productId,

            Pageable pageable
    );


    // ==========================================
    // 24. GET ALL PRODUCT IMAGES FOR ADMIN
    // ==========================================

    Page<ProductImage> findByProductId(

            Long productId,

            Pageable pageable
    );

}