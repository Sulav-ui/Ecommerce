package com.ecommerce.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductImageResponse {


    private Long id;


    private Long productId;


    private String imageUrl;


    private String originalFilename;


    private String contentType;


    private Long fileSize;


    private String altText;


    private boolean primaryImage;


    private int displayOrder;


    private boolean uploadedImage;


    private boolean deleted;


    private LocalDateTime deletedAt;


    private LocalDateTime createdAt;


    private LocalDateTime updatedAt;

}