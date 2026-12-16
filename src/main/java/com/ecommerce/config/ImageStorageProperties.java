package com.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "image.storage")
public class ImageStorageProperties {

    @NotBlank
    private String uploadDirectory = "uploads/products";

    @Min(1)
    private long maxFileSize = 5242880;

    @Min(1)
    private int maxWidth = 4096;

    @Min(1)
    private int maxHeight = 4096;

    @NotBlank
    private String publicBasePath =
            "/api/products/images/content";

}