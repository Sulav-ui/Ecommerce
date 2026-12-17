package com.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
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
public class UpdateApplicationSettingRequest {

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