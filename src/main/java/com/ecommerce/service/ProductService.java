package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.dto.ProductFilterRequest;
import com.ecommerce.dto.ProductDiscountRequest;
import com.ecommerce.dto.ProductPricingResponse;
import com.ecommerce.dto.ProductRatingSummary;
import com.ecommerce.dto.ProductAvailabilityResponse;
import com.ecommerce.dto.ProductImageResponse;

import com.ecommerce.entity.Product;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.ProductImage;

import com.ecommerce.enums.ReviewStatus;

import com.ecommerce.exception.CategoryNotFoundException;
import com.ecommerce.exception.DuplicateSkuException;
import com.ecommerce.exception.InactiveCategoryException;
import com.ecommerce.exception.ProductNotFoundException;

import com.ecommerce.projection.catalog.ProductRatingProjection;
import com.ecommerce.projection.catalog.ProductInventoryProjection;

import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.repository.ReviewRepository;
import com.ecommerce.repository.InventoryRepository;
import com.ecommerce.repository.ProductImageRepository;

import com.ecommerce.specification.ProductSpecification;

@Service
@Transactional(readOnly = true)
public class ProductService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final int MAX_PAGE_SIZE = 100;


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final ProductRepository productRepository;

    private final CategoryRepository categoryRepository;

    private final ReviewRepository reviewRepository;

    private final InventoryRepository inventoryRepository;

    private final ProductImageRepository productImageRepository;

    private final ProductPricingService productPricingService;

    private final ApplicationSettingService applicationSettingService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ReviewRepository reviewRepository,
            InventoryRepository inventoryRepository,
            ProductImageRepository productImageRepository,
            ProductPricingService productPricingService,
            ApplicationSettingService applicationSettingService
    ) {

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.reviewRepository = reviewRepository;
        this.inventoryRepository = inventoryRepository;
        this.productImageRepository = productImageRepository;
        this.productPricingService = productPricingService;
        this.applicationSettingService = applicationSettingService;
    }


    // ==========================================
    // 4. CREATE PRODUCT
    // ==========================================

    @Transactional
    public ProductResponse createProduct(
            ProductRequest request
    ) {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        validateProductRequest(request, null, settings);

        String sku = normalizeSku(request.getSku());

        if (productRepository.existsBySkuIgnoreCase(sku)) {

            throw new DuplicateSkuException(
                    "Product SKU already exists"
            );
        }

        Category category =
                findActiveCategoryForUpdate(
                        request.getCategoryId()
                );

        Product product = new Product();

        mapRequestToEntity(
                request,
                product,
                category
        );

        applyDiscountConfiguration(
                request,
                product,
                settings
        );

        product.setActive(true);
        product.setDeleted(false);

        Product savedProduct;

        try {

            savedProduct =
                    productRepository.saveAndFlush(product);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateSkuException(
                    "Product could not be created due to "
                            + "a data constraint conflict"
            );
        }

        return mapToResponse(
                savedProduct,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 5. UPDATE PRODUCT
    // ==========================================

    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductRequest request
    ) {

        Product product =
                findProductForUpdate(id);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        validateProductRequest(
                request,
                product,
                settings
        );

        String sku =
                normalizeSku(request.getSku());

        if (productRepository
                .existsBySkuIgnoreCaseAndIdNot(sku, id)) {

            throw new DuplicateSkuException(
                    "Product SKU already exists"
            );
        }

        Category category =
                findActiveCategoryForUpdate(
                        request.getCategoryId()
                );

        mapRequestToEntity(
                request,
                product,
                category
        );

        applyDiscountConfiguration(
                request,
                product,
                settings
        );

        Product updatedProduct;

        try {

            updatedProduct =
                    productRepository.saveAndFlush(product);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateSkuException(
                    "Product could not be updated due to "
                            + "a data constraint conflict"
            );
        }

        return mapToResponse(
                updatedProduct,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 6. GET ALL PRODUCTS - ADMIN
    // ==========================================

    public Page<ProductResponse> getAllProducts(
            Pageable pageable
    ) {

        validatePageable(pageable);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository.findByDeletedFalse(
                        pageable
                );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 7. GET PRODUCT BY ID - ADMIN
    // ==========================================

    public ProductResponse getProductById(Long id) {

        Product product =
                findProductOrThrow(id);

        return mapToResponse(product);
    }


    // ==========================================
    // 8. GET PRODUCTS BY CATEGORY - ADMIN
    // ==========================================

    public Page<ProductResponse> getProductsByCategory(
            Long categoryId,
            Pageable pageable
    ) {

        validateId(categoryId, "Category ID");
        validatePageable(pageable);

        categoryRepository
                .findByIdAndDeletedFalse(categoryId)

                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found"
                        )
                );

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository
                        .findByCategoryIdAndDeletedFalse(
                                categoryId,
                                pageable
                        );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 9. ACTIVATE PRODUCT
    // ==========================================

    @Transactional
    public ProductResponse activateProduct(Long id) {

        Product product =
                findProductForUpdate(id);

        findActiveCategoryForUpdate(
                product.getCategory().getId()
        );

        if (product.isActive()) {

            return mapToResponse(product);
        }

        product.setActive(true);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }


    // ==========================================
    // 10. DEACTIVATE PRODUCT
    // ==========================================

    @Transactional
    public ProductResponse deactivateProduct(Long id) {

        Product product =
                findProductForUpdate(id);

        if (!product.isActive()) {

            return mapToResponse(product);
        }

        product.setActive(false);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }


    // ==========================================
    // 11. SOFT DELETE PRODUCT
    // ==========================================

    @Transactional
    public void deleteProduct(Long id) {

        Product product =
                findProductForUpdate(id);

        product.setActive(false);
        product.setDeleted(true);
        product.setDeletedAt(LocalDateTime.now());

        productRepository.saveAndFlush(product);
    }


    // ==========================================
    // 12. GET ACTIVE PRODUCTS - PUBLIC
    // ==========================================

    public Page<ProductResponse> getActiveProducts(
            Pageable pageable
    ) {

        validatePageable(pageable);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository
                        .findByActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                                pageable
                        );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 13. GET ACTIVE PRODUCT BY ID - PUBLIC
    // ==========================================

    public ProductResponse getActiveProductById(Long id) {

        validateId(id, "Product ID");

        Product product =
                productRepository
                        .findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                                id
                        )

                        .orElseThrow(() ->
                                new ProductNotFoundException(
                                        "Product not found"
                                )
                        );

        return mapToResponse(product);
    }


    // ==========================================
    // 14. GET ACTIVE PRODUCTS BY CATEGORY
    // ==========================================

    public Page<ProductResponse> getActiveProductsByCategory(
            Long categoryId,
            Pageable pageable
    ) {

        validatePageable(pageable);
        validatePublicCategory(categoryId);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository
                        .findByCategoryIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                                categoryId,
                                pageable
                        );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 15. EXISTING PRODUCT SEARCH
    // ==========================================

    public Page<ProductResponse> searchProducts(
            String keyword,
            Long categoryId,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {

        validatePageable(pageable);

        validateSearchParameters(
                keyword,
                categoryId,
                brand,
                minPrice,
                maxPrice
        );

        if (categoryId != null) {

            validatePublicCategory(categoryId);
        }

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        LocalDateTime currentTime =
                LocalDateTime.now();

        Specification<Product> specification =
                ProductSpecification.isAvailable()

                        .and(
                                ProductSpecification
                                        .hasKeyword(keyword)
                        )

                        .and(
                                ProductSpecification
                                        .hasCategory(categoryId)
                        )

                        .and(
                                ProductSpecification
                                        .hasBrand(brand)
                        )

                        .and(
                                ProductSpecification
                                        .hasMinEffectivePrice(
                                                minPrice,
                                                currentTime,
                                                settings
                                        )
                        )

                        .and(
                                ProductSpecification
                                        .hasMaxEffectivePrice(
                                                maxPrice,
                                                currentTime,
                                                settings
                                        )
                        );

        Page<Product> products =
                productRepository.findAll(
                        specification,
                        pageable
                );

        return mapProductPage(
                products,
                currentTime,
                settings
        );
    }


    // ==========================================
    // 16. ADVANCED PRODUCT SEARCH
    // ==========================================

    public Page<ProductResponse> searchProducts(
            ProductFilterRequest filter
    ) {

        if (filter == null) {

            throw new IllegalArgumentException(
                    "Product filters are required"
            );
        }

        validatePagination(
                filter.getPage(),
                filter.getSize()
        );

        validateSearchParameters(
                filter.getKeyword(),
                filter.getCategoryId(),
                filter.getBrand(),
                filter.getMinPrice(),
                filter.getMaxPrice()
        );

        if (filter.getCategoryId() != null) {

            validatePublicCategory(
                    filter.getCategoryId()
            );
        }

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        LocalDateTime currentTime =
                LocalDateTime.now();

        Specification<Product> specification =
                ProductSpecification.withFilters(
                        filter,
                        currentTime,
                        settings
                );

        // Sorting is handled by ProductSpecification.

        Pageable pageable =
                PageRequest.of(
                        filter.getPage(),
                        filter.getSize()
                );

        Page<Product> products =
                productRepository.findAll(
                        specification,
                        pageable
                );

        return mapProductPage(
                products,
                currentTime,
                settings
        );
    }


    // ==========================================
    // 17. GET PRODUCTS BY ACTIVE STATUS
    // ==========================================

    public Page<ProductResponse> getProductsByStatus(
            boolean active,
            Pageable pageable
    ) {

        validatePageable(pageable);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository
                        .findByActiveAndDeletedFalse(
                                active,
                                pageable
                        );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 18. GET SOFT-DELETED PRODUCTS
    // ==========================================

    public Page<ProductResponse> getDeletedProducts(
            Pageable pageable
    ) {

        validatePageable(pageable);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Product> products =
                productRepository.findByDeletedTrue(
                        pageable
                );

        return mapProductPage(
                products,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 19. GET PRODUCT BY SKU - ADMIN
    // ==========================================

    public ProductResponse getProductBySku(String sku) {

        String normalizedSku =
                normalizeSku(sku);

        Product product =
                productRepository
                        .findBySkuIgnoreCaseAndDeletedFalse(
                                normalizedSku
                        )

                        .orElseThrow(() ->
                                new ProductNotFoundException(
                                        "Product not found"
                                )
                        );

        return mapToResponse(product);
    }


    // ==========================================
    // 20. UPDATE PRODUCT DISCOUNT
    // ==========================================

    @Transactional
    public ProductResponse updateProductDiscount(
            Long productId,
            ProductDiscountRequest request
    ) {

        if (request == null
                || request.getDiscountPercentage() == null
                || request.getDiscountActive() == null) {

            throw new IllegalArgumentException(
                    "Discount percentage and active status "
                            + "are required"
            );
        }

        Product product =
                findProductForUpdate(productId);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        productPricingService.validateDiscountConfiguration(
                request.getDiscountPercentage(),
                request.getDiscountActive(),
                request.getDiscountStartDate(),
                request.getDiscountEndDate(),
                settings
        );

        product.setDiscountPercentage(
                request.getDiscountPercentage()
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        )
        );

        product.setDiscountActive(
                request.getDiscountActive()
        );

        product.setDiscountStartDate(
                request.getDiscountStartDate()
        );

        product.setDiscountEndDate(
                request.getDiscountEndDate()
        );

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(
                updatedProduct,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 21. ACTIVATE PRODUCT DISCOUNT
    // ==========================================

    @Transactional
    public ProductResponse activateProductDiscount(
            Long productId
    ) {

        Product product =
                findProductForUpdate(productId);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        productPricingService.validateDiscountConfiguration(
                product.getDiscountPercentage(),
                true,
                product.getDiscountStartDate(),
                product.getDiscountEndDate(),
                settings
        );

        product.setDiscountActive(true);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(
                updatedProduct,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 22. DEACTIVATE PRODUCT DISCOUNT
    // ==========================================

    @Transactional
    public ProductResponse deactivateProductDiscount(
            Long productId
    ) {

        Product product =
                findProductForUpdate(productId);

        product.setDiscountActive(false);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }


    // ==========================================
    // 23. REMOVE PRODUCT DISCOUNT
    // ==========================================

    @Transactional
    public ProductResponse removeProductDiscount(
            Long productId
    ) {

        Product product =
                findProductForUpdate(productId);

        product.setDiscountPercentage(ZERO);
        product.setDiscountActive(false);
        product.setDiscountStartDate(null);
        product.setDiscountEndDate(null);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }


    // ==========================================
    // 24. GET PRODUCT PRICING - PUBLIC
    // ==========================================

    public ProductPricingResponse getProductPricing(
            Long productId
    ) {

        validateId(productId, "Product ID");

        Product product =
                productRepository
                        .findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                                productId
                        )

                        .orElseThrow(() ->
                                new ProductNotFoundException(
                                        "Product not found"
                                )
                        );

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return mapPricing(
                product,
                LocalDateTime.now(),
                settings
        );
    }


    // ==========================================
    // 25. GET AVAILABLE BRANDS
    // ==========================================

    public List<String> getAvailableBrands() {

        return productRepository.findAvailableBrands();
    }


    // ==========================================
    // 26. GET AVAILABLE BRANDS BY CATEGORY
    // ==========================================

    public List<String> getAvailableBrandsByCategory(
            Long categoryId
    ) {

        validatePublicCategory(categoryId);

        return productRepository
                .findAvailableBrandsByCategoryId(
                        categoryId
                );
    }


    // ==========================================
    // 27. MAP PRODUCT REQUEST TO ENTITY
    // ==========================================

    private void mapRequestToEntity(
            ProductRequest request,
            Product product,
            Category category
    ) {

        product.setName(
                request.getName().trim()
        );

        product.setSku(
                normalizeSku(request.getSku())
        );

        product.setDescription(
                normalizeOptionalText(
                        request.getDescription()
                )
        );

        product.setPrice(
                request.getPrice().setScale(
                        2,
                        RoundingMode.HALF_UP
                )
        );

        product.setBrand(
                normalizeOptionalText(
                        request.getBrand()
                )
        );

        // Preserve the primary gallery image when
        // the product already has managed images.

        if (product.getId() == null

                || !productImageRepository
                        .existsByProductIdAndDeletedFalse(
                                product.getId()
                        )) {

            product.setImageUrl(
                    normalizeOptionalText(
                            request.getImageUrl()
                    )
            );
        }

        product.setCategory(category);
    }


    // ==========================================
    // 28. APPLY DISCOUNT CONFIGURATION
    // ==========================================

    private void applyDiscountConfiguration(
            ProductRequest request,
            Product product,
            ApplicationSettingSnapshot settings
    ) {

        BigDecimal existingPercentage =
                product.getDiscountPercentage() == null

                        ? ZERO

                        : product.getDiscountPercentage();

        BigDecimal discountPercentage =
                request.getDiscountPercentage() != null

                        ? request.getDiscountPercentage()

                        : existingPercentage;

        boolean discountActive =
                request.getDiscountActive() != null

                        ? request.getDiscountActive()

                        : product.isDiscountActive();

        LocalDateTime discountStartDate =
                request.getDiscountStartDate() != null

                        ? request.getDiscountStartDate()

                        : product.getDiscountStartDate();

        LocalDateTime discountEndDate =
                request.getDiscountEndDate() != null

                        ? request.getDiscountEndDate()

                        : product.getDiscountEndDate();

        boolean percentageChanged =
                discountPercentage.compareTo(
                        existingPercentage
                ) != 0;

        boolean activeStatusChanged =
                discountActive
                        != product.isDiscountActive();

        boolean scheduleChanged =
                !Objects.equals(
                        discountStartDate,
                        product.getDiscountStartDate()
                )

                || !Objects.equals(
                        discountEndDate,
                        product.getDiscountEndDate()
                );

        boolean discountConfigurationChanged =
                percentageChanged
                        || activeStatusChanged
                        || scheduleChanged;

        // Allow an existing discount to be disabled
        // even if its stored percentage exceeds the
        // newly configured maximum.

        boolean deactivationOnly =
                product.getId() != null
                        && activeStatusChanged
                        && !discountActive
                        && !percentageChanged
                        && !scheduleChanged;

        // Validate new or changed configurations.
        // Preserve unchanged existing configurations.

        if (product.getId() == null

                || (discountConfigurationChanged
                        && !deactivationOnly)) {

            productPricingService
                    .validateDiscountConfiguration(
                            discountPercentage,
                            discountActive,
                            discountStartDate,
                            discountEndDate,
                            settings
                    );
        }

        product.setDiscountPercentage(
                discountPercentage.setScale(
                        2,
                        RoundingMode.HALF_UP
                )
        );

        product.setDiscountActive(discountActive);

        product.setDiscountStartDate(discountStartDate);

        product.setDiscountEndDate(discountEndDate);
    }


    // ==========================================
    // 29. MAP SINGLE PRODUCT RESPONSE
    // ==========================================

    private ProductResponse mapToResponse(
            Product product
    ) {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return mapToResponse(
                product,
                LocalDateTime.now(),
                settings
        );
    }


    private ProductResponse mapToResponse(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        ProductRatingProjection rating =
                reviewRepository
                        .findProductRatingSummary(
                                product.getId(),
                                ReviewStatus.APPROVED
                        )

                        .orElse(null);

        ProductInventoryProjection inventory =
                inventoryRepository
                        .findProductInventorySummary(
                                product.getId()
                        )

                        .orElse(null);

        List<ProductImage> images =
                productImageRepository
                        .findByProductIdAndDeletedFalseOrderByDisplayOrderAscIdAsc(
                                product.getId()
                        );

        return mapProductResponse(
                product,
                rating,
                inventory,
                images,
                currentTime,
                settings
        );
    }


    // ==========================================
    // 30. MAP PRODUCT PAGE USING BATCH QUERIES
    // ==========================================

    private Page<ProductResponse> mapProductPage(
            Page<Product> products,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        if (products.isEmpty()) {

            return products.map(product -> {

                throw new IllegalStateException(
                        "Unexpected product in empty page"
                );
            });
        }

        List<Long> productIds =
                products.getContent()

                        .stream()

                        .map(Product::getId)

                        .toList();

        Map<Long, ProductRatingProjection> ratingMap =
                loadProductRatings(productIds);

        Map<Long, ProductInventoryProjection> inventoryMap =
                loadProductInventory(productIds);

        Map<Long, List<ProductImage>> imageMap =
                loadProductImages(productIds);

        return products.map(product ->

                mapProductResponse(
                        product,
                        ratingMap.get(product.getId()),
                        inventoryMap.get(product.getId()),
                        imageMap.getOrDefault(
                                product.getId(),
                                List.of()
                        ),
                        currentTime,
                        settings
                )
        );
    }


    // ==========================================
    // 31. BATCH LOAD PRODUCT RATINGS
    // ==========================================

    private Map<Long, ProductRatingProjection>
            loadProductRatings(
                    List<Long> productIds
            ) {

        if (productIds.isEmpty()) {

            return Map.of();
        }

        return reviewRepository
                .findProductRatingSummaries(
                        productIds,
                        ReviewStatus.APPROVED
                )

                .stream()

                .collect(
                        Collectors.toMap(
                                ProductRatingProjection
                                        ::getProductId,

                                Function.identity()
                        )
                );
    }


    // ==========================================
    // 32. BATCH LOAD PRODUCT INVENTORY
    // ==========================================

    private Map<Long, ProductInventoryProjection>
            loadProductInventory(
                    List<Long> productIds
            ) {

        if (productIds.isEmpty()) {

            return Map.of();
        }

        return inventoryRepository
                .findProductInventorySummaries(
                        productIds
                )

                .stream()

                .collect(
                        Collectors.toMap(
                                ProductInventoryProjection
                                        ::getProductId,

                                Function.identity()
                        )
                );
    }


    // ==========================================
    // 33. BATCH LOAD PRODUCT IMAGES
    // ==========================================

    private Map<Long, List<ProductImage>>
            loadProductImages(
                    List<Long> productIds
            ) {

        if (productIds.isEmpty()) {

            return Map.of();
        }

        List<ProductImage> images =
                productImageRepository
                        .findImagesByProductIds(
                                productIds
                        );

        Map<Long, List<ProductImage>> imageMap =
                new HashMap<>();

        for (ProductImage image : images) {

            Long productId =
                    image.getProduct().getId();

            imageMap.computeIfAbsent(
                    productId,
                    key -> new ArrayList<>()
            ).add(image);
        }

        return imageMap;
    }


    // ==========================================
    // 34. BUILD COMPLETE PRODUCT RESPONSE
    // ==========================================

    private ProductResponse mapProductResponse(
            Product product,
            ProductRatingProjection rating,
            ProductInventoryProjection inventory,
            List<ProductImage> images,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        ProductResponse response =
                new ProductResponse();

        // Basic information

        response.setId(product.getId());

        response.setName(product.getName());

        response.setSku(product.getSku());

        response.setDescription(
                product.getDescription()
        );

        response.setBrand(product.getBrand());

        // Pricing information

        response.setPrice(
                product.getPrice()
        );

        response.setPricing(
                mapPricing(
                        product,
                        currentTime,
                        settings
                )
        );

        // Category information

        response.setCategoryId(
                product.getCategory().getId()
        );

        response.setCategoryName(
                product.getCategory().getName()
        );

        // Rating information

        response.setRating(
                mapRating(rating)
        );

        // Inventory information

        response.setAvailability(
                mapAvailability(
                        product,
                        inventory
                )
        );

        // Product images

        populateProductImages(
                response,
                product,
                images
        );

        // Product status

        response.setActive(product.isActive());

        response.setDeleted(product.isDeleted());

        // Audit fields

        response.setCreatedAt(
                product.getCreatedAt()
        );

        response.setUpdatedAt(
                product.getUpdatedAt()
        );

        response.setDeletedAt(
                product.getDeletedAt()
        );

        return response;
    }


    // ==========================================
    // 35. MAP PRODUCT PRICING
    // ==========================================

    private ProductPricingResponse mapPricing(
            Product product,
            LocalDateTime currentTime,
            ApplicationSettingSnapshot settings
    ) {

        ProductPricingResponse response =
                new ProductPricingResponse();

        BigDecimal originalPrice =
                productPricingService
                        .getOriginalPrice(product);

        BigDecimal effectiveDiscountPercentage =
                productPricingService
                        .getEffectiveDiscountPercentage(
                                product,
                                currentTime,
                                settings
                        );

        BigDecimal discountAmount =
                productPricingService
                        .calculateDiscountAmount(
                                product,
                                currentTime,
                                settings
                        );

        BigDecimal effectivePrice =
                originalPrice.subtract(discountAmount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        response.setOriginalPrice(
                originalPrice
        );

        response.setEffectivePrice(
                effectivePrice
        );

        response.setDiscountPercentage(
                effectiveDiscountPercentage
        );

        response.setDiscountAmount(
                discountAmount
        );

        // Stored product-level activation status.

        response.setDiscountActive(
                product.isDiscountActive()
        );

        // Effective discount after applying
        // global settings and discount schedule.

        response.setDiscountEffective(
                effectiveDiscountPercentage.signum() > 0
        );

        response.setDiscountStartDate(
                product.getDiscountStartDate()
        );

        response.setDiscountEndDate(
                product.getDiscountEndDate()
        );

        response.setCurrency(
                settings.getCurrency()
        );

        return response;
    }


    // ==========================================
    // 36. MAP PRODUCT RATING
    // ==========================================

    private ProductRatingSummary mapRating(
            ProductRatingProjection rating
    ) {

        ProductRatingSummary response =
                new ProductRatingSummary();

        if (rating == null
                || rating.getTotalReviews() == null
                || rating.getTotalReviews() == 0) {

            response.setAverageRating(ZERO);

            response.setTotalReviews(0L);

            response.setHasReviews(false);

            return response;
        }

        BigDecimal averageRating =
                rating.getAverageRating() == null

                        ? ZERO

                        : BigDecimal.valueOf(
                                rating.getAverageRating()
                        )

                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        response.setAverageRating(averageRating);

        response.setTotalReviews(
                rating.getTotalReviews()
        );

        response.setHasReviews(true);

        return response;
    }


    // ==========================================
    // 37. MAP PRODUCT AVAILABILITY
    // ==========================================

    private ProductAvailabilityResponse mapAvailability(
            Product product,
            ProductInventoryProjection inventory
    ) {

        ProductAvailabilityResponse response =
                new ProductAvailabilityResponse();

        boolean productAvailable =
                isProductAvailable(product);

        int availableQuantity = 0;

        int lowStockThreshold = 0;

        if (inventory != null) {

            availableQuantity =
                    inventory.getAvailableQuantity() == null

                            ? 0

                            : Math.max(
                                    0,
                                    inventory.getAvailableQuantity()
                            );

            lowStockThreshold =
                    inventory.getLowStockThreshold() == null

                            ? 0

                            : inventory.getLowStockThreshold();
        }

        boolean inStock =
                availableQuantity > 0;

        boolean lowStock =
                inStock

                        && availableQuantity
                                <= lowStockThreshold;

        String stockStatus;

        if (!inStock) {

            stockStatus = "OUT_OF_STOCK";

        } else if (lowStock) {

            stockStatus = "LOW_STOCK";

        } else {

            stockStatus = "IN_STOCK";
        }

        response.setAvailableQuantity(
                availableQuantity
        );

        response.setStockStatus(stockStatus);

        response.setInStock(inStock);

        response.setLowStock(lowStock);

        response.setProductAvailable(
                productAvailable
        );

        response.setCanAddToCart(
                productAvailable && inStock
        );

        return response;
    }


    // ==========================================
    // 38. POPULATE PRODUCT IMAGES
    // ==========================================

    private void populateProductImages(
            ProductResponse response,
            Product product,
            List<ProductImage> images
    ) {

        List<ProductImageResponse> imageResponses =
                images.stream()

                        .filter(image ->
                                !image.isDeleted()
                        )

                        .sorted(
                                java.util.Comparator
                                        .comparingInt(
                                                ProductImage
                                                        ::getDisplayOrder
                                        )

                                        .thenComparing(
                                                ProductImage::getId
                                        )
                        )

                        .map(this::mapImageResponse)

                        .toList();

        response.setImages(imageResponses);

        ProductImageResponse primaryImage =
                imageResponses.stream()

                        .filter(
                                ProductImageResponse
                                        ::isPrimaryImage
                        )

                        .findFirst()

                        .orElse(null);

        if (primaryImage == null
                && !imageResponses.isEmpty()) {

            primaryImage =
                    imageResponses.get(0);
        }

        response.setPrimaryImage(primaryImage);

        if (primaryImage != null) {

            response.setImageUrl(
                    primaryImage.getImageUrl()
            );

        } else {

            response.setImageUrl(
                    product.getImageUrl()
            );
        }
    }


    // ==========================================
    // 39. MAP PRODUCT IMAGE RESPONSE
    // ==========================================

    private ProductImageResponse mapImageResponse(
            ProductImage image
    ) {

        ProductImageResponse response =
                new ProductImageResponse();

        response.setId(image.getId());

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

        response.setDeleted(
                image.isDeleted()
        );

        // Internal upload metadata is intentionally
        // omitted from general catalog responses.

        return response;
    }


    // ==========================================
    // 40. FIND PRODUCT OR THROW
    // ==========================================

    private Product findProductOrThrow(Long id) {

        validateId(id, "Product ID");

        return productRepository
                .findByIdAndDeletedFalse(id)

                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 41. FIND AND LOCK PRODUCT
    // ==========================================

    private Product findProductForUpdate(Long id) {

        validateId(id, "Product ID");

        return productRepository
                .findByIdAndDeletedFalseForUpdate(id)

                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 42. FIND AND LOCK ACTIVE CATEGORY
    // ==========================================

    private Category findActiveCategoryForUpdate(
            Long categoryId
    ) {

        validateId(categoryId, "Category ID");

        Category category =
                categoryRepository
                        .findByIdAndDeletedFalseForUpdate(
                                categoryId
                        )

                        .orElseThrow(() ->
                                new CategoryNotFoundException(
                                        "Category not found"
                                )
                        );

        if (!category.isActive()) {

            throw new InactiveCategoryException(
                    "Cannot assign product to "
                            + "an inactive category"
            );
        }

        return category;
    }


    // ==========================================
    // 43. VALIDATE PUBLIC CATEGORY
    // ==========================================

    private void validatePublicCategory(
            Long categoryId
    ) {

        validateId(categoryId, "Category ID");

        categoryRepository
                .findByIdAndActiveTrueAndDeletedFalse(
                        categoryId
                )

                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found"
                        )
                );
    }


    // ==========================================
    // 44. CHECK PRODUCT AVAILABILITY
    // ==========================================

    private boolean isProductAvailable(
            Product product
    ) {

        return product.isActive()

                && !product.isDeleted()

                && product.getCategory() != null

                && product.getCategory().isActive()

                && !product.getCategory().isDeleted();
    }


    // ==========================================
    // 45. VALIDATE PRODUCT REQUEST
    // ==========================================

    private void validateProductRequest(
            ProductRequest request,
            Product existingProduct,
            ApplicationSettingSnapshot settings
    ) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Product request is required"
            );
        }

        if (request.getName() == null
                || request.getName().isBlank()) {

            throw new IllegalArgumentException(
                    "Product name is required"
            );
        }

        if (request.getName().trim().length() > 200) {

            throw new IllegalArgumentException(
                    "Product name must not exceed "
                            + "200 characters"
            );
        }

        normalizeSku(request.getSku());

        validateId(
                request.getCategoryId(),
                "Category ID"
        );

        if (request.getPrice() == null) {

            throw new IllegalArgumentException(
                    "Product price is required"
            );
        }

        // Always enforce the absolute technical
        // price constraints.

        if (request.getPrice().compareTo(
                new BigDecimal("0.01")
        ) < 0) {

            throw new IllegalArgumentException(
                    "Product price must be at least 0.01"
            );
        }

        if (request.getPrice().compareTo(
                new BigDecimal("9999999999.99")
        ) > 0) {

            throw new IllegalArgumentException(
                    "Product price exceeds maximum allowed value"
            );
        }

        if (request.getPrice()
                .stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Product price cannot have more "
                            + "than two decimal places"
            );
        }

        // Apply the configurable minimum price
        // only to new products or changed prices.

        boolean priceChanged =
                existingProduct == null

                        || existingProduct.getPrice() == null

                        || request.getPrice().compareTo(
                                existingProduct.getPrice()
                        ) != 0;

        if (priceChanged) {

            productPricingService.validatePrice(
                    request.getPrice(),
                    settings
            );
        }

        if (request.getDescription() != null
                && request.getDescription().length() > 2000) {

            throw new IllegalArgumentException(
                    "Description must not exceed "
                            + "2000 characters"
            );
        }

        if (request.getBrand() != null
                && request.getBrand().length() > 100) {

            throw new IllegalArgumentException(
                    "Brand must not exceed 100 characters"
            );
        }

        if (request.getImageUrl() != null
                && request.getImageUrl().length() > 1000) {

            throw new IllegalArgumentException(
                    "Image URL must not exceed "
                            + "1000 characters"
            );
        }
    }


    // ==========================================
    // 46. VALIDATE SEARCH PARAMETERS
    // ==========================================

    private void validateSearchParameters(
            String keyword,
            Long categoryId,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {

        if (keyword != null
                && keyword.length() > 200) {

            throw new IllegalArgumentException(
                    "Keyword must not exceed 200 characters"
            );
        }

        if (brand != null
                && brand.length() > 100) {

            throw new IllegalArgumentException(
                    "Brand must not exceed 100 characters"
            );
        }

        if (categoryId != null
                && categoryId <= 0) {

            throw new IllegalArgumentException(
                    "Category ID must be positive"
            );
        }

        if (minPrice != null
                && minPrice.signum() < 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot be negative"
            );
        }

        if (maxPrice != null
                && maxPrice.signum() < 0) {

            throw new IllegalArgumentException(
                    "Maximum price cannot be negative"
            );
        }

        if (minPrice != null
                && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot be greater "
                            + "than maximum price"
            );
        }
    }


    // ==========================================
    // 47. VALIDATE PAGEABLE
    // ==========================================

    private void validatePageable(
            Pageable pageable
    ) {

        if (pageable == null
                || pageable.isUnpaged()) {

            throw new IllegalArgumentException(
                    "Pagination is required"
            );
        }

        validatePagination(
                pageable.getPageNumber(),
                pageable.getPageSize()
        );
    }


    // ==========================================
    // 48. VALIDATE PAGINATION
    // ==========================================

    private void validatePagination(
            int page,
            int size
    ) {

        if (page < 0) {

            throw new IllegalArgumentException(
                    "Page number cannot be negative"
            );
        }

        if (size < 1
                || size > MAX_PAGE_SIZE) {

            throw new IllegalArgumentException(
                    "Page size must be between 1 and "
                            + MAX_PAGE_SIZE
            );
        }
    }


    // ==========================================
    // 49. VALIDATE ID
    // ==========================================

    private void validateId(
            Long id,
            String fieldName
    ) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(
                    fieldName + " must be positive"
            );
        }
    }


    // ==========================================
    // 50. NORMALIZE SKU
    // ==========================================

    private String normalizeSku(String sku) {

        if (sku == null || sku.isBlank()) {

            throw new IllegalArgumentException(
                    "Product SKU is required"
            );
        }

        String normalizedSku =
                sku.trim().toUpperCase(Locale.ROOT);

        if (normalizedSku.length() > 100) {

            throw new IllegalArgumentException(
                    "SKU must not exceed 100 characters"
            );
        }

        return normalizedSku;
    }


    // ==========================================
    // 51. NORMALIZE OPTIONAL TEXT
    // ==========================================

    private String normalizeOptionalText(
            String value
    ) {

        if (value == null || value.isBlank()) {

            return null;
        }

        return value.trim();
    }
}