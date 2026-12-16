package com.ecommerce.service;

import java.net.URI;
import java.time.LocalDateTime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.ProductImageRequest;
import com.ecommerce.dto.ProductImageUpdateRequest;
import com.ecommerce.dto.ProductImageOrderRequest;
import com.ecommerce.dto.ProductImageResponse;

import com.ecommerce.entity.Product;
import com.ecommerce.entity.ProductImage;

import com.ecommerce.exception.ProductNotFoundException;

import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.ProductImageRepository;

import com.ecommerce.dto.StoredImageResponse;

import org.springframework.transaction.support.TransactionSynchronizationManager;


@Service
@Transactional(readOnly = true)
public class ProductImageService {


    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final int MAX_IMAGES_PER_PRODUCT = 10;

    private static final int MAX_IMAGE_URL_LENGTH = 1000;

    private static final int MAX_ALT_TEXT_LENGTH = 255;


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final ProductRepository productRepository;

    private final ProductImageRepository productImageRepository;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public ProductImageService(

            ProductRepository productRepository,

            ProductImageRepository productImageRepository
    ) {

        this.productRepository = productRepository;

        this.productImageRepository = productImageRepository;
    }


    // ==========================================
    // 4. ADD PRODUCT IMAGE
    // ==========================================

    @Transactional
    public ProductImageResponse addProductImage(

            Long productId,

            ProductImageRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Image request is required"
            );
        }

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        validateImageLimit(images);

        String imageUrl =
                validateImageUrl(
                        request.getImageUrl()
                );

        validateDuplicateImageUrl(
                images,
                imageUrl
        );

        String altText =
                normalizeAltText(
                        request.getAltText()
                );

        int displayOrder =
                resolveDisplayOrder(

                        request.getDisplayOrder(),

                        images.size()
                );

        boolean makePrimary =
                images.isEmpty()
                        || request.isPrimaryImage();

        ProductImage image =
                new ProductImage();

        image.setProduct(product);

        image.setImageUrl(imageUrl);

        image.setAltText(altText);

        image.setPrimaryImage(false);

        image.setDeleted(false);

        image.setDisplayOrder(displayOrder);

        images.add(
                displayOrder,
                image
        );

        normalizeDisplayOrders(images);

        if (makePrimary) {

            assignPrimaryImage(
                    images,
                    image
            );
        }

        ensurePrimaryImageExists(images);

        persistGallery(
                product,
                images
        );

        return mapToResponse(image);
    }
    
    
 // ==========================================
 // REGISTER UPLOADED PRODUCT IMAGE
 // ==========================================

 @Transactional
 public ProductImageResponse registerUploadedImage(

         Long productId,

         StoredImageResponse storedImage,

         String altText,

         boolean primaryImage,

         Integer displayOrder
 ) {

     if (storedImage == null

             || storedImage.getStorageKey() == null

             || storedImage.getStorageKey().isBlank()

             || storedImage.getImageUrl() == null

             || storedImage.getImageUrl().isBlank()) {

         throw new IllegalArgumentException(
                 "Stored image information is required"
         );
     }

     Product product =
             findProductForUpdate(productId);

     List<ProductImage> images =
             findImagesForUpdate(productId);

     validateImageLimit(images);

     validateDuplicateImageUrl(

             images,

             storedImage.getImageUrl()
     );

     if (productImageRepository.existsByStorageKey(
             storedImage.getStorageKey()
     )) {

         throw new ResponseStatusException(

                 HttpStatus.CONFLICT,

                 "Image storage key already exists"
         );
     }

     int position =
             resolveDisplayOrder(

                     displayOrder,

                     images.size()
             );

     boolean makePrimary =
             images.isEmpty() || primaryImage;

     ProductImage image =
             new ProductImage();

     image.setProduct(product);

     image.setImageUrl(
             storedImage.getImageUrl()
     );

     image.setStorageKey(
             storedImage.getStorageKey()
     );

     image.setOriginalFilename(
             storedImage.getOriginalFilename()
     );

     image.setContentType(
             storedImage.getContentType()
     );

     image.setFileSize(
             storedImage.getFileSize()
     );

     image.setAltText(
             normalizeAltText(altText)
     );

     image.setDisplayOrder(position);

     image.setPrimaryImage(false);

     image.setDeleted(false);

     images.add(
             position,
             image
     );

     normalizeDisplayOrders(images);

     if (makePrimary) {

         assignPrimaryImage(
                 images,
                 image
         );
     }

     ensurePrimaryImageExists(images);

     persistGallery(
             product,
             images
     );

     return mapToResponse(image);
 }


    // ==========================================
    // 5. GET PRODUCT IMAGES - ADMIN
    // ==========================================

    public List<ProductImageResponse> getProductImages(
            Long productId
    ) {

        findProductOrThrow(productId);

        return productImageRepository

                .findByProductIdAndDeletedFalseOrderByDisplayOrderAscIdAsc(
                        productId
                )

                .stream()

                .map(this::mapToResponse)

                .toList();
    }


    // ==========================================
    // 6. GET PRODUCT IMAGE BY ID - ADMIN
    // ==========================================

    public ProductImageResponse getProductImageById(

            Long productId,

            Long imageId
    ) {

        findProductOrThrow(productId);

        validateId(
                imageId,
                "Image ID"
        );

        ProductImage image =
                productImageRepository

                        .findByIdAndProductIdAndDeletedFalse(
                                imageId,
                                productId
                        )

                        .orElseThrow(() ->
                                imageNotFound()
                        );

        return mapToResponse(image);
    }


    // ==========================================
    // 7. GET PUBLIC PRODUCT IMAGES
    // ==========================================

    public List<ProductImageResponse>
            getPublicProductImages(
                    Long productId
            ) {

        findPublicProductOrThrow(productId);

        return productImageRepository

                .findPublicImagesByProductId(
                        productId
                )

                .stream()

                .sorted(imageComparator())

                .map(this::mapToPublicResponse)

                .toList();
    }


    // ==========================================
    // 8. GET PRIMARY IMAGE - ADMIN
    // ==========================================

    public ProductImageResponse getPrimaryImage(
            Long productId
    ) {

        findProductOrThrow(productId);

        ProductImage image =
                productImageRepository

                        .findByProductIdAndPrimaryImageTrueAndDeletedFalse(
                                productId
                        )

                        .orElseThrow(() ->
                                imageNotFound()
                        );

        return mapToResponse(image);
    }


    // ==========================================
    // 9. GET PUBLIC PRIMARY IMAGE
    // ==========================================

    public ProductImageResponse getPublicPrimaryImage(
            Long productId
    ) {

        findPublicProductOrThrow(productId);

        ProductImage image =
                productImageRepository

                        .findPublicPrimaryImage(
                                productId
                        )

                        .orElseThrow(() ->
                                imageNotFound()
                        );

        return mapToPublicResponse(image);
    }


    // ==========================================
    // 10. UPDATE PRODUCT IMAGE
    // ==========================================

    @Transactional
    public ProductImageResponse updateProductImage(

            Long productId,

            Long imageId,

            ProductImageUpdateRequest request
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Image update request is required"
            );
        }

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        ProductImage image =
                findImageInGallery(
                        images,
                        imageId
                );

        // Update alternative text.
        if (request.getAltText() != null) {

            image.setAltText(

                    normalizeAltText(
                            request.getAltText()
                    )
            );
        }

        // Update display position.
        if (request.getDisplayOrder() != null) {

            int requestedPosition =
                    request.getDisplayOrder();

            if (requestedPosition < 0

                    || requestedPosition >= images.size()) {

                throw new IllegalArgumentException(
                        "Invalid image display order"
                );
            }

            images.remove(image);

            images.add(
                    requestedPosition,
                    image
            );
        }

        normalizeDisplayOrders(images);

        // Update primary image status.
        if (Boolean.TRUE.equals(
                request.getPrimaryImage()
        )) {

            assignPrimaryImage(
                    images,
                    image
            );

        } else if (

                Boolean.FALSE.equals(
                        request.getPrimaryImage()
                )

                && image.isPrimaryImage()
        ) {

            ProductImage replacement =
                    images.stream()

                            .filter(candidate ->
                                    candidate != image
                            )

                            .findFirst()

                            .orElseThrow(() ->

                                    new IllegalArgumentException(
                                            "The only product image "
                                            + "must remain primary"
                                    )
                            );

            assignPrimaryImage(
                    images,
                    replacement
            );
        }

        ensurePrimaryImageExists(images);

        persistGallery(
                product,
                images
        );

        return mapToResponse(image);
    }


    // ==========================================
    // 11. SET PRIMARY PRODUCT IMAGE
    // ==========================================

    @Transactional
    public ProductImageResponse setPrimaryImage(

            Long productId,

            Long imageId
    ) {

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        ProductImage image =
                findImageInGallery(
                        images,
                        imageId
                );

        assignPrimaryImage(
                images,
                image
        );

        persistGallery(
                product,
                images
        );

        return mapToResponse(image);
    }


    // ==========================================
    // 12. REORDER PRODUCT IMAGES
    // ==========================================

    @Transactional
    public List<ProductImageResponse> reorderImages(

            Long productId,

            ProductImageOrderRequest request
    ) {

        if (request == null

                || request.getImageIds() == null

                || request.getImageIds().isEmpty()) {

            throw new IllegalArgumentException(
                    "Image IDs are required"
            );
        }

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        List<Long> requestedIds =
                request.getImageIds();

        validateReorderRequest(

                images,

                requestedIds
        );

        Map<Long, ProductImage> imageMap =
                new HashMap<>();

        for (ProductImage image : images) {

            imageMap.put(
                    image.getId(),
                    image
            );
        }

        List<ProductImage> reorderedImages =
                new ArrayList<>();

        for (Long imageId : requestedIds) {

            reorderedImages.add(
                    imageMap.get(imageId)
            );
        }

        normalizeDisplayOrders(
                reorderedImages
        );

        ensurePrimaryImageExists(
                reorderedImages
        );

        persistGallery(

                product,

                reorderedImages
        );

        return reorderedImages

                .stream()

                .map(this::mapToResponse)

                .toList();
    }


    // ==========================================
    // 13. DELETE PRODUCT IMAGE
    // ==========================================

    @Transactional
    public void deleteProductImage(

            Long productId,

            Long imageId
    ) {

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        ProductImage image =
                findImageInGallery(
                        images,
                        imageId
                );

        image.softDelete();

        productImageRepository.saveAndFlush(
                image
        );

        images.remove(image);

        normalizeDisplayOrders(images);

        ensurePrimaryImageExists(images);

        persistGallery(
                product,
                images
        );
    }


    // ==========================================
    // 14. DELETE ALL PRODUCT IMAGES
    // ==========================================

    @Transactional
    public void deleteAllProductImages(
            Long productId
    ) {

        Product product =
                findProductForUpdate(productId);

        List<ProductImage> images =
                findImagesForUpdate(productId);

        for (ProductImage image : images) {

            image.softDelete();
        }

        productImageRepository.saveAllAndFlush(
                images
        );

        product.setImageUrl(null);

        productRepository.saveAndFlush(
                product
        );
    }


    // ==========================================
    // 15. COUNT PRODUCT IMAGES
    // ==========================================

    public long countProductImages(
            Long productId
    ) {

        findProductOrThrow(productId);

        return productImageRepository

                .countByProductIdAndDeletedFalse(
                        productId
                );
    }


    // ==========================================
    // 16. CHECK PRODUCT IMAGE LIMIT
    // ==========================================

    public boolean canAddMoreImages(
            Long productId
    ) {

        return countProductImages(productId)

                < MAX_IMAGES_PER_PRODUCT;
    }


    // ==========================================
    // 17. FIND PRODUCT
    // ==========================================

    private Product findProductOrThrow(
            Long productId
    ) {

        validateId(
                productId,
                "Product ID"
        );

        return productRepository

                .findByIdAndDeletedFalse(
                        productId
                )

                .orElseThrow(() ->

                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 18. FIND AND LOCK PRODUCT
    // ==========================================

    private Product findProductForUpdate(
            Long productId
    ) {

        validateId(
                productId,
                "Product ID"
        );

        return productRepository

                .findByIdAndDeletedFalseForUpdate(
                        productId
                )

                .orElseThrow(() ->

                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 19. FIND PUBLIC PRODUCT
    // ==========================================

    private Product findPublicProductOrThrow(
            Long productId
    ) {

        validateId(
                productId,
                "Product ID"
        );

        return productRepository

                .findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                        productId
                )

                .orElseThrow(() ->

                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 20. FIND AND LOCK PRODUCT IMAGES
    // ==========================================

    private List<ProductImage> findImagesForUpdate(
            Long productId
    ) {

        List<ProductImage> images =
                new ArrayList<>(

                        productImageRepository
                                .findImagesForUpdate(
                                        productId
                                )
                );

        images.sort(
                imageComparator()
        );

        return images;
    }


    // ==========================================
    // 21. FIND IMAGE IN PRODUCT GALLERY
    // ==========================================

    private ProductImage findImageInGallery(

            List<ProductImage> images,

            Long imageId
    ) {

        validateId(
                imageId,
                "Image ID"
        );

        return images.stream()

                .filter(image ->

                        imageId.equals(
                                image.getId()
                        )
                )

                .findFirst()

                .orElseThrow(() ->
                        imageNotFound()
                );
    }


    // ==========================================
    // 22. VALIDATE IMAGE LIMIT
    // ==========================================

    private void validateImageLimit(
            List<ProductImage> images
    ) {

        if (images.size() >= MAX_IMAGES_PER_PRODUCT) {

            throw new ResponseStatusException(

                    HttpStatus.CONFLICT,

                    "A product cannot have more than "

                            + MAX_IMAGES_PER_PRODUCT

                            + " images"
            );
        }
    }


    // ==========================================
    // 23. VALIDATE DUPLICATE IMAGE URL
    // ==========================================

    private void validateDuplicateImageUrl(

            List<ProductImage> images,

            String imageUrl
    ) {

        boolean duplicate =
                images.stream()

                        .anyMatch(image ->

                                imageUrl.equals(
                                        image.getImageUrl()
                                )
                        );

        if (duplicate) {

            throw new ResponseStatusException(

                    HttpStatus.CONFLICT,

                    "Image URL already exists "
                            + "for this product"
            );
        }
    }


    // ==========================================
    // 24. VALIDATE IMAGE URL
    // ==========================================

    private String validateImageUrl(
            String imageUrl
    ) {

        if (imageUrl == null
                || imageUrl.isBlank()) {

            throw new IllegalArgumentException(
                    "Image URL is required"
            );
        }

        String normalizedUrl =
                imageUrl.trim();

        if (normalizedUrl.length()
                > MAX_IMAGE_URL_LENGTH) {

            throw new IllegalArgumentException(
                    "Image URL must not exceed "

                            + MAX_IMAGE_URL_LENGTH

                            + " characters"
            );
        }

        URI uri;

        try {

            uri = URI.create(normalizedUrl);

        } catch (IllegalArgumentException ex) {

            throw new IllegalArgumentException(
                    "Invalid image URL"
            );
        }

        String scheme = uri.getScheme();

        if (scheme == null

                || (

                        !scheme.equalsIgnoreCase("https")

                        && !scheme.equalsIgnoreCase("http")
                )) {

            throw new IllegalArgumentException(
                    "Only HTTP and HTTPS image URLs "
                            + "are supported"
            );
        }

        if (uri.getHost() == null

                || uri.getUserInfo() != null

                || uri.getFragment() != null) {

            throw new IllegalArgumentException(
                    "Invalid image URL"
            );
        }

        return normalizedUrl;
    }


    // ==========================================
    // 25. NORMALIZE ALTERNATIVE TEXT
    // ==========================================

    private String normalizeAltText(
            String altText
    ) {

        if (altText == null
                || altText.isBlank()) {

            return null;
        }

        String normalizedText =
                altText.trim();

        if (normalizedText.length()
                > MAX_ALT_TEXT_LENGTH) {

            throw new IllegalArgumentException(
                    "Alternative text must not exceed "

                            + MAX_ALT_TEXT_LENGTH

                            + " characters"
            );
        }

        return normalizedText;
    }


    // ==========================================
    // 26. RESOLVE DISPLAY ORDER
    // ==========================================

    private int resolveDisplayOrder(

            Integer requestedOrder,

            int currentImageCount
    ) {

        if (requestedOrder == null) {

            return currentImageCount;
        }

        if (requestedOrder < 0

                || requestedOrder > currentImageCount) {

            throw new IllegalArgumentException(
                    "Display order must be between 0 and "

                            + currentImageCount
            );
        }

        return requestedOrder;
    }


    // ==========================================
    // 27. NORMALIZE IMAGE DISPLAY ORDERS
    // ==========================================

    private void normalizeDisplayOrders(
            List<ProductImage> images
    ) {

        for (int index = 0;

                index < images.size();

                index++) {

            images.get(index)

                    .setDisplayOrder(index);
        }
    }


    // ==========================================
    // 28. ASSIGN PRIMARY IMAGE
    // ==========================================

    private void assignPrimaryImage(

            List<ProductImage> images,

            ProductImage selectedImage
    ) {

        for (ProductImage image : images) {

            if (image == selectedImage) {

                image.markAsPrimary();

            } else {

                image.removePrimaryStatus();
            }
        }
    }


    // ==========================================
    // 29. ENSURE PRIMARY IMAGE EXISTS
    // ==========================================

    private void ensurePrimaryImageExists(
            List<ProductImage> images
    ) {

        if (images.isEmpty()) {

            return;
        }

        ProductImage primaryImage =
                images.stream()

                        .filter(
                                ProductImage::isPrimaryImage
                        )

                        .findFirst()

                        .orElse(
                                images.get(0)
                        );

        assignPrimaryImage(
                images,
                primaryImage
        );
    }


    // ==========================================
    // 30. SYNCHRONIZE LEGACY PRODUCT IMAGE URL
    // ==========================================

    private void synchronizeProductImageUrl(

            Product product,

            List<ProductImage> images
    ) {

        String primaryImageUrl =
                images.stream()

                        .filter(
                                ProductImage::isPrimaryImage
                        )

                        .map(
                                ProductImage::getImageUrl
                        )

                        .findFirst()

                        .orElse(null);

        product.setImageUrl(
                primaryImageUrl
        );
    }


    // ==========================================
    // 31. PERSIST PRODUCT GALLERY
    // ==========================================

    private void persistGallery(

            Product product,

            List<ProductImage> images
    ) {

        // Clear primary status before assigning it again.
        // This supports a future database uniqueness constraint.

        ProductImage selectedPrimary =
                images.stream()

                        .filter(
                                ProductImage::isPrimaryImage
                        )

                        .findFirst()

                        .orElse(null);

        for (ProductImage image : images) {

            image.removePrimaryStatus();
        }

        productImageRepository.saveAllAndFlush(
                images
        );

        if (selectedPrimary != null) {

            selectedPrimary.markAsPrimary();

            productImageRepository.saveAndFlush(
                    selectedPrimary
            );
        }

        synchronizeProductImageUrl(

                product,

                images
        );

        productRepository.saveAndFlush(
                product
        );
    }


    // ==========================================
    // 32. VALIDATE REORDER REQUEST
    // ==========================================

    private void validateReorderRequest(

            List<ProductImage> images,

            List<Long> requestedIds
    ) {

        if (requestedIds.size()
                != images.size()) {

            throw new IllegalArgumentException(
                    "Reorder request must contain "
                            + "all current product image IDs"
            );
        }

        for (Long imageId : requestedIds) {

            validateId(
                    imageId,
                    "Image ID"
            );
        }

        Set<Long> uniqueIds =
                new HashSet<>(
                        requestedIds
                );

        if (uniqueIds.size()
                != requestedIds.size()) {

            throw new IllegalArgumentException(
                    "Duplicate image IDs are not allowed"
            );
        }

        Set<Long> existingIds =
                new HashSet<>();

        for (ProductImage image : images) {

            existingIds.add(
                    image.getId()
            );
        }

        if (!existingIds.equals(uniqueIds)) {

            throw new IllegalArgumentException(
                    "One or more images do not belong "
                            + "to this product"
            );
        }
    }


    // ==========================================
    // 33. IMAGE SORTING COMPARATOR
    // ==========================================

    private Comparator<ProductImage> imageComparator() {

        return Comparator

                .comparingInt(
                        ProductImage::getDisplayOrder
                )

                .thenComparing(
                        ProductImage::getId,

                        Comparator.nullsLast(
                                Comparator.naturalOrder()
                        )
                );
    }


    // ==========================================
    // 34. MAP ADMINISTRATOR IMAGE RESPONSE
    // ==========================================

    private ProductImageResponse mapToResponse(
            ProductImage image
    ) {

        ProductImageResponse response =
                new ProductImageResponse();

        response.setId(
                image.getId()
        );

        response.setProductId(
                image.getProduct().getId()
        );

        response.setImageUrl(
                image.getImageUrl()
        );

        response.setOriginalFilename(
                image.getOriginalFilename()
        );

        response.setContentType(
                image.getContentType()
        );

        response.setFileSize(
                image.getFileSize()
        );

        response.setAltText(
                image.getAltText()
        );

        response.setPrimaryImage(
                image.isPrimaryImage()
        );

        response.setDisplayOrder(
                image.getDisplayOrder()
        );

        response.setUploadedImage(
                image.isUploadedImage()
        );

        response.setDeleted(
                image.isDeleted()
        );

        response.setDeletedAt(
                image.getDeletedAt()
        );

        response.setCreatedAt(
                image.getCreatedAt()
        );

        response.setUpdatedAt(
                image.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 35. MAP PUBLIC IMAGE RESPONSE
    // ==========================================

    private ProductImageResponse mapToPublicResponse(
            ProductImage image
    ) {

        ProductImageResponse response =
                new ProductImageResponse();

        response.setId(
                image.getId()
        );

        response.setProductId(
                image.getProduct().getId()
        );

        response.setImageUrl(
                image.getImageUrl()
        );

        response.setAltText(
                image.getAltText()
        );

        response.setPrimaryImage(
                image.isPrimaryImage()
        );

        response.setDisplayOrder(
                image.getDisplayOrder()
        );

        response.setUploadedImage(
                image.isUploadedImage()
        );

        return response;
    }


    // ==========================================
    // 36. IMAGE NOT FOUND EXCEPTION
    // ==========================================

    private ResponseStatusException imageNotFound() {

        return new ResponseStatusException(

                HttpStatus.NOT_FOUND,

                "Product image not found"
        );
    }


    // ==========================================
    // 37. VALIDATE ID
    // ==========================================

    private void validateId(

            Long id,

            String fieldName
    ) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(

                    fieldName

                            + " must be positive"
            );
        }
    }

}