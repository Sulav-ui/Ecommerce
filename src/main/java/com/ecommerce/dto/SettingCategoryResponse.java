package com.ecommerce.dto;

import java.util.List;

import com.ecommerce.enums.SettingCategory;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SettingCategoryResponse {

    private SettingCategory category;

    private String description;

    private long totalSettings;

    private long editableSettings;

    private long protectedSettings;

    private long modifiedSettings;

    private long publicSettings;

    private List<ApplicationSettingResponse> settings;
}