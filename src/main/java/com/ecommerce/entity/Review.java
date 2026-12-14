package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.ReviewStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Entity
@Table(
    name = "reviews",

    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_review_customer_product",
            columnNames = {"customer_id", "product_id"}
        )
    },

    indexes = {
        @Index(
            name = "idx_review_product_status",
            columnList = "product_id, review_status, is_deleted"
        ),
        @Index(
            name = "idx_review_moderation",
            columnList = "review_status, is_deleted"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Review {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. CUSTOMER RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "customer_id",
        nullable = false,
        updatable = false
    )
    private Customer customer;


    // ==========================================
    // 3. PRODUCT RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "product_id",
        nullable = false,
        updatable = false
    )
    private Product product;


    // ==========================================
    // 4. REVIEW INFORMATION
    // ==========================================

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String comment;


    // ==========================================
    // 5. REVIEW STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "review_status",
        nullable = false,
        length = 30
    )
    private ReviewStatus reviewStatus =
            ReviewStatus.PENDING;


    // ==========================================
    // 6. VERIFIED PURCHASE
    // ==========================================

    @Column(
        name = "verified_purchase",
        nullable = false
    )
    private boolean verifiedPurchase = false;


    // ==========================================
    // 7. MODERATION INFORMATION
    // ==========================================

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "moderated_by", length = 255)
    private String moderatedBy;

    @Column(name = "moderated_at")
    private LocalDateTime moderatedAt;


    // ==========================================
    // 8. SOFT DELETE INFORMATION
    // ==========================================

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;


    // ==========================================
    // 9. AUDIT TIMESTAMPS
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;


    // ==========================================
    // 10. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    private Long version;


    // ==========================================
    // 11. ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;

        this.updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }

}