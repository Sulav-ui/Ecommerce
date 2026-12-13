package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.InventoryStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "inventory")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "product_id",
            nullable = false,
            unique = true
    )
    private Product product;

    @Column(nullable = false)
    private int totalQuantity = 0;

    @Column(nullable = false)
    private int reservedQuantity = 0;

    @Column(nullable = false)
    private int lowStockThreshold = 10;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public int getAvailableQuantity() {
        return totalQuantity - reservedQuantity;
    }
    
    public InventoryStatus getStockStatus() {

        int availableQuantity = getAvailableQuantity();

        if (availableQuantity <= 0) {

            return InventoryStatus.OUT_OF_STOCK;
        }

        if (availableQuantity <= lowStockThreshold) {

            return InventoryStatus.LOW_STOCK;
        }

        return InventoryStatus.IN_STOCK;
    }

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