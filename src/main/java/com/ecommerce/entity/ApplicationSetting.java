package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.SettingCategory;
import com.ecommerce.enums.SettingDataType;
import com.ecommerce.enums.SettingKey;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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
        name = "application_settings",
        indexes = {
                @Index(
                        name = "idx_setting_category",
                        columnList = "category"
                ),
                @Index(
                        name = "idx_setting_public_visible",
                        columnList = "public_visible"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSetting {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. CONFIGURATION KEY
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
            name = "setting_key",
            nullable = false,
            unique = true,
            updatable = false,
            length = 100
    )
    private SettingKey settingKey;


    // ==========================================
    // 3. CONFIGURATION VALUES
    // ==========================================

    @Column(
            name = "setting_value",
            nullable = false,
            length = 1000
    )
    private String settingValue;

    @Column(
            name = "default_value",
            nullable = false,
            length = 1000
    )
    private String defaultValue;


    // ==========================================
    // 4. CONFIGURATION METADATA
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
            name = "category",
            nullable = false,
            length = 30
    )
    private SettingCategory category;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "data_type",
            nullable = false,
            length = 20
    )
    private SettingDataType dataType;

    @Column(
            name = "description",
            nullable = false,
            length = 500
    )
    private String description;


    // ==========================================
    // 5. CONFIGURATION PERMISSIONS
    // ==========================================

    @Column(
            name = "editable",
            nullable = false
    )
    private boolean editable;

    @Column(
            name = "public_visible",
            nullable = false
    )
    private boolean publicVisible;


    // ==========================================
    // 6. AUDIT INFORMATION
    // ==========================================

    @Column(
            name = "updated_by",
            length = 255
    )
    private String updatedBy;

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


    // ==========================================
    // 7. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    @Column(name = "version", nullable = false)
    private Long version;


    // ==========================================
    // 8. ENTITY LIFECYCLE CALLBACKS
    // ==========================================

    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }


    // ==========================================
    // 9. FACTORY METHOD
    // ==========================================

    public static ApplicationSetting fromSettingKey(
            SettingKey key
    ) {

        if (key == null) {
            throw new IllegalArgumentException(
                    "Setting key must not be null"
            );
        }

        ApplicationSetting setting =
                new ApplicationSetting();

        setting.setSettingKey(key);
        setting.setSettingValue(key.getDefaultValue());
        setting.setDefaultValue(key.getDefaultValue());
        setting.setCategory(key.getCategory());
        setting.setDataType(key.getDataType());
        setting.setDescription(key.getDescription());
        setting.setEditable(key.isEditable());
        setting.setPublicVisible(key.isPublicVisible());
        setting.setUpdatedBy("SYSTEM");

        return setting;
    }


    // ==========================================
    // 10. CHECK DEFAULT VALUE
    // ==========================================

    public boolean isDefaultValue() {

        return defaultValue != null
                && defaultValue.equals(settingValue);
    }
}