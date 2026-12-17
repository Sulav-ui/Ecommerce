package com.ecommerce.dto;

import java.util.List;

import com.ecommerce.enums.SettingKey;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BulkUpdateSettingsRequest {

    @NotEmpty(
            message = "At least one setting is required"
    )
    @Size(
            max = 32,
            message = "Cannot update more than 32 settings at once"
    )
    private List<@NotNull @Valid SettingUpdate> settings;


    // ==========================================
    // INDIVIDUAL SETTING UPDATE
    // ==========================================

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettingUpdate {

        @NotNull(message = "Setting key is required")
        private SettingKey settingKey;

        @NotBlank(message = "Setting value is required")
        @Size(
                max = 1000,
                message = "Setting value cannot exceed 1000 characters"
        )
        private String settingValue;

        @NotNull(message = "Setting version is required")
        @PositiveOrZero(
                message = "Setting version cannot be negative"
        )
        private Long version;
    }
}