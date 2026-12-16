package com.ecommerce.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StoredImageResponse {

    private String storageKey;

    private String imageUrl;

    private String originalFilename;

    private String contentType;

    private Long fileSize;

    private Integer width;

    private Integer height;

}