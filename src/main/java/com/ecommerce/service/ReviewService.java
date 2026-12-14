package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.security.access.prepost.PreAuthorize;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ReviewRequest;
import com.ecommerce.dto.UpdateReviewRequest;
import com.ecommerce.dto.RejectReviewRequest;
import com.ecommerce.dto.ReviewResponse;
import com.ecommerce.dto.PublicReviewResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Category;
import com.ecommerce.entity.Review;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.ReviewStatus;

import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.exception.ProductNotFoundException;
import com.ecommerce.exception.ProductUnavailableException;
import com.ecommerce.exception.ReviewNotFoundException;
import com.ecommerce.exception.DuplicateReviewException;
import com.ecommerce.exception.UnverifiedPurchaseException;
import com.ecommerce.exception.InvalidReviewStatusException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.ReviewRepository;

import com.ecommerce.util.ReviewPagination;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;

    private final CustomerRepository customerRepository;

    private final ProductRepository productRepository;

    private final OrderItemRepository orderItemRepository;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public ReviewService(
            ReviewRepository reviewRepository,
            CustomerRepository customerRepository,
            ProductRepository productRepository,
            OrderItemRepository orderItemRepository) {

        this.reviewRepository = reviewRepository;

        this.customerRepository = customerRepository;

        this.productRepository = productRepository;

        this.orderItemRepository = orderItemRepository;
    }


    // ==========================================
    // 2. NORMALIZE EMAIL
    // ==========================================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid customer identity"
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }


    // ==========================================
    // 3. VALIDATE CUSTOMER
    // ==========================================

    private Customer validateCustomer(Customer customer) {

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 4. FIND CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        Customer customer = customerRepository
                .findByEmail(normalizeEmail(email))
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"
                        )
                );

        return validateCustomer(customer);
    }


    // ==========================================
    // 5. FIND CUSTOMER WITH WRITE LOCK
    // ==========================================

    private Customer findCustomerForUpdate(String email) {

        Customer customer = customerRepository
                .findByEmailForUpdate(normalizeEmail(email))
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"
                        )
                );

        return validateCustomer(customer);
    }


    // ==========================================
    // 6. VALIDATE ID
    // ==========================================

    private void validateId(Long id, String fieldName) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(
                    fieldName + " must be positive"
            );
        }
    }


    // ==========================================
    // 7. FIND PRODUCT
    // ==========================================

    private Product findProduct(Long productId) {

        validateId(productId, "Product ID");

        return productRepository
                .findByIdAndDeletedFalse(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found"
                        )
                );
    }


    // ==========================================
    // 8. VALIDATE PRODUCT AVAILABILITY
    // ==========================================

    private void validateProductAvailability(Product product) {

        Category category = product.getCategory();

        if (!product.isActive()
                || product.isDeleted()
                || category == null
                || !category.isActive()
                || category.isDeleted()) {

            throw new ProductUnavailableException(
                    "Product is currently unavailable"
            );
        }
    }


    // ==========================================
    // 9. FIND PUBLIC PRODUCT
    // ==========================================

    private Product findPublicProduct(Long productId) {

        validateId(productId, "Product ID");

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
    // 10. VERIFY CUSTOMER PURCHASE
    // ==========================================

    private void verifyPurchase(
            Long customerId,
            Long productId) {

        boolean verifiedPurchase = orderItemRepository
                .existsByOrderCustomerIdAndProductIdAndOrderOrderStatus(
                        customerId,
                        productId,
                        OrderStatus.DELIVERED
                );

        if (!verifiedPurchase) {

            throw new UnverifiedPurchaseException(
                    "You can only review products from delivered orders"
            );
        }
    }


    // ==========================================
    // 11. VALIDATE REVIEW CONTENT
    // ==========================================

    private void validateReviewContent(
            Integer rating,
            String title,
            String comment) {

        if (rating == null || rating < 1 || rating > 5) {

            throw new IllegalArgumentException(
                    "Rating must be between 1 and 5"
            );
        }

        if (title == null || title.isBlank()) {

            throw new IllegalArgumentException(
                    "Review title is required"
            );
        }

        if (title.length() > 150) {

            throw new IllegalArgumentException(
                    "Review title cannot exceed 150 characters"
            );
        }

        if (comment == null || comment.isBlank()) {

            throw new IllegalArgumentException(
                    "Review comment is required"
            );
        }

        if (comment.length() > 2000) {

            throw new IllegalArgumentException(
                    "Review comment cannot exceed 2000 characters"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE REJECTION REASON
    // ==========================================

    private void validateRejectionReason(String reason) {

        if (reason == null || reason.isBlank()) {

            throw new IllegalArgumentException(
                    "Rejection reason is required"
            );
        }

        if (reason.length() > 500) {

            throw new IllegalArgumentException(
                    "Rejection reason cannot exceed 500 characters"
            );
        }
    }


    // ==========================================
    // 13. FIND REVIEW
    // ==========================================

    private Review findReview(Long reviewId) {

        validateId(reviewId, "Review ID");

        return reviewRepository
                .findByIdAndDeletedFalse(reviewId)
                .orElseThrow(() ->
                        new ReviewNotFoundException(
                                "Review not found"
                        )
                );
    }


    // ==========================================
    // 14. FIND REVIEW WITH WRITE LOCK
    // ==========================================

    private Review findReviewForUpdate(Long reviewId) {

        validateId(reviewId, "Review ID");

        return reviewRepository
                .findByIdForUpdate(reviewId)
                .orElseThrow(() ->
                        new ReviewNotFoundException(
                                "Review not found"
                        )
                );
    }


    // ==========================================
    // 15. FIND CUSTOMER-OWNED REVIEW
    // ==========================================

    private Review findOwnedReview(
            Long reviewId,
            Long customerId) {

        validateId(reviewId, "Review ID");

        return reviewRepository
                .findByIdAndCustomerIdAndDeletedFalse(
                        reviewId,
                        customerId
                )
                .orElseThrow(() ->
                        new ReviewNotFoundException(
                                "Review not found"
                        )
                );
    }


    // ==========================================
    // 16. LOCK CUSTOMER-OWNED REVIEW
    // ==========================================

    private Review findOwnedReviewForUpdate(
            Long reviewId,
            Long customerId) {

        validateId(reviewId, "Review ID");

        return reviewRepository
                .findByIdAndCustomerIdForUpdate(
                        reviewId,
                        customerId
                )
                .orElseThrow(() ->
                        new ReviewNotFoundException(
                                "Review not found"
                        )
                );
    }


    // ==========================================
    // 17. RESET REVIEW MODERATION
    // ==========================================

    private void resetModeration(Review review) {

        review.setReviewStatus(ReviewStatus.PENDING);

        review.setRejectionReason(null);

        review.setModeratedBy(null);

        review.setModeratedAt(null);
    }


    // ==========================================
    // 18. APPLY REVIEW CONTENT
    // ==========================================

    private void applyReviewContent(
            Review review,
            Integer rating,
            String title,
            String comment) {

        review.setRating(rating);

        review.setTitle(title.trim());

        review.setComment(comment.trim());

        review.setVerifiedPurchase(true);

        resetModeration(review);
    }


    // ==========================================
    // 19. VALIDATE MODERATION STATUS
    // ==========================================

    private void validatePendingReview(Review review) {

        if (review.getReviewStatus()
                != ReviewStatus.PENDING) {

            throw new InvalidReviewStatusException(
                    "Only pending reviews can be moderated"
            );
        }
    }


    // ==========================================
    // 20. MASK PUBLIC CUSTOMER NAME
    // ==========================================

    private String maskCustomerName(Customer customer) {

        String firstName = customer.getFirstName();

        String lastName = customer.getLastName();

        if (firstName == null || firstName.isBlank()) {

            firstName = "Customer";
        }

        if (lastName == null || lastName.isBlank()) {

            return firstName.trim();
        }

        String lastInitial = lastName.trim()
                .substring(0, 1)
                .toUpperCase(Locale.ROOT);

        return firstName.trim() + " " + lastInitial + ".";
    }


    // ==========================================
    // 21. MAP PRIVATE REVIEW RESPONSE
    // ==========================================

    private ReviewResponse mapToReviewResponse(
            Review review,
            boolean administrator) {

        Customer customer = review.getCustomer();

        Product product = review.getProduct();

        ReviewResponse response = new ReviewResponse();

        response.setId(review.getId());

        response.setCustomerId(customer.getId());

        response.setCustomerName(
                maskCustomerName(customer)
        );

        response.setProductId(product.getId());

        response.setProductName(product.getName());

        response.setProductSku(product.getSku());

        response.setProductImageUrl(product.getImageUrl());

        response.setRating(review.getRating());

        response.setTitle(review.getTitle());

        response.setComment(review.getComment());

        response.setReviewStatus(review.getReviewStatus());

        response.setVerifiedPurchase(
                review.isVerifiedPurchase()
        );

        response.setRejectionReason(
                review.getRejectionReason()
        );

        if (administrator) {

            response.setModeratedBy(
                    review.getModeratedBy()
            );
        }

        response.setModeratedAt(review.getModeratedAt());

        response.setDeleted(review.isDeleted());

        response.setDeletedAt(review.getDeletedAt());

        response.setCreatedAt(review.getCreatedAt());

        response.setUpdatedAt(review.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 22. MAP PUBLIC REVIEW RESPONSE
    // ==========================================

    private PublicReviewResponse mapToPublicReviewResponse(
            Review review) {

        PublicReviewResponse response =
                new PublicReviewResponse();

        response.setId(review.getId());

        response.setProductId(
                review.getProduct().getId()
        );

        response.setReviewerName(
                maskCustomerName(review.getCustomer())
        );

        response.setRating(review.getRating());

        response.setTitle(review.getTitle());

        response.setComment(review.getComment());

        response.setVerifiedPurchase(
                review.isVerifiedPurchase()
        );

        response.setCreatedAt(review.getCreatedAt());

        response.setUpdatedAt(review.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 23. CREATE OR RESTORE REVIEW
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public ReviewResponse createReview(
            String email,
            ReviewRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Review request is required"
            );
        }

        validateReviewContent(
                request.getRating(),
                request.getTitle(),
                request.getComment()
        );

        Customer customer =
                findCustomerForUpdate(email);

        Product product =
                findProduct(request.getProductId());

        validateProductAvailability(product);

        verifyPurchase(
                customer.getId(),
                product.getId()
        );

        Review existingReview = reviewRepository
                .findByCustomerIdAndProductIdForUpdate(
                        customer.getId(),
                        product.getId()
                )
                .orElse(null);

        Review review;

        if (existingReview != null) {

            if (!existingReview.isDeleted()) {

                throw new DuplicateReviewException(
                        "You have already reviewed this product"
                );
            }

            // Restore previously deleted review

            review = existingReview;

            review.setDeleted(false);

            review.setDeletedAt(null);

        } else {

            // Create new review

            review = new Review();

            review.setCustomer(customer);

            review.setProduct(product);
        }

        applyReviewContent(
                review,
                request.getRating(),
                request.getTitle(),
                request.getComment()
        );

        Review savedReview =
                reviewRepository.saveAndFlush(review);

        return mapToReviewResponse(savedReview, false);
    }


    // ==========================================
    // 24. UPDATE CUSTOMER REVIEW
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public ReviewResponse updateReview(
            String email,
            Long reviewId,
            UpdateReviewRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Review update request is required"
            );
        }

        validateReviewContent(
                request.getRating(),
                request.getTitle(),
                request.getComment()
        );

        Customer customer =
                findCustomerForUpdate(email);

        Review review = findOwnedReviewForUpdate(
                reviewId,
                customer.getId()
        );

        verifyPurchase(
                customer.getId(),
                review.getProduct().getId()
        );

        applyReviewContent(
                review,
                request.getRating(),
                request.getTitle(),
                request.getComment()
        );

        Review updatedReview =
                reviewRepository.saveAndFlush(review);

        return mapToReviewResponse(updatedReview, false);
    }


    // ==========================================
    // 25. DELETE CUSTOMER REVIEW
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public void deleteReview(
            String email,
            Long reviewId) {

        Customer customer =
                findCustomerForUpdate(email);

        Review review = findOwnedReviewForUpdate(
                reviewId,
                customer.getId()
        );

        review.setDeleted(true);

        review.setDeletedAt(LocalDateTime.now());

        reviewRepository.saveAndFlush(review);
    }


    // ==========================================
    // 26. GET CUSTOMER REVIEW HISTORY
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PageResponse<ReviewResponse> getCustomerReviews(
            String email,
            ReviewStatus reviewStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Customer customer = findCustomer(email);

        Pageable pageable =
                ReviewPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Review> reviews;

        if (reviewStatus == null) {

            reviews = reviewRepository
                    .findByCustomerIdAndDeletedFalse(
                            customer.getId(),
                            pageable
                    );

        } else {

            reviews = reviewRepository
                    .findByCustomerIdAndReviewStatusAndDeletedFalse(
                            customer.getId(),
                            reviewStatus,
                            pageable
                    );
        }

        Page<ReviewResponse> response = reviews.map(
                review -> mapToReviewResponse(review, false)
        );

        return new PageResponse<>(response);
    }


    // ==========================================
    // 27. GET CUSTOMER REVIEW BY ID
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public ReviewResponse getCustomerReviewById(
            String email,
            Long reviewId) {

        Customer customer = findCustomer(email);

        Review review = findOwnedReview(
                reviewId,
                customer.getId()
        );

        return mapToReviewResponse(review, false);
    }


    // ==========================================
    // 28. GET PUBLIC PRODUCT REVIEWS
    // ==========================================

    @Transactional(readOnly = true)
    public PageResponse<PublicReviewResponse> getPublicReviews(
            Long productId,
            Integer rating,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Product product = findPublicProduct(productId);

        if (rating != null && (rating < 1 || rating > 5)) {

            throw new IllegalArgumentException(
                    "Rating must be between 1 and 5"
            );
        }

        Pageable pageable =
                ReviewPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Review> reviews;

        if (rating == null) {

            reviews = reviewRepository
                    .findByProductIdAndReviewStatusAndDeletedFalse(
                            product.getId(),
                            ReviewStatus.APPROVED,
                            pageable
                    );

        } else {

            reviews = reviewRepository
                    .findByProductIdAndRatingAndReviewStatusAndDeletedFalse(
                            product.getId(),
                            rating,
                            ReviewStatus.APPROVED,
                            pageable
                    );
        }

        Page<PublicReviewResponse> response =
                reviews.map(this::mapToPublicReviewResponse);

        return new PageResponse<>(response);
    }


    // ==========================================
    // 29. GET PUBLIC REVIEW BY ID
    // ==========================================

    @Transactional(readOnly = true)
    public PublicReviewResponse getPublicReviewById(
            Long productId,
            Long reviewId) {

        Product product = findPublicProduct(productId);

        validateId(reviewId, "Review ID");

        Review review = reviewRepository
                .findByIdAndProductIdAndReviewStatusAndDeletedFalse(
                        reviewId,
                        product.getId(),
                        ReviewStatus.APPROVED
                )
                .orElseThrow(() ->
                        new ReviewNotFoundException(
                                "Review not found"
                        )
                );

        return mapToPublicReviewResponse(review);
    }


    // ==========================================
    // 30. GET ALL REVIEWS - ADMIN
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<ReviewResponse> getAllReviews(
            ReviewStatus reviewStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Pageable pageable =
                ReviewPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Review> reviews;

        if (reviewStatus == null) {

            reviews = reviewRepository
                    .findByDeletedFalse(pageable);

        } else {

            reviews = reviewRepository
                    .findByReviewStatusAndDeletedFalse(
                            reviewStatus,
                            pageable
                    );
        }

        Page<ReviewResponse> response = reviews.map(
                review -> mapToReviewResponse(review, true)
        );

        return new PageResponse<>(response);
    }


    // ==========================================
    // 31. GET REVIEW BY ID - ADMIN
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public ReviewResponse getReviewById(Long reviewId) {

        Review review = findReview(reviewId);

        return mapToReviewResponse(review, true);
    }


    // ==========================================
    // 32. APPROVE REVIEW - ADMIN
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public ReviewResponse approveReview(
            String adminEmail,
            Long reviewId) {

        Review review = findReviewForUpdate(reviewId);

        validatePendingReview(review);

        verifyPurchase(
                review.getCustomer().getId(),
                review.getProduct().getId()
        );

        review.setVerifiedPurchase(true);

        review.setReviewStatus(ReviewStatus.APPROVED);

        review.setRejectionReason(null);

        review.setModeratedBy(
                normalizeEmail(adminEmail)
        );

        review.setModeratedAt(LocalDateTime.now());

        Review approvedReview =
                reviewRepository.saveAndFlush(review);

        return mapToReviewResponse(approvedReview, true);
    }


    // ==========================================
    // 33. REJECT REVIEW - ADMIN
    // ==========================================

    @Transactional
    @PreAuthorize(
        "hasRole('ADMIN') and #p0 == authentication.name"
    )
    public ReviewResponse rejectReview(
            String adminEmail,
            Long reviewId,
            RejectReviewRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Rejection request is required"
            );
        }

        validateRejectionReason(
                request.getRejectionReason()
        );

        Review review = findReviewForUpdate(reviewId);

        validatePendingReview(review);

        review.setReviewStatus(ReviewStatus.REJECTED);

        review.setRejectionReason(
                request.getRejectionReason().trim()
        );

        review.setModeratedBy(
                normalizeEmail(adminEmail)
        );

        review.setModeratedAt(LocalDateTime.now());

        Review rejectedReview =
                reviewRepository.saveAndFlush(review);

        return mapToReviewResponse(rejectedReview, true);
    }


    // ==========================================
    // 34. DELETE REVIEW - ADMIN
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteReviewByAdmin(Long reviewId) {

        Review review = findReviewForUpdate(reviewId);

        review.setDeleted(true);

        review.setDeletedAt(LocalDateTime.now());

        reviewRepository.saveAndFlush(review);
    }

}