package com.ecommerce.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(
        name = "product_images",
        indexes = {

            @Index(
                    name = "idx_product_image_display",
                    columnList =
                            "product_id, is_deleted, display_order"
            ),

            @Index(
                    name = "idx_product_image_primary",
                    columnList =
                            "product_id, is_deleted, is_primary"
            )

        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductImage {


    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 1. PRODUCT RELATIONSHIP
    // ==========================================

    @ManyToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "product_id",
            nullable = false,
            updatable = false
    )
    private Product product;


    // ==========================================
    // 2. IMAGE INFORMATION
    // ==========================================

    @Column(
            name = "image_url",
            nullable = false,
            length = 1000
    )
    private String imageUrl;


    @Column(
            name = "storage_key",
            unique = true,
            length = 500
    )
    private String storageKey;


    @Column(
            name = "original_filename",
            length = 255
    )
    private String originalFilename;


    @Column(
            name = "content_type",
            length = 100
    )
    private String contentType;


    @Column(name = "file_size")
    private Long fileSize;


    @Column(
            name = "alt_text",
            length = 255
    )
    private String altText;


    // ==========================================
    // 3. IMAGE DISPLAY CONFIGURATION
    // ==========================================

    @Column(
            name = "is_primary",
            nullable = false
    )
    private boolean primaryImage = false;


    @Column(
            name = "display_order",
            nullable = false
    )
    private int displayOrder = 0;


    // ==========================================
    // 4. SOFT DELETE CONFIGURATION
    // ==========================================

    @Column(
            name = "is_deleted",
            nullable = false
    )
    private boolean deleted = false;


    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;


    // ==========================================
    // 5. AUDIT FIELDS
    // ==========================================

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;


    @Column(
            name = "updated_at",
            nullable = false
    )
    private LocalDateTime updatedAt;


    @Version
    @Column(nullable = false)
    private Long version;


    // ==========================================
    // 6. ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        createdAt = LocalDateTime.now();

        updatedAt = createdAt;

    }


    @PreUpdate
    public void onUpdate() {

        updatedAt = LocalDateTime.now();

    }


    // ==========================================
    // 7. MARK AS PRIMARY IMAGE
    // ==========================================

    public void markAsPrimary() {

        if (deleted) {

            throw new IllegalStateException(
                    "Deleted image cannot be marked as primary"
            );

        }

        primaryImage = true;

    }


    // ==========================================
    // 8. REMOVE PRIMARY IMAGE STATUS
    // ==========================================

    public void removePrimaryStatus() {

        primaryImage = false;

    }


    // ==========================================
    // 9. SOFT DELETE IMAGE
    // ==========================================

    public void softDelete() {

        if (deleted) {

            return;

        }

        deleted = true;

        primaryImage = false;

        deletedAt = LocalDateTime.now();

    }


    // ==========================================
    // 10. CHECK IMAGE STORAGE TYPE
    // ==========================================

    public boolean isUploadedImage() {

        return storageKey != null
                && !storageKey.isBlank();

    }

}