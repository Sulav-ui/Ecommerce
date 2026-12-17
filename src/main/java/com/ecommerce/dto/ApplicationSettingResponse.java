package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.SettingCategory;
import com.ecommerce.enums.SettingDataType;
import com.ecommerce.enums.SettingKey;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationSettingResponse {

    private Long id;

    private SettingKey settingKey;

    private String settingValue;

    private String defaultValue;

    private SettingCategory category;

    private SettingDataType dataType;

    private String description;

    private boolean editable;

    private boolean publicVisible;

    private boolean modified;

    private String updatedBy;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Long version;
}