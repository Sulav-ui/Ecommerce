package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.*;
import com.ecommerce.entity.*;
import com.ecommerce.enums.CouponUsageStatus;
import com.ecommerce.enums.DiscountType;
import com.ecommerce.exception.*;
import com.ecommerce.repository.*;
import com.ecommerce.util.CouponPagination;

@Service
public class CouponService {

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final BigDecimal ONE_HUNDRED =
            new BigDecimal("100.00");

    private static final BigDecimal MINIMUM_PAYMENT_AMOUNT =
            new BigDecimal("0.50");

    private static final String CURRENCY = "USD";

    private static final List<CouponUsageStatus>
            COUNTED_STATUSES = List.of(
                    CouponUsageStatus.RESERVED,
                    CouponUsageStatus.REDEEMED
            );

    private final CouponRepository couponRepository;

    private final CouponUsageRepository couponUsageRepository;

    private final CustomerRepository customerRepository;

    private final CartService cartService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CouponService(
            CouponRepository couponRepository,
            CouponUsageRepository couponUsageRepository,
            CustomerRepository customerRepository,
            CartService cartService) {

        this.couponRepository = couponRepository;

        this.couponUsageRepository = couponUsageRepository;

        this.customerRepository = customerRepository;

        this.cartService = cartService;
    }


    // ==========================================
    // 2. NORMALIZE COUPON CODE
    // ==========================================

    private String normalizeCode(String code) {

        if (code == null || code.isBlank()) {

            throw new InvalidCouponException(
                    "Coupon code is required"
            );
        }

        String normalizedCode = code.trim()
                .toUpperCase(Locale.ROOT);

        if (!normalizedCode.matches(
                "^[A-Z0-9_-]{3,50}$")) {

            throw new InvalidCouponException(
                    "Invalid coupon code format"
            );
        }

        return normalizedCode;
    }


    // ==========================================
    // 3. NORMALIZE MONEY
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount) {

        if (amount == null) {

            return ZERO;
        }

        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 4. NORMALIZE DESCRIPTION
    // ==========================================

    private String normalizeDescription(
            String description) {

        if (description == null
                || description.isBlank()) {

            return null;
        }

        return description.trim();
    }


    // ==========================================
    // 5. FIND COUPON BY ID
    // ==========================================

    private Coupon findCouponOrThrow(
            Long couponId) {

        return couponRepository
                .findByIdAndDeletedFalse(couponId)
                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Coupon not found"
                        )
                );
    }


    // ==========================================
    // 6. FIND COUPON WITH DATABASE LOCK
    // ==========================================

    private Coupon findCouponForUpdate(
            Long couponId) {

        return couponRepository
                .findByIdAndDeletedFalseForUpdate(
                        couponId
                )
                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Coupon not found"
                        )
                );
    }


    // ==========================================
    // 7. FIND CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid customer credentials"
            );
        }

        String normalizedEmail = email.trim()
                .toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"
                        )
                );

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 8. VALIDATE MONETARY VALUE
    // ==========================================

    private void validateMoney(
            BigDecimal amount,
            String fieldName,
            boolean allowZero) {

        if (amount == null) {

            throw new InvalidCouponException(
                    fieldName + " is required"
            );
        }

        if (amount.signum() < 0
                || (!allowZero
                    && amount.signum() == 0)) {

            throw new InvalidCouponException(
                    fieldName + " contains an invalid value"
            );
        }

        BigDecimal normalized =
                amount.stripTrailingZeros();

        if (normalized.scale() > 2
                || normalized.precision()
                   - normalized.scale() > 17) {

            throw new InvalidCouponException(
                    fieldName + " exceeds allowed precision"
            );
        }
    }


    // ==========================================
    // 9. VALIDATE COUPON CONFIGURATION
    // ==========================================

    private void validateCouponConfiguration(

            DiscountType discountType,

            BigDecimal discountValue,

            BigDecimal minimumOrderAmount,

            BigDecimal maximumDiscountAmount,

            Integer usageLimit,

            Integer perCustomerLimit,

            LocalDateTime startDate,

            LocalDateTime endDate) {

        if (discountType == null) {

            throw new InvalidCouponException(
                    "Discount type is required"
            );
        }

        validateMoney(
                discountValue,
                "Discount value",
                false
        );

        validateMoney(
                minimumOrderAmount,
                "Minimum order amount",
                true
        );

        if (discountType == DiscountType.PERCENTAGE
                && discountValue.compareTo(
                        ONE_HUNDRED
                ) > 0) {

            throw new InvalidCouponException(
                    "Percentage discount cannot exceed 100"
            );
        }

        if (maximumDiscountAmount != null) {

            validateMoney(
                    maximumDiscountAmount,
                    "Maximum discount amount",
                    false
            );
        }

        if (discountType == DiscountType.FIXED_AMOUNT
                && maximumDiscountAmount != null) {

            throw new InvalidCouponException(
                    "Maximum discount amount is only "
                    + "supported for percentage coupons"
            );
        }

        if (usageLimit != null && usageLimit <= 0) {

            throw new InvalidCouponException(
                    "Usage limit must be positive"
            );
        }

        if (perCustomerLimit != null
                && perCustomerLimit <= 0) {

            throw new InvalidCouponException(
                    "Per-customer limit must be positive"
            );
        }

        if (usageLimit != null
                && perCustomerLimit != null
                && perCustomerLimit > usageLimit) {

            throw new InvalidCouponException(
                    "Per-customer limit cannot exceed "
                    + "the overall usage limit"
            );
        }

        if (startDate == null || endDate == null) {

            throw new InvalidCouponException(
                    "Coupon validity dates are required"
            );
        }

        if (!endDate.isAfter(startDate)) {

            throw new InvalidCouponException(
                    "End date must be after start date"
            );
        }
    }


    // ==========================================
    // 10. VALIDATE COUPON AVAILABILITY
    // ==========================================

    private void validateCouponAvailability(
            Coupon coupon) {

        LocalDateTime now = LocalDateTime.now();

        if (coupon.isDeleted()) {

            throw new CouponNotFoundException(
                    "Coupon not found"
            );
        }

        if (!coupon.isActive()) {

            throw new CouponNotAvailableException(
                    "Coupon is inactive"
            );
        }

        if (now.isBefore(coupon.getStartDate())) {

            throw new CouponNotAvailableException(
                    "Coupon is not yet available"
            );
        }

        if (!now.isBefore(coupon.getEndDate())) {

            throw new CouponExpiredException(
                    "Coupon has expired"
            );
        }
    }


    // ==========================================
    // 11. VALIDATE MINIMUM ORDER AMOUNT
    // ==========================================

    private void validateMinimumOrderAmount(
            Coupon coupon,
            BigDecimal subtotal) {

        if (subtotal.compareTo(
                coupon.getMinimumOrderAmount()) < 0) {

            throw new MinimumOrderAmountException(
                    "Minimum order amount not satisfied"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE USAGE LIMITS
    // PREVIEW ONLY
    // ==========================================

    private void validatePreviewUsageLimits(
            Coupon coupon,
            Long customerId) {

        if (coupon.getUsageLimit() != null) {

            long countedUsages =
                    couponUsageRepository
                    .countByCouponIdAndUsageStatusIn(
                            coupon.getId(),
                            COUNTED_STATUSES
                    );

            if (countedUsages >= coupon.getUsageLimit()) {

                throw new CouponUsageLimitExceededException(
                        "Coupon usage limit has been reached"
                );
            }
        }

        if (coupon.getPerCustomerLimit() != null) {

            long customerUsages =
                    couponUsageRepository
                    .countByCouponIdAndCustomerIdAndUsageStatusIn(
                            coupon.getId(),
                            customerId,
                            COUNTED_STATUSES
                    );

            if (customerUsages
                    >= coupon.getPerCustomerLimit()) {

                throw new CustomerCouponLimitExceededException(
                        "You have reached the usage limit "
                        + "for this coupon"
                );
            }
        }
    }


    // ==========================================
    // 13. CALCULATE DISCOUNT
    // ==========================================

    public BigDecimal calculateDiscount(
            Coupon coupon,
            BigDecimal subtotal) {

        if (coupon == null) {

            throw new InvalidCouponException(
                    "Coupon is required"
            );
        }

        validateMoney(
                subtotal,
                "Order subtotal",
                false
        );

        BigDecimal discount;

        if (coupon.getDiscountType()
                == DiscountType.PERCENTAGE) {

            discount = subtotal
                    .multiply(coupon.getDiscountValue())
                    .divide(
                            ONE_HUNDRED,
                            2,
                            RoundingMode.HALF_UP
                    );

            if (coupon.getMaximumDiscountAmount()
                    != null) {

                discount = discount.min(
                        coupon.getMaximumDiscountAmount()
                );
            }

        } else if (coupon.getDiscountType()
                == DiscountType.FIXED_AMOUNT) {

            discount = coupon.getDiscountValue();

        } else {

            throw new InvalidCouponException(
                    "Unsupported discount type"
            );
        }

        discount = discount.min(subtotal);

        return normalizeMoney(discount);
    }


    // ==========================================
    // 14. VALIDATE MINIMUM PAYMENT
    // ==========================================

    private void validateMinimumPaymentAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount) {

        BigDecimal discountedSubtotal =
                subtotal.subtract(discountAmount);

        if (discountedSubtotal.compareTo(
                MINIMUM_PAYMENT_AMOUNT) < 0) {

            throw new InvalidCouponException(
                    "Coupon would reduce the payable "
                    + "subtotal below $0.50"
            );
        }
    }


    // ==========================================
    // 15. VALIDATE COUPON ELIGIBILITY
    // PREVIEW ONLY
    // ==========================================

    private BigDecimal validateCouponEligibility(
            Coupon coupon,
            Long customerId,
            BigDecimal subtotal) {

        validateCouponAvailability(coupon);

        validateMinimumOrderAmount(
                coupon,
                subtotal
        );

        validatePreviewUsageLimits(
                coupon,
                customerId
        );

        BigDecimal discountAmount =
                calculateDiscount(
                        coupon,
                        subtotal
                );

        if (discountAmount.signum() <= 0) {

            throw new InvalidCouponException(
                    "Coupon does not produce a valid discount"
            );
        }

        validateMinimumPaymentAmount(
                subtotal,
                discountAmount
        );

        return discountAmount;
    }


    // ==========================================
    // 16. MAP COUPON TO RESPONSE
    // ==========================================

    private CouponResponse mapToResponse(
            Coupon coupon) {

        CouponResponse response =
                new CouponResponse();

        response.setId(coupon.getId());

        response.setCode(coupon.getCode());

        response.setDescription(
                coupon.getDescription()
        );

        response.setDiscountType(
                coupon.getDiscountType()
        );

        response.setDiscountValue(
                coupon.getDiscountValue()
        );

        response.setMinimumOrderAmount(
                coupon.getMinimumOrderAmount()
        );

        response.setMaximumDiscountAmount(
                coupon.getMaximumDiscountAmount()
        );

        response.setUsageLimit(
                coupon.getUsageLimit()
        );

        response.setPerCustomerLimit(
                coupon.getPerCustomerLimit()
        );


        // Usage statistics

        long reservedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.RESERVED
                );

        long redeemedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.REDEEMED
                );

        long releasedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.RELEASED
                );

        long countedUsages =
                reservedCount + redeemedCount;

        response.setReservedCount(reservedCount);

        response.setRedeemedCount(redeemedCount);

        response.setReleasedCount(releasedCount);

        response.setCountedUsages(countedUsages);

        response.setTotalUsageRecords(
                countedUsages + releasedCount
        );

        Long remainingUsages = null;

        if (coupon.getUsageLimit() != null) {

            remainingUsages = Math.max(
                    0L,
                    coupon.getUsageLimit().longValue()
                            - countedUsages
            );
        }

        response.setRemainingUsages(
                remainingUsages
        );

        BigDecimal totalRedeemedDiscount =
                couponUsageRepository
                .sumDiscountAmountByCouponIdAndStatus(
                        coupon.getId(),
                        CouponUsageStatus.REDEEMED
                );

        response.setTotalRedeemedDiscount(
                normalizeMoney(totalRedeemedDiscount)
        );


        // Availability

        LocalDateTime now = LocalDateTime.now();

        boolean hasRemainingUsage =
                remainingUsages == null
                || remainingUsages > 0;

        response.setStartDate(
                coupon.getStartDate()
        );

        response.setEndDate(
                coupon.getEndDate()
        );

        response.setActive(coupon.isActive());

        response.setAvailable(
                coupon.isAvailableAt(now)
                && hasRemainingUsage
        );

        response.setExpired(
                !now.isBefore(coupon.getEndDate())
        );

        response.setUpcoming(
                now.isBefore(coupon.getStartDate())
        );


        // Soft deletion

        response.setDeleted(coupon.isDeleted());

        response.setDeletedAt(
                coupon.getDeletedAt()
        );


        // Audit timestamps

        response.setCreatedAt(
                coupon.getCreatedAt()
        );

        response.setUpdatedAt(
                coupon.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 17. CREATE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse createCoupon(
            CouponRequest request) {

        String code = normalizeCode(
                request.getCode()
        );

        if (couponRepository.existsByCodeIgnoreCase(
                code)) {

            throw new DuplicateCouponCodeException(
                    "Coupon code " + code
                    + " already exists"
            );
        }

        validateCouponConfiguration(

                request.getDiscountType(),

                request.getDiscountValue(),

                request.getMinimumOrderAmount(),

                request.getMaximumDiscountAmount(),

                request.getUsageLimit(),

                request.getPerCustomerLimit(),

                request.getStartDate(),

                request.getEndDate()
        );

        if (!request.getEndDate().isAfter(
                LocalDateTime.now())) {

            throw new InvalidCouponException(
                    "Coupon expiration must be in the future"
            );
        }

        Coupon coupon = new Coupon();

        coupon.setCode(code);

        coupon.setDescription(
                normalizeDescription(
                        request.getDescription()
                )
        );

        coupon.setDiscountType(
                request.getDiscountType()
        );

        coupon.setDiscountValue(
                normalizeMoney(
                        request.getDiscountValue()
                )
        );

        coupon.setMinimumOrderAmount(
                normalizeMoney(
                        request.getMinimumOrderAmount()
                )
        );

        coupon.setMaximumDiscountAmount(
                request.getMaximumDiscountAmount() == null
                        ? null
                        : normalizeMoney(
                                request.getMaximumDiscountAmount()
                        )
        );

        coupon.setUsageLimit(
                request.getUsageLimit()
        );

        coupon.setPerCustomerLimit(
                request.getPerCustomerLimit()
        );

        coupon.setStartDate(
                request.getStartDate()
        );

        coupon.setEndDate(
                request.getEndDate()
        );

        coupon.setActive(true);

        coupon.setDeleted(false);

        Coupon savedCoupon =
                couponRepository.saveAndFlush(coupon);

        return mapToResponse(savedCoupon);
    }


    // ==========================================
    // 18. UPDATE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse updateCoupon(
            Long couponId,
            UpdateCouponRequest request) {

        Coupon coupon =
                findCouponForUpdate(couponId);

        String code = normalizeCode(
                request.getCode()
        );

        if (couponRepository
                .existsByCodeIgnoreCaseAndIdNot(
                        code,
                        couponId
                )) {

            throw new DuplicateCouponCodeException(
                    "Coupon code " + code
                    + " already exists"
            );
        }

        validateCouponConfiguration(

                request.getDiscountType(),

                request.getDiscountValue(),

                request.getMinimumOrderAmount(),

                request.getMaximumDiscountAmount(),

                request.getUsageLimit(),

                request.getPerCustomerLimit(),

                request.getStartDate(),

                request.getEndDate()
        );

        List<CouponUsage> countedUsages =
                couponUsageRepository
                .findCountedUsagesForUpdate(
                        couponId,
                        COUNTED_STATUSES
                );

        if (request.getUsageLimit() != null
                && request.getUsageLimit()
                   < countedUsages.size()) {

            throw new InvalidCouponException(
                    "Usage limit cannot be lower than "
                    + "existing reserved and redeemed usages"
            );
        }

        // Keep previously used coupon codes immutable.

        if (!coupon.getCode().equals(code)
                && couponUsageRepository
                   .countByCouponId(couponId) > 0) {

            throw new InvalidCouponException(
                    "Coupon code cannot be changed "
                    + "after usage history exists"
            );
        }

        coupon.setCode(code);

        coupon.setDescription(
                normalizeDescription(
                        request.getDescription()
                )
        );

        coupon.setDiscountType(
                request.getDiscountType()
        );

        coupon.setDiscountValue(
                normalizeMoney(
                        request.getDiscountValue()
                )
        );

        coupon.setMinimumOrderAmount(
                normalizeMoney(
                        request.getMinimumOrderAmount()
                )
        );

        coupon.setMaximumDiscountAmount(
                request.getMaximumDiscountAmount() == null
                        ? null
                        : normalizeMoney(
                                request.getMaximumDiscountAmount()
                        )
        );

        coupon.setUsageLimit(
                request.getUsageLimit()
        );

        coupon.setPerCustomerLimit(
                request.getPerCustomerLimit()
        );

        coupon.setStartDate(
                request.getStartDate()
        );

        coupon.setEndDate(
                request.getEndDate()
        );

        Coupon updatedCoupon =
                couponRepository.saveAndFlush(coupon);

        return mapToResponse(updatedCoupon);
    }


    // ==========================================
    // 19. GET ALL COUPONS
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<CouponResponse> getAllCoupons(

            Boolean active,

            DiscountType discountType,

            int page,

            int size,

            String sortBy,

            String sortDirection) {

        Pageable pageable =
                CouponPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Coupon> coupons;

        if (active != null && discountType != null) {

            coupons = couponRepository
                    .findByActiveAndDiscountTypeAndDeletedFalse(
                            active,
                            discountType,
                            pageable
                    );

        } else if (active != null) {

            coupons = couponRepository
                    .findByActiveAndDeletedFalse(
                            active,
                            pageable
                    );

        } else if (discountType != null) {

            coupons = couponRepository
                    .findByDiscountTypeAndDeletedFalse(
                            discountType,
                            pageable
                    );

        } else {

            coupons = couponRepository
                    .findByDeletedFalse(pageable);
        }

        return new PageResponse<>(
                coupons.map(this::mapToResponse)
        );
    }


    // ==========================================
    // 20. GET COUPON BY ID
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse getCouponById(
            Long couponId) {

        Coupon coupon =
                findCouponOrThrow(couponId);

        return mapToResponse(coupon);
    }


    // ==========================================
    // 21. ACTIVATE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse activateCoupon(
            Long couponId) {

        Coupon coupon =
                findCouponForUpdate(couponId);

        if (!coupon.getEndDate().isAfter(
                LocalDateTime.now())) {

            throw new CouponExpiredException(
                    "Expired coupon cannot be activated"
            );
        }

        coupon.setActive(true);

        Coupon updatedCoupon =
                couponRepository.saveAndFlush(coupon);

        return mapToResponse(updatedCoupon);
    }


    // ==========================================
    // 22. DEACTIVATE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse deactivateCoupon(
            Long couponId) {

        Coupon coupon =
                findCouponForUpdate(couponId);

        coupon.setActive(false);

        Coupon updatedCoupon =
                couponRepository.saveAndFlush(coupon);

        return mapToResponse(updatedCoupon);
    }


    // ==========================================
    // 23. SOFT DELETE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteCoupon(Long couponId) {

        Coupon coupon =
                findCouponForUpdate(couponId);

        coupon.setActive(false);

        coupon.setDeleted(true);

        coupon.setDeletedAt(
                LocalDateTime.now()
        );

        couponRepository.save(coupon);
    }


    // ==========================================
    // 24. VALIDATE CUSTOMER COUPON
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CouponValidationResponse validateCoupon(

            String email,

            CouponValidationRequest request) {

        Customer customer =
                findCustomer(email);

        String code = normalizeCode(
                request.getCouponCode()
        );

        CartResponse cart =
                cartService.getCart(email);

        if (cart.getItems() == null
                || cart.getItems().isEmpty()) {

            throw new EmptyCartException(
                    "Shopping cart is empty"
            );
        }

        if (!cart.isCheckoutEligible()) {

            throw new ProductUnavailableException(
                    "Shopping cart contains unavailable "
                    + "products or insufficient stock"
            );
        }
        
     // Merchandise subtotal after product-level discounts.
     // Coupon discounts are applied to this amount.
     // Do not deduct product discounts again.
        
        BigDecimal subtotal =
                normalizeMoney(cart.getTotalAmount());

        CouponValidationResponse response =
                new CouponValidationResponse();

        response.setCouponCode(code);

        response.setCurrency(CURRENCY);

        response.setSubtotal(subtotal);

        response.setDiscountAmount(ZERO);

        response.setDiscountedSubtotal(subtotal);

        response.setAdditionalAmountRequired(ZERO);

        Coupon coupon = couponRepository
                .findByCodeIgnoreCaseAndDeletedFalse(code)
                .orElse(null);

        if (coupon == null) {

            response.setValid(false);

            response.setMessage("Coupon not found");

            return response;
        }

        response.setDescription(
                coupon.getDescription()
        );

        response.setDiscountType(
                coupon.getDiscountType()
        );

        response.setDiscountValue(
                coupon.getDiscountValue()
        );

        response.setMinimumOrderAmount(
                coupon.getMinimumOrderAmount()
        );

        response.setMaximumDiscountAmount(
                coupon.getMaximumDiscountAmount()
        );

        response.setEndDate(
                coupon.getEndDate()
        );

        response.setAdditionalAmountRequired(
                coupon.getMinimumOrderAmount()
                        .subtract(subtotal)
                        .max(ZERO)
        );

        try {

            BigDecimal discountAmount =
                    validateCouponEligibility(
                            coupon,
                            customer.getId(),
                            subtotal
                    );

            response.setValid(true);

            response.setMessage(
                    "Coupon is eligible for checkout"
            );

            response.setDiscountAmount(
                    discountAmount
            );

            response.setDiscountedSubtotal(
                    normalizeMoney(
                            subtotal.subtract(discountAmount)
                    )
            );

        } catch (

                CouponNotFoundException

                | CouponExpiredException

                | CouponNotAvailableException

                | CouponUsageLimitExceededException

                | CustomerCouponLimitExceededException

                | MinimumOrderAmountException

                | InvalidCouponException ex) {

            response.setValid(false);

            response.setMessage(
                    ex.getMessage()
            );
        }

        return response;
    }

}