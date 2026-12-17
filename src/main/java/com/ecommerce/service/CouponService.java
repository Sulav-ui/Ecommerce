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

    // ==========================================
    // CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final BigDecimal ONE_HUNDRED =
            new BigDecimal("100.00");

    private static final BigDecimal MINIMUM_PAYMENT_AMOUNT =
            new BigDecimal("0.50");

    private static final List<CouponUsageStatus>
            COUNTED_STATUSES = List.of(
                    CouponUsageStatus.RESERVED,
                    CouponUsageStatus.REDEEMED
            );


    // ==========================================
    // DEPENDENCIES
    // ==========================================

    private final CouponRepository couponRepository;

    private final CouponUsageRepository couponUsageRepository;

    private final CustomerRepository customerRepository;

    private final CartService cartService;

    private final ApplicationSettingService
            applicationSettingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CouponService(
            CouponRepository couponRepository,
            CouponUsageRepository couponUsageRepository,
            CustomerRepository customerRepository,
            CartService cartService,
            ApplicationSettingService applicationSettingService) {

        this.couponRepository = couponRepository;

        this.couponUsageRepository = couponUsageRepository;

        this.customerRepository = customerRepository;

        this.cartService = cartService;

        this.applicationSettingService =
                applicationSettingService;
    }


    // ==========================================
    // 2. NORMALIZE COUPON CODE
    // ==========================================

    private String normalizeCode(String code) {

        if (code == null || code.isBlank()) {

            throw new InvalidCouponException(
                    "Coupon code is required");
        }

        String normalizedCode = code.trim()
                .toUpperCase(Locale.ROOT);

        if (!normalizedCode.matches(
                "^[A-Z0-9_-]{3,50}$")) {

            throw new InvalidCouponException(
                    "Invalid coupon code format");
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
                RoundingMode.HALF_UP);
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
                                "Coupon not found"));
    }


    // ==========================================
    // 6. FIND COUPON WITH DATABASE LOCK
    // ==========================================

    private Coupon findCouponForUpdate(
            Long couponId) {

        return couponRepository
                .findByIdAndDeletedFalseForUpdate(couponId)
                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Coupon not found"));
    }


    // ==========================================
    // 7. FIND CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid customer credentials");
        }

        String normalizedEmail = email.trim()
                .toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Customer not found"));

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive");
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
                    fieldName + " is required");
        }

        if (amount.signum() < 0

                || (!allowZero
                    && amount.signum() == 0)) {

            throw new InvalidCouponException(
                    fieldName + " contains an invalid value");
        }

        BigDecimal normalized =
                amount.stripTrailingZeros();

        if (normalized.scale() > 2

                || normalized.precision()
                    - normalized.scale() > 17) {

            throw new InvalidCouponException(
                    fieldName + " exceeds allowed precision");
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
                    "Discount type is required");
        }

        validateMoney(
                discountValue,
                "Discount value",
                false);

        validateMoney(
                minimumOrderAmount,
                "Minimum order amount",
                true);

        if (discountType == DiscountType.PERCENTAGE

                && discountValue.compareTo(
                        ONE_HUNDRED) > 0) {

            throw new InvalidCouponException(
                    "Percentage discount cannot exceed 100");
        }

        if (maximumDiscountAmount != null) {

            validateMoney(
                    maximumDiscountAmount,
                    "Maximum discount amount",
                    false);
        }

        if (discountType == DiscountType.FIXED_AMOUNT

                && maximumDiscountAmount != null) {

            throw new InvalidCouponException(
                    "Maximum discount amount is only "
                    + "supported for percentage coupons");
        }

        if (usageLimit != null && usageLimit <= 0) {

            throw new InvalidCouponException(
                    "Usage limit must be positive");
        }

        if (perCustomerLimit != null
                && perCustomerLimit <= 0) {

            throw new InvalidCouponException(
                    "Per-customer limit must be positive");
        }

        if (usageLimit != null

                && perCustomerLimit != null

                && perCustomerLimit > usageLimit) {

            throw new InvalidCouponException(
                    "Per-customer limit cannot exceed "
                    + "the overall usage limit");
        }

        if (startDate == null || endDate == null) {

            throw new InvalidCouponException(
                    "Coupon validity dates are required");
        }

        if (!endDate.isAfter(startDate)) {

            throw new InvalidCouponException(
                    "End date must be after start date");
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
                    "Coupon not found");
        }

        if (!coupon.isActive()) {

            throw new CouponNotAvailableException(
                    "Coupon is inactive");
        }

        if (now.isBefore(coupon.getStartDate())) {

            throw new CouponNotAvailableException(
                    "Coupon is not yet available");
        }

        if (!now.isBefore(coupon.getEndDate())) {

            throw new CouponExpiredException(
                    "Coupon has expired");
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
                    "Minimum order amount not satisfied");
        }
    }


    // ==========================================
    // 12. VALIDATE PREVIEW USAGE LIMITS
    // ==========================================

    private void validatePreviewUsageLimits(
            Coupon coupon,
            Long customerId) {

        if (coupon.getUsageLimit() != null) {

            long countedUsages =
                    couponUsageRepository
                    .countByCouponIdAndUsageStatusIn(
                            coupon.getId(),
                            COUNTED_STATUSES);

            if (countedUsages >= coupon.getUsageLimit()) {

                throw new CouponUsageLimitExceededException(
                        "Coupon usage limit has been reached");
            }
        }

        if (coupon.getPerCustomerLimit() != null) {

            long customerUsages =
                    couponUsageRepository
                    .countByCouponIdAndCustomerIdAndUsageStatusIn(
                            coupon.getId(),
                            customerId,
                            COUNTED_STATUSES);

            if (customerUsages
                    >= coupon.getPerCustomerLimit()) {

                throw new CustomerCouponLimitExceededException(
                        "You have reached the usage limit "
                        + "for this coupon");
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
                    "Coupon is required");
        }

        validateMoney(
                subtotal,
                "Order subtotal",
                false);

        BigDecimal discount;

        if (coupon.getDiscountType()
                == DiscountType.PERCENTAGE) {

            discount = subtotal

                    .multiply(coupon.getDiscountValue())

                    .divide(
                            ONE_HUNDRED,
                            2,
                            RoundingMode.HALF_UP);

            if (coupon.getMaximumDiscountAmount()
                    != null) {

                discount = discount.min(
                        coupon.getMaximumDiscountAmount());
            }

        } else if (coupon.getDiscountType()
                == DiscountType.FIXED_AMOUNT) {

            discount = coupon.getDiscountValue();

        } else {

            throw new InvalidCouponException(
                    "Unsupported discount type");
        }

        discount = discount.min(subtotal);

        return normalizeMoney(discount);
    }


    // ==========================================
    // 14. VALIDATE MINIMUM PAYMENT AMOUNT
    // ==========================================

    private void validateMinimumPaymentAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount) {

        BigDecimal discountedSubtotal =
                subtotal.subtract(discountAmount);

        // Preserve the existing minimum discounted
        // merchandise subtotal restriction.

        if (discountedSubtotal.compareTo(
                MINIMUM_PAYMENT_AMOUNT) < 0) {

            throw new InvalidCouponException(
                    "Coupon would reduce the payable "
                    + "subtotal below $0.50");
        }
    }


    // ==========================================
    // 15. VALIDATE COUPON ELIGIBILITY
    // ==========================================

    private BigDecimal validateCouponEligibility(
            Coupon coupon,
            Long customerId,
            BigDecimal subtotal) {

        validateCouponAvailability(coupon);

        validateMinimumOrderAmount(
                coupon,
                subtotal);

        validatePreviewUsageLimits(
                coupon,
                customerId);

        BigDecimal discountAmount =
                calculateDiscount(
                        coupon,
                        subtotal);

        if (discountAmount.signum() <= 0) {

            throw new InvalidCouponException(
                    "Coupon does not produce a valid discount");
        }

        validateMinimumPaymentAmount(
                subtotal,
                discountAmount);

        return discountAmount;
    }


    // ==========================================
    // 16. MAP COUPON TO RESPONSE
    // ==========================================

    private CouponResponse mapToResponse(
            Coupon coupon) {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return mapToResponse(
                coupon,
                settings);
    }


    // ==========================================
    // 16.1 MAP COUPON WITH SHARED SNAPSHOT
    // ==========================================

    private CouponResponse mapToResponse(
            Coupon coupon,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        CouponResponse response =
                new CouponResponse();

        response.setId(coupon.getId());

        response.setCode(coupon.getCode());

        response.setDescription(
                coupon.getDescription());

        response.setDiscountType(
                coupon.getDiscountType());

        response.setDiscountValue(
                coupon.getDiscountValue());

        response.setMinimumOrderAmount(
                coupon.getMinimumOrderAmount());

        response.setMaximumDiscountAmount(
                coupon.getMaximumDiscountAmount());

        response.setUsageLimit(
                coupon.getUsageLimit());

        response.setPerCustomerLimit(
                coupon.getPerCustomerLimit());


        // ======================================
        // USAGE STATISTICS
        // ======================================

        long reservedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.RESERVED);

        long redeemedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.REDEEMED);

        long releasedCount =
                couponUsageRepository
                .countByCouponIdAndUsageStatus(
                        coupon.getId(),
                        CouponUsageStatus.RELEASED);

        long countedUsages =
                reservedCount + redeemedCount;

        response.setReservedCount(reservedCount);

        response.setRedeemedCount(redeemedCount);

        response.setReleasedCount(releasedCount);

        response.setCountedUsages(countedUsages);

        response.setTotalUsageRecords(
                countedUsages + releasedCount);

        Long remainingUsages = null;

        if (coupon.getUsageLimit() != null) {

            remainingUsages = Math.max(
                    0L,
                    coupon.getUsageLimit().longValue()
                            - countedUsages);
        }

        response.setRemainingUsages(
                remainingUsages);

        BigDecimal totalRedeemedDiscount =
                couponUsageRepository
                .sumDiscountAmountByCouponIdAndStatus(
                        coupon.getId(),
                        CouponUsageStatus.REDEEMED);

        response.setTotalRedeemedDiscount(
                normalizeMoney(totalRedeemedDiscount));


        // ======================================
        // COUPON AVAILABILITY
        // ======================================

        LocalDateTime now = LocalDateTime.now();

        boolean hasRemainingUsage =
                remainingUsages == null
                || remainingUsages > 0;

        response.setStartDate(
                coupon.getStartDate());

        response.setEndDate(
                coupon.getEndDate());

        response.setActive(coupon.isActive());

        response.setAvailable(

                settings.isCouponEnabled()

                && coupon.isAvailableAt(now)

                && hasRemainingUsage);

        response.setExpired(
                !now.isBefore(coupon.getEndDate()));

        response.setUpcoming(
                now.isBefore(coupon.getStartDate()));


        // ======================================
        // SOFT DELETION
        // ======================================

        response.setDeleted(coupon.isDeleted());

        response.setDeletedAt(
                coupon.getDeletedAt());


        // ======================================
        // AUDIT TIMESTAMPS
        // ======================================

        response.setCreatedAt(
                coupon.getCreatedAt());

        response.setUpdatedAt(
                coupon.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 17. CREATE COUPON
    // ==========================================

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CouponResponse createCoupon(
            CouponRequest request) {

        if (request == null) {

            throw new InvalidCouponException(
                    "Coupon request is required");
        }

        String code = normalizeCode(
                request.getCode());

        if (couponRepository.existsByCodeIgnoreCase(code)) {

            throw new DuplicateCouponCodeException(
                    "Coupon code " + code
                    + " already exists");
        }

        validateCouponConfiguration(

                request.getDiscountType(),

                request.getDiscountValue(),

                request.getMinimumOrderAmount(),

                request.getMaximumDiscountAmount(),

                request.getUsageLimit(),

                request.getPerCustomerLimit(),

                request.getStartDate(),

                request.getEndDate());

        if (!request.getEndDate().isAfter(
                LocalDateTime.now())) {

            throw new InvalidCouponException(
                    "Coupon expiration must be in the future");
        }

        Coupon coupon = new Coupon();

        coupon.setCode(code);

        coupon.setDescription(
                normalizeDescription(
                        request.getDescription()));

        coupon.setDiscountType(
                request.getDiscountType());

        coupon.setDiscountValue(
                normalizeMoney(
                        request.getDiscountValue()));

        coupon.setMinimumOrderAmount(
                normalizeMoney(
                        request.getMinimumOrderAmount()));

        coupon.setMaximumDiscountAmount(

                request.getMaximumDiscountAmount() == null

                        ? null

                        : normalizeMoney(
                                request.getMaximumDiscountAmount()));

        coupon.setUsageLimit(
                request.getUsageLimit());

        coupon.setPerCustomerLimit(
                request.getPerCustomerLimit());

        coupon.setStartDate(
                request.getStartDate());

        coupon.setEndDate(
                request.getEndDate());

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

        if (request == null) {

            throw new InvalidCouponException(
                    "Coupon update request is required");
        }

        Coupon coupon =
                findCouponForUpdate(couponId);

        String code = normalizeCode(
                request.getCode());

        if (couponRepository
                .existsByCodeIgnoreCaseAndIdNot(
                        code,
                        couponId)) {

            throw new DuplicateCouponCodeException(
                    "Coupon code " + code
                    + " already exists");
        }

        validateCouponConfiguration(

                request.getDiscountType(),

                request.getDiscountValue(),

                request.getMinimumOrderAmount(),

                request.getMaximumDiscountAmount(),

                request.getUsageLimit(),

                request.getPerCustomerLimit(),

                request.getStartDate(),

                request.getEndDate());

        List<CouponUsage> countedUsages =
                couponUsageRepository
                .findCountedUsagesForUpdate(
                        couponId,
                        COUNTED_STATUSES);

        if (request.getUsageLimit() != null

                && request.getUsageLimit()
                    < countedUsages.size()) {

            throw new InvalidCouponException(
                    "Usage limit cannot be lower than "
                    + "existing reserved and redeemed usages");
        }

        if (!coupon.getCode().equals(code)

                && couponUsageRepository
                    .countByCouponId(couponId) > 0) {

            throw new InvalidCouponException(
                    "Coupon code cannot be changed "
                    + "after usage history exists");
        }

        coupon.setCode(code);

        coupon.setDescription(
                normalizeDescription(
                        request.getDescription()));

        coupon.setDiscountType(
                request.getDiscountType());

        coupon.setDiscountValue(
                normalizeMoney(
                        request.getDiscountValue()));

        coupon.setMinimumOrderAmount(
                normalizeMoney(
                        request.getMinimumOrderAmount()));

        coupon.setMaximumDiscountAmount(

                request.getMaximumDiscountAmount() == null

                        ? null

                        : normalizeMoney(
                                request.getMaximumDiscountAmount()));

        coupon.setUsageLimit(
                request.getUsageLimit());

        coupon.setPerCustomerLimit(
                request.getPerCustomerLimit());

        coupon.setStartDate(
                request.getStartDate());

        coupon.setEndDate(
                request.getEndDate());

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
                        sortDirection);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        Page<Coupon> coupons;

        if (active != null && discountType != null) {

            coupons = couponRepository
                    .findByActiveAndDiscountTypeAndDeletedFalse(
                            active,
                            discountType,
                            pageable);

        } else if (active != null) {

            coupons = couponRepository
                    .findByActiveAndDeletedFalse(
                            active,
                            pageable);

        } else if (discountType != null) {

            coupons = couponRepository
                    .findByDiscountTypeAndDeletedFalse(
                            discountType,
                            pageable);

        } else {

            coupons = couponRepository
                    .findByDeletedFalse(pageable);
        }

        return new PageResponse<>(
                coupons.map(coupon ->
                        mapToResponse(
                                coupon,
                                settings)));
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
                    "Expired coupon cannot be activated");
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
                LocalDateTime.now());

        couponRepository.save(coupon);
    }


    // ==========================================
    // 24. VALIDATE CUSTOMER COUPON
    // EXISTING PUBLIC METHOD
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CouponValidationResponse validateCoupon(
            String email,
            CouponValidationRequest request) {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return validateCoupon(
                email,
                request,
                settings);
    }


    // ==========================================
    // 24.1 VALIDATE COUPON WITH SHARED SETTINGS
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CouponValidationResponse validateCoupon(

            String email,

            CouponValidationRequest request,

            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        if (request == null) {

            throw new InvalidCouponException(
                    "Coupon validation request is required");
        }

        Customer customer =
                findCustomer(email);

        String code = normalizeCode(
                request.getCouponCode());

        CartResponse cart =
                cartService.getCart(
                        email,
                        settings);

        BigDecimal subtotal =
                normalizeMoney(cart.getTotalAmount());

        CouponValidationResponse response =
                initializeValidationResponse(
                        code,
                        subtotal,
                        settings);

        if (!settings.isCouponEnabled()) {

            response.setMessage(
                    "Coupons are currently disabled");

            return response;
        }

        validateCartForCoupon(cart);

        return evaluateCoupon(
                customer,
                code,
                subtotal,
                settings);
    }


    // ==========================================
    // 24.2 VALIDATE COUPON FOR CHECKOUT PREVIEW
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CouponValidationResponse validateCoupon(

            String email,

            String couponCode,

            BigDecimal subtotal,

            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        Customer customer =
                findCustomer(email);

        String code =
                normalizeCode(couponCode);

        // Subtotal must be calculated by a trusted
        // backend service, not supplied by the client.

        validateMoney(
                subtotal,
                "Checkout merchandise subtotal",
                true);

        BigDecimal normalizedSubtotal =
                normalizeMoney(subtotal);

        return evaluateCoupon(
                customer,
                code,
                normalizedSubtotal,
                settings);
    }


    // ==========================================
    // 25. VALIDATE CART FOR COUPON
    // ==========================================

    private void validateCartForCoupon(
            CartResponse cart) {

        if (cart == null

                || cart.getItems() == null

                || cart.getItems().isEmpty()) {

            throw new EmptyCartException(
                    "Shopping cart is empty");
        }

        boolean validCartItems =
                cart.getItems().stream()

                .allMatch(item ->

                        item != null

                        && item.isProductAvailable()

                        && item.isSufficientStock()

                        && item.getQuantity() > 0

                        && item.getUnitPrice() != null

                        && item.getUnitPrice().signum() > 0);

        if (!validCartItems) {

            throw new ProductUnavailableException(
                    "Shopping cart contains unavailable "
                    + "products or insufficient stock");
        }
    }


    // ==========================================
    // 26. INITIALIZE VALIDATION RESPONSE
    // ==========================================

    private CouponValidationResponse initializeValidationResponse(

            String couponCode,

            BigDecimal subtotal,

            ApplicationSettingSnapshot settings) {

        CouponValidationResponse response =
                new CouponValidationResponse();

        response.setCouponCode(couponCode);

        response.setCurrency(
                settings.getCurrency());

        response.setSubtotal(subtotal);

        response.setDiscountAmount(ZERO);

        response.setDiscountedSubtotal(subtotal);

        response.setAdditionalAmountRequired(ZERO);

        response.setValid(false);

        return response;
    }


    // ==========================================
    // 27. POPULATE COUPON METADATA
    // ==========================================

    private void populateCouponMetadata(

            CouponValidationResponse response,

            Coupon coupon,

            BigDecimal subtotal) {

        response.setCouponCode(
                coupon.getCode());

        response.setDescription(
                coupon.getDescription());

        response.setDiscountType(
                coupon.getDiscountType());

        response.setDiscountValue(
                coupon.getDiscountValue());

        response.setMinimumOrderAmount(
                coupon.getMinimumOrderAmount());

        response.setMaximumDiscountAmount(
                coupon.getMaximumDiscountAmount());

        response.setEndDate(
                coupon.getEndDate());

        BigDecimal additionalAmountRequired =
                coupon.getMinimumOrderAmount()

                .subtract(subtotal)

                .max(ZERO);

        response.setAdditionalAmountRequired(
                normalizeMoney(additionalAmountRequired));
    }


    // ==========================================
    // 28. EVALUATE COUPON
    // SHARED READ-ONLY VALIDATION LOGIC
    // ==========================================

    private CouponValidationResponse evaluateCoupon(

            Customer customer,

            String couponCode,

            BigDecimal subtotal,

            ApplicationSettingSnapshot settings) {

        CouponValidationResponse response =
                initializeValidationResponse(
                        couponCode,
                        subtotal,
                        settings);


        // ======================================
        // GLOBAL COUPON CONFIGURATION
        // ======================================

        if (!settings.isCouponEnabled()) {

            response.setMessage(
                    "Coupons are currently disabled");

            return response;
        }


        // ======================================
        // VALIDATE MERCHANDISE SUBTOTAL
        // ======================================

        if (subtotal.signum() <= 0) {

            response.setMessage(
                    "Shopping cart subtotal must be positive");

            return response;
        }

        try {

            validateMoney(
                    subtotal,
                    "Order subtotal",
                    false);

        } catch (InvalidCouponException ex) {

            response.setMessage(ex.getMessage());

            return response;
        }


        // ======================================
        // RETRIEVE COUPON
        // ======================================

        Coupon coupon =
                couponRepository
                .findByCodeIgnoreCaseAndDeletedFalse(
                        couponCode)
                .orElse(null);

        if (coupon == null) {

            response.setMessage(
                    "Coupon not found");

            return response;
        }


        // ======================================
        // POPULATE COUPON INFORMATION
        // ======================================

        populateCouponMetadata(
                response,
                coupon,
                subtotal);


        // ======================================
        // VALIDATE COUPON ELIGIBILITY
        // ======================================

        try {

            BigDecimal discountAmount =
                    validateCouponEligibility(
                            coupon,
                            customer.getId(),
                            subtotal);

            BigDecimal discountedSubtotal =
                    normalizeMoney(
                            subtotal.subtract(discountAmount));

            response.setValid(true);

            response.setMessage(
                    "Coupon is valid for the current cart");

            response.setDiscountAmount(
                    discountAmount);

            response.setDiscountedSubtotal(
                    discountedSubtotal);

            response.setAdditionalAmountRequired(ZERO);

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
                    ex.getMessage());

            response.setDiscountAmount(ZERO);

            response.setDiscountedSubtotal(subtotal);
        }

        // No coupon usage is reserved here.
        // Actual checkout must independently validate
        // and reserve coupon usage inside a transaction.

        return response;
    }


    // ==========================================
    // 29. CHECK GLOBAL COUPON CONFIGURATION
    // ==========================================

    @Transactional(readOnly = true)
    public boolean isCouponEnabled() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return isCouponEnabled(settings);
    }


    // ==========================================
    // 29.1 CHECK COUPON WITH SHARED SNAPSHOT
    // ==========================================

    public boolean isCouponEnabled(
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        return settings.isCouponEnabled();
    }


    // ==========================================
    // 30. VALIDATE GLOBAL COUPON AVAILABILITY
    // ==========================================

    public void validateCouponEnabled(
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        if (!settings.isCouponEnabled()) {

            throw new CouponNotAvailableException(
                    "Coupons are currently disabled");
        }
    }


    // ==========================================
    // 31. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private void validateSettings(
            ApplicationSettingSnapshot settings) {

        if (settings == null) {

            throw new IllegalStateException(
                    "Application configuration snapshot is required");
        }
    }
}