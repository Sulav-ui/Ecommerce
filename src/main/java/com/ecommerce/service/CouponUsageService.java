package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.CouponUsageResponse;
import com.ecommerce.dto.PageResponse;

import com.ecommerce.entity.Coupon;
import com.ecommerce.entity.CouponUsage;
import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;

import com.ecommerce.enums.CouponUsageStatus;
import com.ecommerce.enums.OrderStatus;

import com.ecommerce.exception.*;

import com.ecommerce.repository.CouponRepository;
import com.ecommerce.repository.CouponUsageRepository;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderRepository;

import com.ecommerce.util.CouponUsagePagination;

@Service
public class CouponUsageService {

    // ==========================================
    // CONSTANTS
    // ==========================================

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

    private final OrderRepository orderRepository;

    private final CouponService couponService;

    private final ApplicationSettingService
            applicationSettingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CouponUsageService(
            CouponRepository couponRepository,
            CouponUsageRepository couponUsageRepository,
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            CouponService couponService,
            ApplicationSettingService applicationSettingService) {

        this.couponRepository = couponRepository;

        this.couponUsageRepository = couponUsageRepository;

        this.customerRepository = customerRepository;

        this.orderRepository = orderRepository;

        this.couponService = couponService;

        this.applicationSettingService =
                applicationSettingService;
    }


    // ==========================================
    // 2. COUPON PREPARATION RECORD
    // ==========================================

    public record CouponPreparation(

            Long couponId,

            Long customerId,

            String couponCode,

            BigDecimal subtotal,

            BigDecimal discountAmount

    ) {
    }


    // ==========================================
    // 3. NORMALIZE COUPON CODE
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
    // 4. FIND CUSTOMER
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
    // 5. FIND COUPON BY CODE WITH LOCK
    // ==========================================

    private Coupon findCouponForUpdate(
            String couponCode) {

        return couponRepository

                .findByCodeForUpdate(couponCode)

                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Coupon not found"
                        )
                );
    }


    // ==========================================
    // 6. FIND COUPON BY ID WITH LOCK
    // INCLUDING DELETED COUPONS
    // ==========================================

    private Coupon findCouponByIdForUpdate(
            Long couponId) {

        return couponRepository

                .findByIdForUpdate(couponId)

                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Coupon not found"
                        )
                );
    }


    // ==========================================
    // 7. VALIDATE COUPON AVAILABILITY
    // ==========================================

    private void validateCouponAvailability(
            Coupon coupon) {

        LocalDateTime now = LocalDateTime.now();


        // Reject deleted coupons.

        if (coupon.isDeleted()) {

            throw new CouponNotFoundException(
                    "Coupon not found"
            );
        }


        // Reject inactive coupons.

        if (!coupon.isActive()) {

            throw new CouponNotAvailableException(
                    "Coupon is inactive"
            );
        }


        // Reject coupons that have not started.

        if (now.isBefore(coupon.getStartDate())) {

            throw new CouponNotAvailableException(
                    "Coupon is not yet available"
            );
        }


        // Reject expired coupons.

        if (!now.isBefore(coupon.getEndDate())) {

            throw new CouponExpiredException(
                    "Coupon has expired"
            );
        }
    }


    // ==========================================
    // 8. VALIDATE MINIMUM ORDER AMOUNT
    // ==========================================

    private void validateMinimumOrderAmount(
            Coupon coupon,
            BigDecimal subtotal) {

        if (subtotal == null
                || subtotal.signum() <= 0) {

            throw new InvalidCouponException(
                    "Order subtotal must be positive"
            );
        }

        if (subtotal.compareTo(
                coupon.getMinimumOrderAmount()) < 0) {

            throw new MinimumOrderAmountException(
                    "Minimum order amount not satisfied"
            );
        }
    }


    // ==========================================
    // 9. VALIDATE TRANSACTIONAL USAGE LIMITS
    // ==========================================

    private void validateUsageLimits(
            Coupon coupon,
            Long customerId) {


        // No usage restrictions.

        if (coupon.getUsageLimit() == null
                && coupon.getPerCustomerLimit() == null) {

            return;
        }

        List<CouponUsage> countedUsages;


        // ======================================
        // VALIDATE OVERALL USAGE LIMIT
        // ======================================

        if (coupon.getUsageLimit() != null) {

            countedUsages = couponUsageRepository

                    .findCountedUsagesForUpdate(
                            coupon.getId(),
                            COUNTED_STATUSES
                    );

            if (countedUsages.size()
                    >= coupon.getUsageLimit()) {

                throw new CouponUsageLimitExceededException(
                        "Coupon usage limit has been reached"
                );
            }

        } else {

            countedUsages = couponUsageRepository

                    .findCustomerCountedUsagesForUpdate(
                            coupon.getId(),
                            customerId,
                            COUNTED_STATUSES
                    );
        }


        // ======================================
        // VALIDATE PER-CUSTOMER USAGE LIMIT
        // ======================================

        if (coupon.getPerCustomerLimit() != null) {

            long customerUsages = countedUsages

                    .stream()

                    .filter(usage ->

                            Objects.equals(
                                    usage.getCustomer().getId(),
                                    customerId
                            )
                    )

                    .count();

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
    // 10. VALIDATE DISCOUNT AMOUNT
    // ==========================================

    private void validateDiscountAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount) {


        // Validate calculated discount.

        if (discountAmount == null
                || discountAmount.signum() <= 0) {

            throw new InvalidCouponException(
                    "Coupon does not produce a valid discount"
            );
        }


        // Prevent discount exceeding subtotal.

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new InvalidCouponException(
                    "Discount cannot exceed order subtotal"
            );
        }


        // Calculate discounted merchandise subtotal.

        BigDecimal discountedSubtotal =
                subtotal.subtract(discountAmount);


        // Preserve the existing minimum discounted
        // merchandise subtotal restriction.
        //
        // Configurable final order amount limits
        // will be enforced by OrderService.

        if (discountedSubtotal.compareTo(
                MINIMUM_PAYMENT_AMOUNT) < 0) {

            throw new InvalidCouponException(
                    "Coupon would reduce the payable "
                    + "subtotal below $0.50"
            );
        }
    }


    // ==========================================
    // 11. PREPARE COUPON FOR CHECKOUT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public CouponPreparation prepareCouponForCheckout(

            String couponCode,

            Long customerId,

            BigDecimal subtotal) {


        // Coupon is optional.

        if (couponCode == null
                || couponCode.isBlank()) {

            return null;
        }


        // Retrieve current application configuration.

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Delegate to configuration-aware method.

        return prepareCouponForCheckout(
                couponCode,
                customerId,
                subtotal,
                settings
        );
    }


    // ==========================================
    // 11.1 PREPARE COUPON FOR CHECKOUT
    // WITH EXISTING CONFIGURATION SNAPSHOT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public CouponPreparation prepareCouponForCheckout(

            String couponCode,

            Long customerId,

            BigDecimal subtotal,

            ApplicationSettingSnapshot settings) {


        // ======================================
        // OPTIONAL COUPON
        // ======================================

        if (couponCode == null
                || couponCode.isBlank()) {

            return null;
        }


        // ======================================
        // GLOBAL COUPON CONFIGURATION
        // ======================================

        couponService.validateCouponEnabled(settings);


        // ======================================
        // VALIDATE CUSTOMER
        // ======================================

        if (customerId == null || customerId <= 0) {

            throw new InvalidCouponException(
                    "Valid customer ID is required"
            );
        }


        // ======================================
        // NORMALIZE COUPON CODE
        // ======================================

        String normalizedCode =
                normalizeCode(couponCode);


        // ======================================
        // RETRIEVE COUPON WITH WRITE LOCK
        // ======================================

        Coupon coupon =
                findCouponForUpdate(normalizedCode);


        // ======================================
        // VALIDATE COUPON AVAILABILITY
        // ======================================

        validateCouponAvailability(coupon);


        // ======================================
        // VALIDATE MINIMUM ORDER AMOUNT
        // ======================================

        validateMinimumOrderAmount(
                coupon,
                subtotal
        );


        // ======================================
        // VALIDATE USAGE LIMITS
        // ======================================

        validateUsageLimits(
                coupon,
                customerId
        );


        // ======================================
        // CALCULATE COUPON DISCOUNT
        // ======================================

        BigDecimal discountAmount =
                couponService.calculateDiscount(
                        coupon,
                        subtotal
                );


        // ======================================
        // VALIDATE DISCOUNT AMOUNT
        // ======================================

        validateDiscountAmount(
                subtotal,
                discountAmount
        );


        // ======================================
        // RETURN COUPON PREPARATION
        // ======================================

        return new CouponPreparation(

                coupon.getId(),

                customerId,

                coupon.getCode(),

                subtotal,

                discountAmount
        );
    }


    // ==========================================
    // 12. VALIDATE ORDER FOR RESERVATION
    // ==========================================

    private void validateOrderForReservation(
            Order order,
            CouponPreparation preparation) {


        // Validate persisted order.

        if (order == null || order.getId() == null) {

            throw new InvalidCouponException(
                    "Persisted order is required"
            );
        }


        // Coupon can only be reserved for
        // a pending-payment order.

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidCouponUsageStatusException(
                    "Coupon can only be reserved "
                    + "for a pending-payment order"
            );
        }


        // Validate customer association.

        if (!Objects.equals(
                order.getCustomer().getId(),
                preparation.customerId())) {

            throw new InvalidCouponException(
                    "Coupon customer does not match "
                    + "the order customer"
            );
        }


        // Validate coupon code consistency.

        if (!Objects.equals(
                order.getCouponCode(),
                preparation.couponCode())) {

            throw new InvalidCouponException(
                    "Coupon code does not match "
                    + "the order coupon code"
            );
        }


        // Subtotal already includes product discounts.

        if (order.getSubtotal().compareTo(
                preparation.subtotal()) != 0) {

            throw new InvalidCouponException(
                    "Coupon subtotal does not match "
                    + "the order subtotal"
            );
        }


        // Discount amount represents coupon discount only.

        if (order.getDiscountAmount().compareTo(
                preparation.discountAmount()) != 0) {

            throw new InvalidCouponException(
                    "Coupon discount does not match "
                    + "the order discount"
            );
        }


        // Preserve supported payment currency.

        if (!"USD".equals(order.getCurrency())) {

            throw new InvalidCouponException(
                    "Unsupported coupon currency"
            );
        }


        // Validate technical minimum payment amount.

        if (order.getTotalAmount().compareTo(
                MINIMUM_PAYMENT_AMOUNT) < 0) {

            throw new InvalidCouponException(
                    "Order total is below "
                    + "the minimum payment amount"
            );
        }
    }


    // ==========================================
    // 13. RESERVE COUPON FOR ORDER
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void reserveCoupon(

            Order order,

            CouponPreparation preparation) {


        // No reservation required without a coupon.

        if (preparation == null) {

            return;
        }


        // Retrieve application configuration.

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Delegate to configuration-aware method.

        reserveCoupon(
                order,
                preparation,
                settings
        );
    }


    // ==========================================
    // 13.1 RESERVE COUPON FOR ORDER
    // WITH EXISTING CONFIGURATION SNAPSHOT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void reserveCoupon(

            Order order,

            CouponPreparation preparation,

            ApplicationSettingSnapshot settings) {


        // ======================================
        // OPTIONAL COUPON
        // ======================================

        if (preparation == null) {

            return;
        }


        // ======================================
        // VALIDATE ORDER CONSISTENCY
        // ======================================

        validateOrderForReservation(
                order,
                preparation
        );


        // ======================================
        // LOCK COUPON
        // ======================================

        Coupon coupon =
                findCouponByIdForUpdate(
                        preparation.couponId()
                );


        // ======================================
        // CHECK EXISTING RESERVATION
        // ======================================

        CouponUsage existingUsage =
                couponUsageRepository

                        .findByOrderIdForUpdate(
                                order.getId()
                        )

                        .orElse(null);


        // ======================================
        // IDEMPOTENT RESERVATION HANDLING
        // ======================================

        if (existingUsage != null) {

            boolean sameReservation =

                    Objects.equals(
                            existingUsage.getCoupon().getId(),
                            preparation.couponId()
                    )

                    && Objects.equals(
                            existingUsage.getCustomer().getId(),
                            preparation.customerId()
                    )

                    && Objects.equals(
                            existingUsage.getCouponCode(),
                            preparation.couponCode()
                    )

                    && existingUsage.getOrderSubtotal()
                            .compareTo(
                                    preparation.subtotal()
                            ) == 0

                    && existingUsage.getDiscountAmount()
                            .compareTo(
                                    preparation.discountAmount()
                            ) == 0

                    && existingUsage.getUsageStatus()
                            == CouponUsageStatus.RESERVED;


            // Existing identical reservations remain valid
            // even when global coupons are disabled.

            if (sameReservation) {

                return;
            }


            // Prevent duplicate or conflicting reservations.

            throw new InvalidCouponUsageStatusException(
                    "Order already has a different "
                    + "coupon usage record"
            );
        }


        // ======================================
        // GLOBAL COUPON CONFIGURATION
        // ======================================

        // Only new reservations require coupons
        // to be globally enabled.

        couponService.validateCouponEnabled(settings);


        // ======================================
        // REVALIDATE COUPON AVAILABILITY
        // ======================================

        validateCouponAvailability(coupon);


        // ======================================
        // REVALIDATE MINIMUM ORDER AMOUNT
        // ======================================

        validateMinimumOrderAmount(
                coupon,
                order.getSubtotal()
        );


        // ======================================
        // REVALIDATE USAGE LIMITS
        // ======================================

        validateUsageLimits(
                coupon,
                order.getCustomer().getId()
        );


        // ======================================
        // RECALCULATE COUPON DISCOUNT
        // ======================================

        BigDecimal currentDiscount =
                couponService.calculateDiscount(
                        coupon,
                        order.getSubtotal()
                );


        // ======================================
        // VALIDATE CURRENT DISCOUNT
        // ======================================

        validateDiscountAmount(
                order.getSubtotal(),
                currentDiscount
        );


        // ======================================
        // VALIDATE COUPON CONFIGURATION
        // CONSISTENCY
        // ======================================

        if (!Objects.equals(
                coupon.getCode(),
                preparation.couponCode())

                || currentDiscount.compareTo(
                        preparation.discountAmount()
                ) != 0) {

            throw new InvalidCouponException(
                    "Coupon configuration has changed"
            );
        }


        // ======================================
        // CREATE COUPON USAGE ENTITY
        // ======================================

        CouponUsage usage = new CouponUsage();


        // Entity associations.

        usage.setCoupon(coupon);

        usage.setCustomer(order.getCustomer());

        usage.setOrder(order);


        // Historical coupon information.

        usage.setCouponCode(coupon.getCode());

        usage.setDiscountType(
                coupon.getDiscountType()
        );

        usage.setDiscountValue(
                coupon.getDiscountValue()
        );


        // Historical pricing information.

        usage.setOrderSubtotal(
                order.getSubtotal()
        );

        usage.setDiscountAmount(
                preparation.discountAmount()
        );


        // Reservation status.

        usage.setUsageStatus(
                CouponUsageStatus.RESERVED
        );


        // Reservation timestamp.

        usage.setReservedAt(
                LocalDateTime.now()
        );


        // ======================================
        // SAVE COUPON RESERVATION
        // ======================================

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 14. FIND ORDER COUPON WITH LOCK
    // ==========================================

    private CouponUsage findOrderCouponForUpdate(
            Order order) {


        // Validate persisted order.

        if (order == null || order.getId() == null) {

            throw new IllegalArgumentException(
                    "Persisted order is required"
            );
        }


        // The caller must already hold the order lock.

        String couponCode = order.getCouponCode();

        BigDecimal couponDiscount =

                order.getDiscountAmount() == null

                        ? BigDecimal.ZERO

                        : order.getDiscountAmount();


        // ======================================
        // HANDLE ORDERS WITHOUT COUPONS
        // ======================================

        // Product discounts alone do not require
        // a coupon reservation.

        if (couponCode == null
                || couponCode.isBlank()) {

            if (couponDiscount.signum() != 0) {

                throw new IllegalStateException(
                        "Order has a coupon discount "
                        + "but no coupon code"
                );
            }

            return null;
        }


        // ======================================
        // VALIDATE COUPON DISCOUNT
        // ======================================

        if (couponDiscount.signum() <= 0) {

            throw new IllegalStateException(
                    "Order has a coupon code "
                    + "but no valid coupon discount"
            );
        }


        // ======================================
        // LOCK COUPON INCLUDING DELETED COUPONS
        // ======================================

        Coupon coupon = couponRepository

                .findByCodeIncludingDeletedForUpdate(
                        couponCode
                )

                .orElseThrow(() ->
                        new CouponNotFoundException(
                                "Order coupon not found"
                        )
                );


        // ======================================
        // LOCK COUPON USAGE
        // ======================================

        // Always lock the coupon before the usage.

        CouponUsage usage = couponUsageRepository

                .findByOrderIdForUpdate(
                        order.getId()
                )

                .orElseThrow(() ->
                        new CouponUsageNotFoundException(
                                "Coupon reservation not found"
                        )
                );


        // ======================================
        // VALIDATE COUPON ASSOCIATION
        // ======================================

        if (!Objects.equals(
                usage.getCoupon().getId(),
                coupon.getId())) {

            throw new IllegalStateException(
                    "Coupon reservation does not match "
                    + "the order coupon"
            );
        }


        // ======================================
        // VALIDATE CUSTOMER ASSOCIATION
        // ======================================

        if (!Objects.equals(
                usage.getCustomer().getId(),
                order.getCustomer().getId())) {

            throw new IllegalStateException(
                    "Coupon reservation does not match "
                    + "the order customer"
            );
        }


        // ======================================
        // VALIDATE HISTORICAL COUPON CODE
        // ======================================

        if (!Objects.equals(
                usage.getCouponCode(),
                couponCode)) {

            throw new IllegalStateException(
                    "Coupon reservation code mismatch"
            );
        }


        // ======================================
        // VALIDATE HISTORICAL SUBTOTAL
        // ======================================

        if (usage.getOrderSubtotal().compareTo(
                order.getSubtotal()) != 0) {

            throw new IllegalStateException(
                    "Coupon reservation subtotal mismatch"
            );
        }


        // ======================================
        // VALIDATE HISTORICAL DISCOUNT
        // ======================================

        if (usage.getDiscountAmount().compareTo(
                couponDiscount) != 0) {

            throw new IllegalStateException(
                    "Coupon reservation discount mismatch"
            );
        }


        // Return locked coupon usage.

        return usage;
    }


    // ==========================================
    // 15. REDEEM COUPON
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void redeemCoupon(Order order) {


        // ======================================
        // FIND EXISTING COUPON RESERVATION
        // ======================================

        CouponUsage usage =
                findOrderCouponForUpdate(order);


        // No coupon applied to the order.

        if (usage == null) {

            return;
        }


        // ======================================
        // IDEMPOTENT REDEMPTION
        // ======================================

        if (usage.getUsageStatus()
                == CouponUsageStatus.REDEEMED) {

            return;
        }


        // ======================================
        // VALIDATE RESERVATION STATUS
        // ======================================

        if (usage.getUsageStatus()
                != CouponUsageStatus.RESERVED) {

            throw new InvalidCouponUsageStatusException(
                    "Only reserved coupons can be redeemed"
            );
        }


        // ======================================
        // REDEEM EXISTING COUPON
        // ======================================

        // Do not check current global coupon configuration.
        //
        // Existing reservations must remain redeemable
        // after successful payment even when coupons
        // have been disabled or expired.

        usage.setUsageStatus(
                CouponUsageStatus.REDEEMED
        );

        usage.setRedeemedAt(
                LocalDateTime.now()
        );


        // Save redemption.

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 16. RELEASE COUPON
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseCoupon(

            Order order,

            String releaseReason) {


        // ======================================
        // FIND EXISTING COUPON RESERVATION
        // ======================================

        CouponUsage usage =
                findOrderCouponForUpdate(order);


        // No coupon applied to the order.

        if (usage == null) {

            return;
        }


        // ======================================
        // IDEMPOTENT RELEASE
        // ======================================

        if (usage.getUsageStatus()
                == CouponUsageStatus.RELEASED) {

            return;
        }


        // ======================================
        // VALIDATE RESERVATION STATUS
        // ======================================

        if (usage.getUsageStatus()
                != CouponUsageStatus.RESERVED) {

            throw new InvalidCouponUsageStatusException(
                    "Only reserved coupons can be released"
            );
        }


        // ======================================
        // VALIDATE RELEASE REASON
        // ======================================

        if (releaseReason == null

                || releaseReason.isBlank()

                || releaseReason.trim().length() > 500) {

            throw new IllegalArgumentException(
                    "Valid coupon release reason is required"
            );
        }


        // ======================================
        // RELEASE EXISTING COUPON
        // ======================================

        // Do not check current global coupon configuration.
        //
        // Existing reservations must remain releasable
        // during cancellation or expiration.

        usage.setUsageStatus(
                CouponUsageStatus.RELEASED
        );

        usage.setReleasedAt(
                LocalDateTime.now()
        );

        usage.setReleaseReason(
                releaseReason.trim()
        );


        // Save released reservation.

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 17. MAP ENTITY TO RESPONSE
    // ==========================================

    private CouponUsageResponse mapToResponse(
            CouponUsage usage) {

        CouponUsageResponse response =
                new CouponUsageResponse();


        // ======================================
        // COUPON INFORMATION
        // ======================================

        response.setId(
                usage.getId()
        );

        response.setCouponId(
                usage.getCoupon().getId()
        );

        response.setCouponCode(
                usage.getCouponCode()
        );

        response.setDiscountType(
                usage.getDiscountType()
        );

        response.setDiscountValue(
                usage.getDiscountValue()
        );


        // ======================================
        // CUSTOMER INFORMATION
        // ======================================

        response.setCustomerId(
                usage.getCustomer().getId()
        );


        // ======================================
        // ORDER INFORMATION
        // ======================================

        response.setOrderId(
                usage.getOrder().getId()
        );

        response.setOrderNumber(
                usage.getOrder().getOrderNumber()
        );


        // ======================================
        // HISTORICAL PRICING INFORMATION
        // ======================================

        response.setOrderSubtotal(
                usage.getOrderSubtotal()
        );

        response.setDiscountAmount(
                usage.getDiscountAmount()
        );

        response.setDiscountedSubtotal(
                usage.getDiscountedSubtotal()
        );


        // Preserve original order currency.
        //
        // Historical records must not depend on
        // current application configuration.

        response.setCurrency(
                usage.getOrder().getCurrency()
        );


        // ======================================
        // COUPON USAGE STATUS
        // ======================================

        response.setUsageStatus(
                usage.getUsageStatus()
        );

        response.setCountedTowardsLimit(
                usage.isCountedTowardsLimit()
        );


        // ======================================
        // COUPON LIFECYCLE TIMESTAMPS
        // ======================================

        response.setReservedAt(
                usage.getReservedAt()
        );

        response.setRedeemedAt(
                usage.getRedeemedAt()
        );

        response.setReleasedAt(
                usage.getReleasedAt()
        );

        response.setReleaseReason(
                usage.getReleaseReason()
        );


        // ======================================
        // AUDIT TIMESTAMPS
        // ======================================

        response.setCreatedAt(
                usage.getCreatedAt()
        );

        response.setUpdatedAt(
                usage.getUpdatedAt()
        );


        // Return response.

        return response;
    }


    // ==========================================
    // 18. GET CUSTOMER COUPON HISTORY
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PageResponse<CouponUsageResponse>
            getCustomerCouponHistory(

                    String email,

                    CouponUsageStatus usageStatus,

                    int page,

                    int size,

                    String sortBy,

                    String sortDirection) {


        // ======================================
        // FIND AUTHENTICATED CUSTOMER
        // ======================================

        Customer customer = findCustomer(email);


        // ======================================
        // CREATE PAGINATION
        // ======================================

        Pageable pageable =
                CouponUsagePagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );


        // ======================================
        // RETRIEVE CUSTOMER COUPON HISTORY
        // ======================================

        Page<CouponUsage> usages;


        // Filter by usage status.

        if (usageStatus != null) {

            usages = couponUsageRepository

                    .findByCustomerIdAndUsageStatus(
                            customer.getId(),
                            usageStatus,
                            pageable
                    );

        } else {

            // Retrieve all customer-owned usages.

            usages = couponUsageRepository

                    .findByCustomerId(
                            customer.getId(),
                            pageable
                    );
        }


        // ======================================
        // RETURN PAGINATED RESPONSE
        // ======================================

        return new PageResponse<>(
                usages.map(this::mapToResponse)
        );
    }


    // ==========================================
    // 19. GET CUSTOMER ORDER COUPON
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public CouponUsageResponse getCustomerOrderCoupon(

            String email,

            Long orderId) {


        // ======================================
        // FIND AUTHENTICATED CUSTOMER
        // ======================================

        Customer customer = findCustomer(email);


        // ======================================
        // VALIDATE ORDER OWNERSHIP
        // ======================================

        orderRepository

                .findByIdAndCustomerId(
                        orderId,
                        customer.getId()
                )

                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );


        // ======================================
        // RETRIEVE CUSTOMER-OWNED COUPON USAGE
        // ======================================

        CouponUsage usage = couponUsageRepository

                .findByOrderIdAndCustomerId(
                        orderId,
                        customer.getId()
                )

                .orElseThrow(() ->
                        new CouponUsageNotFoundException(
                                "No coupon associated with this order"
                        )
                );


        // Return historical coupon information.

        return mapToResponse(usage);
    }


    // ==========================================
    // 20. GET ADMIN COUPON USAGE HISTORY
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<CouponUsageResponse>
            getCouponUsageHistory(

                    Long couponId,

                    CouponUsageStatus usageStatus,

                    int page,

                    int size,

                    String sortBy,

                    String sortDirection) {


        // ======================================
        // VALIDATE COUPON EXISTS
        // ======================================

        // Includes deleted coupons because
        // historical records must remain accessible.

        if (!couponRepository.existsById(couponId)) {

            throw new CouponNotFoundException(
                    "Coupon not found"
            );
        }


        // ======================================
        // CREATE PAGINATION
        // ======================================

        Pageable pageable =
                CouponUsagePagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );


        // ======================================
        // RETRIEVE COUPON USAGE HISTORY
        // ======================================

        Page<CouponUsage> usages;


        // Filter by usage status.

        if (usageStatus != null) {

            usages = couponUsageRepository

                    .findByCouponIdAndUsageStatus(
                            couponId,
                            usageStatus,
                            pageable
                    );

        } else {

            // Retrieve all coupon usages.

            usages = couponUsageRepository

                    .findByCouponId(
                            couponId,
                            pageable
                    );
        }


        // ======================================
        // RETURN PAGINATED RESPONSE
        // ======================================

        return new PageResponse<>(
                usages.map(this::mapToResponse)
        );
    }


    // ==========================================
    // 21. GET COUPON USAGE BY ID
    // ==========================================

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public CouponUsageResponse getCouponUsageById(
            Long usageId) {


        // ======================================
        // RETRIEVE COUPON USAGE
        // ======================================

        CouponUsage usage = couponUsageRepository

                .findById(usageId)

                .orElseThrow(() ->
                        new CouponUsageNotFoundException(
                                "Coupon usage not found"
                        )
                );


        // Return coupon usage information.

        return mapToResponse(usage);
    }
}