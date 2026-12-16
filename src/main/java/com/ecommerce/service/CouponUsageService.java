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

    private static final BigDecimal MINIMUM_PAYMENT_AMOUNT =
            new BigDecimal("0.50");

    private static final List<CouponUsageStatus>
            COUNTED_STATUSES = List.of(
                    CouponUsageStatus.RESERVED,
                    CouponUsageStatus.REDEEMED
            );

    private final CouponRepository couponRepository;

    private final CouponUsageRepository couponUsageRepository;

    private final CustomerRepository customerRepository;

    private final OrderRepository orderRepository;

    private final CouponService couponService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CouponUsageService(
            CouponRepository couponRepository,
            CouponUsageRepository couponUsageRepository,
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            CouponService couponService) {

        this.couponRepository = couponRepository;

        this.couponUsageRepository = couponUsageRepository;

        this.customerRepository = customerRepository;

        this.orderRepository = orderRepository;

        this.couponService = couponService;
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

        if (coupon.getUsageLimit() == null
                && coupon.getPerCustomerLimit() == null) {

            return;
        }

        List<CouponUsage> countedUsages;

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

        if (discountAmount == null
                || discountAmount.signum() <= 0) {

            throw new InvalidCouponException(
                    "Coupon does not produce a valid discount"
            );
        }

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new InvalidCouponException(
                    "Discount cannot exceed order subtotal"
            );
        }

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
    // 11. PREPARE COUPON FOR CHECKOUT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public CouponPreparation prepareCouponForCheckout(

            String couponCode,

            Long customerId,

            BigDecimal subtotal) {

        if (couponCode == null
                || couponCode.isBlank()) {

            return null;
        }

        if (customerId == null || customerId <= 0) {

            throw new InvalidCouponException(
                    "Valid customer ID is required"
            );
        }

        String normalizedCode =
                normalizeCode(couponCode);

        Coupon coupon =
                findCouponForUpdate(normalizedCode);

        validateCouponAvailability(coupon);

        validateMinimumOrderAmount(
                coupon,
                subtotal
        );

        validateUsageLimits(
                coupon,
                customerId
        );

        BigDecimal discountAmount =
                couponService.calculateDiscount(
                        coupon,
                        subtotal
                );

        validateDiscountAmount(
                subtotal,
                discountAmount
        );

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

 // ==========================================
 // 12. VALIDATE ORDER FOR RESERVATION
 // ==========================================

 private void validateOrderForReservation(
         Order order,
         CouponPreparation preparation) {

     if (order == null || order.getId() == null) {

         throw new InvalidCouponException(
                 "Persisted order is required"
         );
     }

     if (order.getOrderStatus()
             != OrderStatus.PENDING_PAYMENT) {

         throw new InvalidCouponUsageStatusException(
                 "Coupon can only be reserved "
                 + "for a pending-payment order"
         );
     }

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

     if (!"USD".equals(order.getCurrency())) {

         throw new InvalidCouponException(
                 "Unsupported coupon currency"
         );
     }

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

        if (preparation == null) {

            return;
        }

        validateOrderForReservation(
                order,
                preparation
        );

        Coupon coupon =
                findCouponByIdForUpdate(
                        preparation.couponId()
                );

        CouponUsage existingUsage =
                couponUsageRepository
                .findByOrderIdForUpdate(order.getId())
                .orElse(null);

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

                    && existingUsage.getCouponCode().equals(
                            preparation.couponCode()
                    )

                    && existingUsage.getOrderSubtotal()
                       .compareTo(preparation.subtotal()) == 0

                    && existingUsage.getDiscountAmount()
                       .compareTo(preparation.discountAmount()) == 0

                    && existingUsage.getUsageStatus()
                       == CouponUsageStatus.RESERVED;

            if (sameReservation) {

                return;
            }

            throw new InvalidCouponUsageStatusException(
                    "Order already has a different "
                    + "coupon usage record"
            );
        }

        // Revalidate before creating the reservation.

        validateCouponAvailability(coupon);

        validateMinimumOrderAmount(
                coupon,
                order.getSubtotal()
        );

        validateUsageLimits(
                coupon,
                order.getCustomer().getId()
        );

        BigDecimal currentDiscount =
                couponService.calculateDiscount(
                        coupon,
                        order.getSubtotal()
                );

        validateDiscountAmount(
                order.getSubtotal(),
                currentDiscount
        );

        if (!coupon.getCode().equals(
                preparation.couponCode())

                || currentDiscount.compareTo(
                        preparation.discountAmount()) != 0) {

            throw new InvalidCouponException(
                    "Coupon configuration has changed"
            );
        }

        CouponUsage usage = new CouponUsage();

        usage.setCoupon(coupon);

        usage.setCustomer(order.getCustomer());

        usage.setOrder(order);

        usage.setCouponCode(coupon.getCode());

        usage.setDiscountType(
                coupon.getDiscountType()
        );

        usage.setDiscountValue(
                coupon.getDiscountValue()
        );

        usage.setOrderSubtotal(
                order.getSubtotal()
        );

        usage.setDiscountAmount(
                preparation.discountAmount()
        );

        usage.setUsageStatus(
                CouponUsageStatus.RESERVED
        );

        usage.setReservedAt(
                LocalDateTime.now()
        );

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 14. FIND ORDER COUPON WITH LOCK
    // ==========================================

 // ==========================================
 // 14. FIND ORDER COUPON WITH LOCK
 // ==========================================

 private CouponUsage findOrderCouponForUpdate(
         Order order) {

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

     // Product discounts alone do not require
     // a coupon reservation.

     if (couponCode == null || couponCode.isBlank()) {

         if (couponDiscount.signum() != 0) {

             throw new IllegalStateException(
                     "Order has a coupon discount "
                     + "but no coupon code"
             );
         }

         return null;
     }

     if (couponDiscount.signum() <= 0) {

         throw new IllegalStateException(
                 "Order has a coupon code "
                 + "but no valid coupon discount"
         );
     }

     // Lock coupon first, including deleted coupons.

     Coupon coupon = couponRepository
             .findByCodeIncludingDeletedForUpdate(
                     couponCode
             )
             .orElseThrow(() ->
                     new CouponNotFoundException(
                             "Order coupon not found"
                     )
             );

     // Lock the coupon usage after locking the coupon.

     CouponUsage usage = couponUsageRepository
             .findByOrderIdForUpdate(order.getId())
             .orElseThrow(() ->
                     new CouponUsageNotFoundException(
                             "Coupon reservation not found"
                     )
             );

     // Validate coupon association.

     if (!Objects.equals(
             usage.getCoupon().getId(),
             coupon.getId())) {

         throw new IllegalStateException(
                 "Coupon reservation does not match "
                 + "the order coupon"
         );
     }

     // Validate customer association.

     if (!Objects.equals(
             usage.getCustomer().getId(),
             order.getCustomer().getId())) {

         throw new IllegalStateException(
                 "Coupon reservation does not match "
                 + "the order customer"
         );
     }

     // Validate historical coupon code.

     if (!Objects.equals(
             usage.getCouponCode(),
             couponCode)) {

         throw new IllegalStateException(
                 "Coupon reservation code mismatch"
         );
     }

     // Validate historical pricing snapshots.

     if (usage.getOrderSubtotal().compareTo(
             order.getSubtotal()) != 0) {

         throw new IllegalStateException(
                 "Coupon reservation subtotal mismatch"
         );
     }

     if (usage.getDiscountAmount().compareTo(
             couponDiscount) != 0) {

         throw new IllegalStateException(
                 "Coupon reservation discount mismatch"
         );
     }

     return usage;
 }

    // ==========================================
    // 15. REDEEM COUPON
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void redeemCoupon(Order order) {

        CouponUsage usage =
                findOrderCouponForUpdate(order);

        if (usage == null) {

            return;
        }

        if (usage.getUsageStatus()
                == CouponUsageStatus.REDEEMED) {

            return;
        }

        if (usage.getUsageStatus()
                != CouponUsageStatus.RESERVED) {

            throw new InvalidCouponUsageStatusException(
                    "Only reserved coupons can be redeemed"
            );
        }

        usage.setUsageStatus(
                CouponUsageStatus.REDEEMED
        );

        usage.setRedeemedAt(
                LocalDateTime.now()
        );

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 16. RELEASE COUPON
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseCoupon(

            Order order,

            String releaseReason) {

        CouponUsage usage =
                findOrderCouponForUpdate(order);

        if (usage == null) {

            return;
        }

        if (usage.getUsageStatus()
                == CouponUsageStatus.RELEASED) {

            return;
        }

        if (usage.getUsageStatus()
                != CouponUsageStatus.RESERVED) {

            throw new InvalidCouponUsageStatusException(
                    "Only reserved coupons can be released"
            );
        }

        if (releaseReason == null
                || releaseReason.isBlank()
                || releaseReason.trim().length() > 500) {

            throw new IllegalArgumentException(
                    "Valid coupon release reason is required"
            );
        }

        usage.setUsageStatus(
                CouponUsageStatus.RELEASED
        );

        usage.setReleasedAt(
                LocalDateTime.now()
        );

        usage.setReleaseReason(
                releaseReason.trim()
        );

        couponUsageRepository.saveAndFlush(usage);
    }


    // ==========================================
    // 17. MAP ENTITY TO RESPONSE
    // ==========================================

    private CouponUsageResponse mapToResponse(
            CouponUsage usage) {

        CouponUsageResponse response =
                new CouponUsageResponse();

        response.setId(usage.getId());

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

        response.setCustomerId(
                usage.getCustomer().getId()
        );

        response.setOrderId(
                usage.getOrder().getId()
        );

        response.setOrderNumber(
                usage.getOrder().getOrderNumber()
        );

        response.setOrderSubtotal(
                usage.getOrderSubtotal()
        );

        response.setDiscountAmount(
                usage.getDiscountAmount()
        );

        response.setDiscountedSubtotal(
                usage.getDiscountedSubtotal()
        );

        response.setCurrency(
                usage.getOrder().getCurrency()
        );

        response.setUsageStatus(
                usage.getUsageStatus()
        );

        response.setCountedTowardsLimit(
                usage.isCountedTowardsLimit()
        );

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

        response.setCreatedAt(
                usage.getCreatedAt()
        );

        response.setUpdatedAt(
                usage.getUpdatedAt()
        );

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

        Customer customer = findCustomer(email);

        Pageable pageable =
                CouponUsagePagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<CouponUsage> usages;

        if (usageStatus != null) {

            usages = couponUsageRepository
                    .findByCustomerIdAndUsageStatus(
                            customer.getId(),
                            usageStatus,
                            pageable
                    );

        } else {

            usages = couponUsageRepository
                    .findByCustomerId(
                            customer.getId(),
                            pageable
                    );
        }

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

        Customer customer = findCustomer(email);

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

        if (!couponRepository.existsById(couponId)) {

            throw new CouponNotFoundException(
                    "Coupon not found"
            );
        }

        Pageable pageable =
                CouponUsagePagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<CouponUsage> usages;

        if (usageStatus != null) {

            usages = couponUsageRepository
                    .findByCouponIdAndUsageStatus(
                            couponId,
                            usageStatus,
                            pageable
                    );

        } else {

            usages = couponUsageRepository
                    .findByCouponId(
                            couponId,
                            pageable
                    );
        }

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

        CouponUsage usage = couponUsageRepository
                .findById(usageId)
                .orElseThrow(() ->
                        new CouponUsageNotFoundException(
                                "Coupon usage not found"
                        )
                );

        return mapToResponse(usage);
    }

}