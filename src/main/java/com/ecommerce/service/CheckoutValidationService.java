package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.CheckoutAddressResponse;
import com.ecommerce.dto.CheckoutCouponResponse;
import com.ecommerce.dto.CheckoutItemResponse;
import com.ecommerce.dto.CheckoutPaymentMethodResponse;
import com.ecommerce.dto.CheckoutPricingResponse;
import com.ecommerce.dto.CheckoutValidationResponse;

import com.ecommerce.entity.Customer;

import com.ecommerce.enums.CheckoutValidationCode;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.Role;

@Service
public class CheckoutValidationService {

    private final CartConfigurationService
            cartConfigurationService;

    private final PaymentConfigurationService
            paymentConfigurationService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CheckoutValidationService(
            CartConfigurationService cartConfigurationService,
            PaymentConfigurationService paymentConfigurationService) {

        this.cartConfigurationService =
                cartConfigurationService;

        this.paymentConfigurationService =
                paymentConfigurationService;
    }


    // ==========================================
    // 2. VALIDATE CUSTOMER
    // ==========================================

    public void validateCustomer(
            Customer customer,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        if (customer == null
                || !customer.isActive()
                || customer.getRole() != Role.CUSTOMER) {

            validation.addError(
                    CheckoutValidationCode.CUSTOMER_INACTIVE,
                    "customer",
                    "An active customer account is required");
        }
    }


    // ==========================================
    // 3. VALIDATE APPLICATION CONFIGURATION
    // ==========================================

    public void validateApplicationConfiguration(
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        if (settings.isMaintenanceMode()) {

            validation.addError(
                    CheckoutValidationCode.MAINTENANCE_MODE_ENABLED,
                    "checkout",
                    "Checkout is temporarily unavailable due to maintenance");
        }

        if (!settings.isCheckoutEnabled()) {

            validation.addError(
                    CheckoutValidationCode.CHECKOUT_DISABLED,
                    "checkout",
                    "Checkout is currently disabled");
        }
    }


    // ==========================================
    // 4. VALIDATE CART
    // ==========================================

    public void validateCart(
            List<CheckoutItemResponse> items,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        if (items == null || items.isEmpty()) {

            validation.addError(
                    CheckoutValidationCode.CART_EMPTY,
                    "cart",
                    "Your shopping cart is empty");

            return;
        }

        int maximumCartItems =
                cartConfigurationService
                        .getMaximumCartItems(settings);

        if (items.size() > maximumCartItems) {

            validation.addError(
                    CheckoutValidationCode.CART_ITEM_LIMIT_EXCEEDED,
                    "cart",
                    "Shopping cart cannot contain more than "
                            + maximumCartItems
                            + " distinct items");
        }

        for (CheckoutItemResponse item : items) {

            validateCartItem(
                    item,
                    settings,
                    validation);
        }
    }


    // ==========================================
    // 5. VALIDATE INDIVIDUAL CART ITEM
    // ==========================================

    public void validateCartItem(
            CheckoutItemResponse item,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        if (item == null) {

            validation.addError(
                    CheckoutValidationCode.PRODUCT_UNAVAILABLE,
                    "items",
                    "Shopping cart contains an invalid item");

            return;
        }

        boolean quantityValid =
                validateItemQuantity(
                        item,
                        settings,
                        validation);

        boolean productAvailable =
                validateProductAvailability(
                        item,
                        validation);

        boolean priceValid =
                validateProductPrice(
                        item,
                        validation);

        boolean sufficientStock = false;

        if (productAvailable && quantityValid) {

            sufficientStock =
                    validateInventoryAvailability(
                            item,
                            validation);
        }

        item.setQuantityValid(quantityValid);

        item.setPriceValid(priceValid);

        item.setSufficientStock(sufficientStock);

        boolean checkoutEligible =

                quantityValid

                && productAvailable

                && priceValid

                && sufficientStock;

        item.setCheckoutEligible(checkoutEligible);

        item.setAvailabilityMessage(
                resolveAvailabilityMessage(item));
    }


    // ==========================================
    // 6. VALIDATE ITEM QUANTITY
    // ==========================================

    public boolean validateItemQuantity(
            CheckoutItemResponse item,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        Objects.requireNonNull(
                item,
                "Checkout item is required");

        int maximumQuantity =
                cartConfigurationService
                        .getMaximumQuantityPerItem(settings);

        item.setMaximumAllowedQuantity(
                maximumQuantity);

        if (item.getQuantity() <= 0) {

            validation.addProductError(
                    CheckoutValidationCode.INVALID_QUANTITY,
                    "quantity",
                    "Product quantity must be greater than zero",
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        if (item.getQuantity() > maximumQuantity) {

            validation.addProductError(
                    CheckoutValidationCode.QUANTITY_LIMIT_EXCEEDED,
                    "quantity",
                    "Maximum allowed quantity per product is "
                            + maximumQuantity,
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        return true;
    }


    // ==========================================
    // 7. VALIDATE PRODUCT AVAILABILITY
    // ==========================================

    public boolean validateProductAvailability(
            CheckoutItemResponse item,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        Objects.requireNonNull(
                item,
                "Checkout item is required");

        if (item.getProductId() == null
                || !item.isProductAvailable()) {

            validation.addProductError(
                    CheckoutValidationCode.PRODUCT_UNAVAILABLE,
                    "product",
                    getProductName(item)
                            + " is no longer available",
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        return true;
    }


    // ==========================================
    // 8. VALIDATE PRODUCT PRICE
    // ==========================================

    public boolean validateProductPrice(
            CheckoutItemResponse item,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        Objects.requireNonNull(
                item,
                "Checkout item is required");

        BigDecimal originalUnitPrice =
                item.getOriginalUnitPrice();

        BigDecimal unitPrice =
                item.getUnitPrice();

        if (originalUnitPrice == null

                || unitPrice == null

                || originalUnitPrice.signum() <= 0

                || unitPrice.signum() <= 0

                || unitPrice.compareTo(originalUnitPrice) > 0

                || !hasValidMonetaryPrecision(originalUnitPrice)

                || !hasValidMonetaryPrecision(unitPrice)) {

            validation.addProductError(
                    CheckoutValidationCode.INVALID_PRODUCT_PRICE,
                    "price",
                    "Invalid price for " + getProductName(item),
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        if (item.getQuantity() > 0) {

            BigDecimal quantity =
                    BigDecimal.valueOf(item.getQuantity());

            BigDecimal expectedOriginalSubtotal =
                    originalUnitPrice.multiply(quantity);

            BigDecimal expectedSubtotal =
                    unitPrice.multiply(quantity);

            BigDecimal expectedSavings =
                    expectedOriginalSubtotal.subtract(
                            expectedSubtotal);

            BigDecimal expectedUnitDiscount =
                    originalUnitPrice.subtract(unitPrice);

            if (!amountEquals(
                        item.getOriginalSubtotal(),
                        expectedOriginalSubtotal)

                    || !amountEquals(
                        item.getSubtotal(),
                        expectedSubtotal)

                    || !amountEquals(
                        item.getTotalSavings(),
                        expectedSavings)

                    || !amountEquals(
                        item.getDiscountAmount(),
                        expectedUnitDiscount)) {

                validation.addProductError(
                        CheckoutValidationCode.INVALID_PRODUCT_PRICE,
                        "price",
                        "Inconsistent pricing for "
                                + getProductName(item),
                        item.getProductId(),
                        item.getCartItemId());

                return false;
            }
        }

        return true;
    }


    // ==========================================
    // 9. VALIDATE INVENTORY AVAILABILITY
    // ==========================================

    public boolean validateInventoryAvailability(
            CheckoutItemResponse item,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        Objects.requireNonNull(
                item,
                "Checkout item is required");

        int availableQuantity =
                item.getAvailableQuantity();

        int requestedQuantity =
                item.getQuantity();

        if (availableQuantity < 0) {

            validation.addProductError(
                    CheckoutValidationCode.INVENTORY_UNAVAILABLE,
                    "inventory",
                    "Inventory information is unavailable for "
                            + getProductName(item),
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        if (availableQuantity == 0) {

            validation.addProductError(
                    CheckoutValidationCode.OUT_OF_STOCK,
                    "inventory",
                    getProductName(item)
                            + " is out of stock",
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        if (requestedQuantity > availableQuantity) {

            validation.addProductError(
                    CheckoutValidationCode.INSUFFICIENT_STOCK,
                    "quantity",
                    "Only "
                            + availableQuantity
                            + " units are available for "
                            + getProductName(item),
                    item.getProductId(),
                    item.getCartItemId());

            return false;
        }

        if (item.isLowStock()) {

            validation.addProductWarning(
                    CheckoutValidationCode.LOW_STOCK,
                    "inventory",
                    "Limited stock available for "
                            + getProductName(item),
                    item.getProductId(),
                    item.getCartItemId());
        }

        return true;
    }


    // ==========================================
    // 10. RESOLVE ITEM AVAILABILITY MESSAGE
    // ==========================================

    private String resolveAvailabilityMessage(
            CheckoutItemResponse item) {

        if (!item.isProductAvailable()) {

            return "Product is unavailable";
        }

        if (!item.isQuantityValid()) {

            return "Invalid product quantity";
        }

        if (!item.isPriceValid()) {

            return "Product price is invalid";
        }

        if (item.getAvailableQuantity() < 0) {

            return "Inventory information is unavailable";
        }

        if (item.getAvailableQuantity() == 0) {

            return "Product is out of stock";
        }

        if (!item.isSufficientStock()) {

            return "Insufficient stock";
        }

        if (item.isLowStock()) {

            return "Limited stock available";
        }

        return "Product is available";
    }


    // ==========================================
    // 11. VALIDATE SHIPPING ADDRESS
    // ==========================================

    public void validateShippingAddress(
            Long selectedAddressId,
            CheckoutAddressResponse shippingAddress,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        if (selectedAddressId == null) {

            validation.addError(
                    CheckoutValidationCode.SHIPPING_ADDRESS_REQUIRED,
                    "addressId",
                    "Please select a shipping address");

            return;
        }

        if (selectedAddressId <= 0

                || shippingAddress == null

                || !Objects.equals(
                        selectedAddressId,
                        shippingAddress.getAddressId())) {

            validation.addError(
                    CheckoutValidationCode.INVALID_SHIPPING_ADDRESS,
                    "addressId",
                    "Selected shipping address is unavailable");

            return;
        }

        if (!hasRequiredAddressFields(shippingAddress)) {

            shippingAddress.setValid(false);

            shippingAddress.setValidationMessage(
                    "Shipping address information is incomplete");

            validation.addError(
                    CheckoutValidationCode.INCOMPLETE_SHIPPING_ADDRESS,
                    "addressId",
                    "Selected shipping address is incomplete");

            return;
        }

        if (!shippingAddress.isValid()) {

            validation.addError(
                    CheckoutValidationCode.INVALID_SHIPPING_ADDRESS,
                    "addressId",
                    "Selected shipping address is invalid");

            return;
        }

        shippingAddress.setValidationMessage(
                "Shipping address is valid");
    }


    // ==========================================
    // 12. CHECK REQUIRED ADDRESS FIELDS
    // ==========================================

    public boolean hasRequiredAddressFields(
            CheckoutAddressResponse address) {

        if (address == null) {

            return false;
        }

        return hasText(address.getFullName())

                && hasText(address.getPhone())

                && hasText(address.getAddressLine1())

                && hasText(address.getCity())

                && hasText(address.getState())

                && hasText(address.getPostalCode())

                && hasText(address.getCountry());
    }


    // ==========================================
    // 13. VALIDATE PAYMENT METHOD
    // ==========================================

    public void validatePaymentMethod(
            PaymentMethod selectedPaymentMethod,
            List<CheckoutPaymentMethodResponse> paymentMethods,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        boolean gatewayAvailable =
                paymentConfigurationService
                        .isPaymentGatewayEnabled();

        if (!gatewayAvailable) {

            validation.addError(
                    CheckoutValidationCode.PAYMENT_GATEWAY_UNAVAILABLE,
                    "paymentMethod",
                    "Payment gateway is currently unavailable");
        }

        if (selectedPaymentMethod == null) {

            validation.addError(
                    CheckoutValidationCode.PAYMENT_METHOD_REQUIRED,
                    "paymentMethod",
                    "Please select a payment method");

            return;
        }

        if (!settings.isPaymentMethodConfigured(
                selectedPaymentMethod)) {

            validation.addError(
                    CheckoutValidationCode.PAYMENT_METHOD_UNAVAILABLE,
                    "paymentMethod",
                    "Selected payment method is not enabled");

            return;
        }

        if (!gatewayAvailable) {

            return;
        }

        boolean methodAvailable =
                paymentConfigurationService
                        .isPaymentMethodAvailable(
                                selectedPaymentMethod,
                                settings);

        boolean listedAsAvailable =

                paymentMethods != null

                && paymentMethods.stream().anyMatch(method ->

                        method != null

                        && method.getPaymentMethod()
                                == selectedPaymentMethod

                        && method.isAvailable());

        if (!methodAvailable || !listedAsAvailable) {

            validation.addError(
                    CheckoutValidationCode.PAYMENT_METHOD_UNAVAILABLE,
                    "paymentMethod",
                    "Selected payment method is unavailable");
        }
    }


    // ==========================================
    // 14. VALIDATE COUPON
    // ==========================================

    public void validateCoupon(
            String requestedCouponCode,
            CheckoutCouponResponse coupon,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        if (!hasText(requestedCouponCode)) {

            return;
        }

        if (!settings.isCouponEnabled()) {

            validation.addError(
                    CheckoutValidationCode.COUPON_DISABLED,
                    "couponCode",
                    "Coupons are currently disabled");

            return;
        }

        if (coupon == null

                || !coupon.isCouponRequested()

                || coupon.getCouponCode() == null

                || !requestedCouponCode.trim().equalsIgnoreCase(
                        coupon.getCouponCode())) {

            validation.addError(
                    CheckoutValidationCode.INVALID_COUPON,
                    "couponCode",
                    "Coupon could not be validated");

            return;
        }

        if (!coupon.isValid()) {

            String message =
                    hasText(coupon.getMessage())

                            ? coupon.getMessage()

                            : "Coupon is invalid or unavailable";

            validation.addError(
                    CheckoutValidationCode.INVALID_COUPON,
                    "couponCode",
                    message);

            return;
        }

        if (!coupon.isApplied()

                || coupon.getDiscountAmount() == null

                || coupon.getDiscountAmount().signum() <= 0

                || coupon.getEligibleSubtotal() == null

                || coupon.getDiscountAmount().compareTo(
                        coupon.getEligibleSubtotal()) > 0) {

            validation.addError(
                    CheckoutValidationCode.INVALID_COUPON,
                    "couponCode",
                    "Coupon discount could not be applied");
        }
    }


    // ==========================================
    // 15. VALIDATE CHECKOUT PRICING
    // ==========================================

    public void validatePricing(
            CheckoutPricingResponse pricing,
            ApplicationSettingSnapshot settings,
            CheckoutValidationResponse validation) {

        validateSettings(settings);

        validateResponse(validation);

        if (pricing == null || !pricing.isPricingComplete()) {

            validation.addError(
                    CheckoutValidationCode.INVALID_ORDER_AMOUNT,
                    "pricing",
                    "Checkout pricing could not be calculated");

            return;
        }

        if (!hasConsistentPricing(pricing)) {

            pricing.setPricingComplete(false);

            validation.addError(
                    CheckoutValidationCode.INVALID_ORDER_AMOUNT,
                    "pricing",
                    "Checkout pricing is inconsistent");

            return;
        }

        BigDecimal totalAmount =
                pricing.getTotalAmount();

        if (totalAmount == null

                || totalAmount.signum() <= 0

                || !hasValidMonetaryPrecision(totalAmount)

                || !settings.getCurrency().equalsIgnoreCase(
                        pricing.getCurrency())) {

            pricing.setPricingComplete(false);

            validation.addError(
                    CheckoutValidationCode.INVALID_ORDER_AMOUNT,
                    "totalAmount",
                    "Final order amount is invalid");

            return;
        }

        BigDecimal minimumOrderAmount =
                paymentConfigurationService
                        .getMinimumOrderAmount(settings);

        BigDecimal maximumOrderAmount =
                paymentConfigurationService
                        .getMaximumOrderAmount(settings);

        pricing.setMinimumOrderAmount(
                minimumOrderAmount);

        pricing.setMaximumOrderAmount(
                maximumOrderAmount);

        boolean minimumOrderAmountMet =
                totalAmount.compareTo(
                        minimumOrderAmount) >= 0;

        boolean maximumOrderAmountExceeded =
                totalAmount.compareTo(
                        maximumOrderAmount) > 0;

        pricing.setMinimumOrderAmountMet(
                minimumOrderAmountMet);

        pricing.setMaximumOrderAmountExceeded(
                maximumOrderAmountExceeded);

        if (!minimumOrderAmountMet) {

            validation.addError(
                    CheckoutValidationCode.MINIMUM_ORDER_AMOUNT_NOT_MET,
                    "totalAmount",
                    "Minimum order amount is "
                            + minimumOrderAmount.toPlainString()
                            + " "
                            + settings.getCurrency());
        }

        if (maximumOrderAmountExceeded) {

            validation.addError(
                    CheckoutValidationCode.MAXIMUM_ORDER_AMOUNT_EXCEEDED,
                    "totalAmount",
                    "Maximum order amount is "
                            + maximumOrderAmount.toPlainString()
                            + " "
                            + settings.getCurrency());
        }
    }


    // ==========================================
    // 16. VALIDATE PRICING CONSISTENCY
    // ==========================================

    private boolean hasConsistentPricing(
            CheckoutPricingResponse pricing) {

        BigDecimal originalSubtotal =
                pricing.getOriginalSubtotal();

        BigDecimal productDiscount =
                pricing.getProductDiscountAmount();

        BigDecimal subtotal =
                pricing.getSubtotal();

        BigDecimal couponDiscount =
                pricing.getCouponDiscountAmount();

        BigDecimal discountedSubtotal =
                pricing.getDiscountedSubtotal();

        BigDecimal shippingCharge =
                pricing.getShippingCharge();

        BigDecimal shippingSavings =
                pricing.getShippingSavings();

        BigDecimal taxAmount =
                pricing.getTaxAmount();

        BigDecimal totalAmount =
                pricing.getTotalAmount();

        BigDecimal totalDiscount =
                pricing.getTotalDiscountAmount();

        BigDecimal totalSavings =
                pricing.getTotalSavings();

        if (!isNonNegativeAmount(originalSubtotal)

                || !isNonNegativeAmount(productDiscount)

                || !isNonNegativeAmount(subtotal)

                || !isNonNegativeAmount(couponDiscount)

                || !isNonNegativeAmount(discountedSubtotal)

                || !isNonNegativeAmount(shippingCharge)

                || !isNonNegativeAmount(shippingSavings)

                || !isNonNegativeAmount(taxAmount)

                || !isNonNegativeAmount(totalAmount)

                || !isNonNegativeAmount(totalDiscount)

                || !isNonNegativeAmount(totalSavings)) {

            return false;
        }

        BigDecimal expectedSubtotal =
                originalSubtotal.subtract(productDiscount);

        BigDecimal expectedDiscountedSubtotal =
                subtotal.subtract(couponDiscount);

        BigDecimal expectedTotalAmount =
                discountedSubtotal

                        .add(shippingCharge)

                        .add(taxAmount);

        BigDecimal expectedTotalDiscount =
                productDiscount.add(couponDiscount);

        BigDecimal expectedTotalSavings =
                expectedTotalDiscount.add(shippingSavings);

        return amountEquals(
                        subtotal,
                        expectedSubtotal)

                && amountEquals(
                        discountedSubtotal,
                        expectedDiscountedSubtotal)

                && amountEquals(
                        totalAmount,
                        expectedTotalAmount)

                && amountEquals(
                        totalDiscount,
                        expectedTotalDiscount)

                && amountEquals(
                        totalSavings,
                        expectedTotalSavings);
    }


    // ==========================================
    // 17. ADD SHIPPING INFORMATION
    // ==========================================

    public void addShippingInformation(
            CheckoutPricingResponse pricing,
            CheckoutValidationResponse validation) {

        validateResponse(validation);

        if (pricing == null

                || !pricing.isPricingComplete()

                || !pricing.isShippingEnabled()

                || !pricing.isFreeShippingEnabled()) {

            return;
        }

        if (pricing.isFreeShippingEligible()) {

            validation.addInfo(
                    CheckoutValidationCode.FREE_SHIPPING_AVAILABLE,
                    "shipping",
                    "Your order qualifies for free shipping");

            return;
        }

        BigDecimal remainingAmount =
                pricing.getRemainingForFreeShipping();

        if (remainingAmount != null

                && remainingAmount.signum() > 0) {

            validation.addInfo(
                    CheckoutValidationCode.FREE_SHIPPING_THRESHOLD_NOT_MET,
                    "shipping",
                    "Add "
                            + remainingAmount.toPlainString()
                            + " "
                            + pricing.getCurrency()
                            + " in eligible merchandise for free shipping");
        }
    }


    // ==========================================
    // 18. VALIDATE COMPLETE CHECKOUT
    // ==========================================

    public CheckoutValidationResponse validateCheckout(
            Customer customer,
            List<CheckoutItemResponse> items,
            Long selectedAddressId,
            CheckoutAddressResponse shippingAddress,
            PaymentMethod selectedPaymentMethod,
            List<CheckoutPaymentMethodResponse> paymentMethods,
            String requestedCouponCode,
            CheckoutCouponResponse coupon,
            CheckoutPricingResponse pricing,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        CheckoutValidationResponse validation =
                new CheckoutValidationResponse();

        // 1. Customer validation.

        validateCustomer(
                customer,
                validation);

        // 2. Application configuration validation.

        validateApplicationConfiguration(
                settings,
                validation);

        // 3. Cart and product validation.

        validateCart(
                items,
                settings,
                validation);

        // 4. Shipping address validation.

        validateShippingAddress(
                selectedAddressId,
                shippingAddress,
                validation);

        // 5. Payment method validation.

        validatePaymentMethod(
                selectedPaymentMethod,
                paymentMethods,
                settings,
                validation);

        // 6. Coupon validation.

        validateCoupon(
                requestedCouponCode,
                coupon,
                settings,
                validation);

        // 7. Validate pricing for nonempty carts.

        if (items != null && !items.isEmpty()) {

            validatePricing(
                    pricing,
                    settings,
                    validation);

            // 8. Add shipping information.

            addShippingInformation(
                    pricing,
                    validation);
        }

        return validation;
    }


    // ==========================================
    // 19. CHECK MONETARY AMOUNT
    // ==========================================

    private boolean isNonNegativeAmount(
            BigDecimal amount) {

        return amount != null

                && amount.signum() >= 0

                && hasValidMonetaryPrecision(amount);
    }


    // ==========================================
    // 20. CHECK MONETARY PRECISION
    // ==========================================

    private boolean hasValidMonetaryPrecision(
            BigDecimal amount) {

        return amount != null

                && amount.stripTrailingZeros().scale() <= 2;
    }


    // ==========================================
    // 21. COMPARE MONETARY AMOUNTS
    // ==========================================

    private boolean amountEquals(
            BigDecimal first,
            BigDecimal second) {

        return first != null

                && second != null

                && first.compareTo(second) == 0;
    }


    // ==========================================
    // 22. GET PRODUCT DISPLAY NAME
    // ==========================================

    private String getProductName(
            CheckoutItemResponse item) {

        if (hasText(item.getProductName())) {

            return item.getProductName();
        }

        if (item.getProductId() != null) {

            return "Product " + item.getProductId();
        }

        return "Selected product";
    }


    // ==========================================
    // 23. CHECK STRING VALUE
    // ==========================================

    private boolean hasText(String value) {

        return value != null && !value.isBlank();
    }


    // ==========================================
    // 24. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private void validateSettings(
            ApplicationSettingSnapshot settings) {

        Objects.requireNonNull(
                settings,
                "Application configuration snapshot is required");
    }


    // ==========================================
    // 25. VALIDATE RESPONSE OBJECT
    // ==========================================

    private void validateResponse(
            CheckoutValidationResponse validation) {

        Objects.requireNonNull(
                validation,
                "Checkout validation response is required");
    }
}