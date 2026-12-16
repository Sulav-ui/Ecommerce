package com.ecommerce.service;

import org.springframework.core.io.Resource;

import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.dto.StoredImageResponse;


public interface ImageStorageService {

    // Store an uploaded image
    StoredImageResponse store(
            MultipartFile file
    );

    // Retrieve an existing image
    Resource load(
            String storageKey
    );

    // Delete an image from storage
    void delete(
            String storageKey
    );

    // Check whether an image exists
    boolean exists(
            String storageKey
    );

}