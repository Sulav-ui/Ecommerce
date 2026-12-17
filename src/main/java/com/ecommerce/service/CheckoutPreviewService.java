package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.CartItemResponse;
import com.ecommerce.dto.CartResponse;
import com.ecommerce.dto.CheckoutAddressResponse;
import com.ecommerce.dto.CheckoutCouponResponse;
import com.ecommerce.dto.CheckoutItemResponse;
import com.ecommerce.dto.CheckoutPaymentMethodResponse;
import com.ecommerce.dto.CheckoutPreviewRequest;
import com.ecommerce.dto.CheckoutPreviewResponse;
import com.ecommerce.dto.CheckoutPricingResponse;
import com.ecommerce.dto.CheckoutValidationResponse;
import com.ecommerce.dto.CouponValidationResponse;

import com.ecommerce.entity.Address;
import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Product;

import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.Role;

import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.InventoryRepository;
import com.ecommerce.repository.ProductRepository;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutPreviewService {

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private final CustomerRepository customerRepository;

    private final AddressRepository addressRepository;

    private final ProductRepository productRepository;

    private final InventoryRepository inventoryRepository;

    private final CartService cartService;

    private final CouponService couponService;

    private final ApplicationSettingService
            applicationSettingService;

    private final PaymentConfigurationService
            paymentConfigurationService;

    private final CheckoutValidationService
            checkoutValidationService;

    private final CheckoutPricingService
            checkoutPricingService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CheckoutPreviewService(
            CustomerRepository customerRepository,
            AddressRepository addressRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            CartService cartService,
            CouponService couponService,
            ApplicationSettingService applicationSettingService,
            PaymentConfigurationService paymentConfigurationService,
            CheckoutValidationService checkoutValidationService,
            CheckoutPricingService checkoutPricingService) {

        this.customerRepository = customerRepository;

        this.addressRepository = addressRepository;

        this.productRepository = productRepository;

        this.inventoryRepository = inventoryRepository;

        this.cartService = cartService;

        this.couponService = couponService;

        this.applicationSettingService =
                applicationSettingService;

        this.paymentConfigurationService =
                paymentConfigurationService;

        this.checkoutValidationService =
                checkoutValidationService;

        this.checkoutPricingService =
                checkoutPricingService;
    }


    // ==========================================
    // 2. RETRIEVE AUTHENTICATED CUSTOMER
    // ==========================================

    private Customer getCustomer(String email) {

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Customer email is required");
        }

        Customer customer =
                customerRepository.findByEmail(
                        email.trim().toLowerCase(Locale.ROOT))

                        .orElseThrow(() ->
                                new org.springframework.security
                                        .access.AccessDeniedException(
                                                "Customer account is unavailable"));

        if (!customer.isActive()
                || customer.getRole() != Role.CUSTOMER) {

            throw new org.springframework.security
                    .access.AccessDeniedException(
                            "An active customer account is required");
        }

        return customer;
    }


    // ==========================================
    // 3. CREATE COMPLETE CHECKOUT PREVIEW
    // ==========================================

    public CheckoutPreviewResponse previewCheckout(
            String email,
            CheckoutPreviewRequest request) {

        Objects.requireNonNull(
                request,
                "Checkout preview request is required");

        // 1. Retrieve authenticated customer.

        Customer customer =
                getCustomer(email);

        // 2. Retrieve configuration snapshot.

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        // 3. Retrieve current shopping cart.

        CartResponse cart =
                cartService.getCart(
                        customer.getEmail(),
                        settings);

        // 4. Prepare checkout items.

        List<CheckoutItemResponse> items =
                prepareCheckoutItems(
                        cart,
                        settings);

        // 5. Retrieve customer-owned addresses.

        List<CheckoutAddressResponse> availableAddresses =
                prepareAvailableAddresses(
                        customer.getId(),
                        request.getAddressId());

        // 6. Resolve selected shipping address.

        CheckoutAddressResponse shippingAddress =
                resolveSelectedAddress(
                        request.getAddressId(),
                        availableAddresses);

        // 7. Retrieve payment methods.

        List<CheckoutPaymentMethodResponse> paymentMethods =
                preparePaymentMethods(
                        request.getPaymentMethod(),
                        settings);

        // 8. Prepare coupon information.

        CheckoutCouponResponse coupon =
                prepareCoupon(
                        customer.getEmail(),
                        request.getCouponCode(),
                        items,
                        settings);

        // 9. Calculate checkout pricing.

        CheckoutPricingResponse pricing =
                preparePricing(
                        items,
                        coupon,
                        settings);

        // 10. Validate complete checkout.

        CheckoutValidationResponse validation =
                checkoutValidationService.validateCheckout(
                        customer,
                        items,
                        request.getAddressId(),
                        shippingAddress,
                        request.getPaymentMethod(),
                        paymentMethods,
                        request.getCouponCode(),
                        coupon,
                        pricing,
                        settings);

        // 11. Generate complete response.

        CheckoutPreviewResponse response =
                new CheckoutPreviewResponse();

        response.setCustomerId(
                customer.getId());

        response.setCustomerFirstName(
                customer.getFirstName());

        response.setCustomerLastName(
                customer.getLastName());

        response.setCustomerEmail(
                customer.getEmail());

        response.setStoreName(
                settings.getStoreName());

        response.setCurrency(
                settings.getCurrency());

        response.setCartId(
                cart.getId());

        response.setTotalItems(
                items.size());

        response.setTotalQuantity(
                calculateTotalQuantity(items));

        response.setItems(items);

        response.setSelectedAddressId(
                request.getAddressId());

        response.setShippingAddress(
                shippingAddress);

        response.setAvailableAddresses(
                availableAddresses);

        response.setCoupon(coupon);

        response.setSelectedPaymentMethod(
                request.getPaymentMethod());

        response.setPaymentMethods(
                paymentMethods);

        response.setPricing(pricing);

        response.setValidation(validation);

        response.setMaintenanceMode(
                settings.isMaintenanceMode());

        response.setCheckoutEnabled(
                settings.isCheckoutEnabled());

        response.setPaymentGatewayAvailable(
                paymentConfigurationService
                        .isPaymentGatewayEnabled());

        response.setConfigurationCapturedAt(
                settings.getCapturedAt());

        response.setPreviewedAt(
                Instant.now());

        response.setMessage(
                resolvePreviewMessage(response));

        return response;
    }


    // ==========================================
    // 4. VALIDATE CHECKOUT WITHOUT CREATING ORDER
    // ==========================================

    public CheckoutValidationResponse validateCheckout(
            String email,
            CheckoutPreviewRequest request) {

        CheckoutPreviewResponse preview =
                previewCheckout(
                        email,
                        request);

        return preview.getValidation();
    }


    // ==========================================
    // 5. PREPARE CHECKOUT ITEMS
    // ==========================================

    private List<CheckoutItemResponse> prepareCheckoutItems(
            CartResponse cart,
            ApplicationSettingSnapshot settings) {

        List<CheckoutItemResponse> items =
                new ArrayList<>();

        if (cart == null
                || cart.getItems() == null
                || cart.getItems().isEmpty()) {

            return items;
        }

        for (CartItemResponse cartItem : cart.getItems()) {

            if (cartItem == null) {

                continue;
            }

            CheckoutItemResponse checkoutItem =
                    mapToCheckoutItem(
                            cartItem,
                            settings);

            items.add(checkoutItem);
        }

        return items;
    }


    // ==========================================
    // 6. MAP CART ITEM TO CHECKOUT ITEM
    // ==========================================

    private CheckoutItemResponse mapToCheckoutItem(
            CartItemResponse cartItem,
            ApplicationSettingSnapshot settings) {

        CheckoutItemResponse response =
                new CheckoutItemResponse();

        response.setCartItemId(
                cartItem.getId());

        response.setProductId(
                cartItem.getProductId());

        response.setProductName(
                cartItem.getProductName());

        response.setSku(
                cartItem.getSku());

        response.setImageUrl(
                cartItem.getImageUrl());

        response.setQuantity(
                cartItem.getQuantity());

        response.setMaximumAllowedQuantity(
                settings.getMaxQuantityPerItem());

        response.setOriginalUnitPrice(
                cartItem.getOriginalUnitPrice());

        response.setUnitPrice(
                cartItem.getUnitPrice());

        response.setDiscountPercentage(
                cartItem.getDiscountPercentage());

        response.setDiscountAmount(
                cartItem.getDiscountAmount());

        response.setOriginalSubtotal(
                cartItem.getOriginalSubtotal());

        response.setSubtotal(
                cartItem.getSubtotal());

        response.setTotalSavings(
                cartItem.getTotalSavings());

        response.setProductDiscountApplied(

                cartItem.getDiscountAmount() != null

                && cartItem.getDiscountAmount().signum() > 0);

        response.setProductAvailable(false);

        response.setAvailableQuantity(-1);

        response.setSufficientStock(false);

        response.setLowStock(false);

        response.setQuantityValid(

                cartItem.getQuantity() > 0

                && cartItem.getQuantity()
                        <= settings.getMaxQuantityPerItem());

        response.setPriceValid(false);

        response.setCheckoutEligible(false);

        if (cartItem.getProductId() == null) {

            response.setAvailabilityMessage(
                    "Product information is unavailable");

            return response;
        }

        // Retrieve current product information.

        Product product =
                productRepository.findById(
                        cartItem.getProductId())

                        .orElse(null);

        if (product == null) {

            response.setAvailabilityMessage(
                    "Product no longer exists");

            return response;
        }

        populateProductInformation(
                response,
                product);

        populateInventoryInformation(
                response,
                product.getId());

        // Use both cart and current catalog availability.

        response.setProductAvailable(

                response.isProductAvailable()

                && cartItem.isProductAvailable());

        // Validate monetary information.

        try {

            checkoutPricingService
                    .validateItemPricing(response);

            response.setPriceValid(true);

        } catch (IllegalArgumentException ex) {

            response.setPriceValid(false);
        }

        response.setCheckoutEligible(

                response.isProductAvailable()

                && response.isQuantityValid()

                && response.isPriceValid()

                && response.isSufficientStock());

        return response;
    }


    // ==========================================
    // 7. POPULATE PRODUCT INFORMATION
    // ==========================================

    private void populateProductInformation(
            CheckoutItemResponse response,
            Product product) {

        response.setProductName(
                product.getName());

        response.setSku(
                product.getSku());

        response.setImageUrl(
                product.getImageUrl());

        if (product.getCategory() != null) {

            response.setCategoryId(
                    product.getCategory().getId());

            response.setCategoryName(
                    product.getCategory().getName());
        }

        boolean productAvailable =

                product.isActive()

                && !product.isDeleted()

                && product.getCategory() != null

                && product.getCategory().isActive()

                && !product.getCategory().isDeleted();

        response.setProductAvailable(
                productAvailable);
    }


    // ==========================================
    // 8. POPULATE INVENTORY INFORMATION
    // ==========================================

    private void populateInventoryInformation(
            CheckoutItemResponse response,
            Long productId) {

        Inventory inventory =
                inventoryRepository.findByProductId(productId)
                        .orElse(null);

        if (inventory == null) {

            response.setAvailableQuantity(-1);

            response.setSufficientStock(false);

            response.setLowStock(false);

            return;
        }

        int totalQuantity =
                inventory.getTotalQuantity();

        int reservedQuantity =
                inventory.getReservedQuantity();

        if (totalQuantity < 0

                || reservedQuantity < 0

                || reservedQuantity > totalQuantity) {

            response.setAvailableQuantity(-1);

            response.setSufficientStock(false);

            response.setLowStock(false);

            return;
        }

        int availableQuantity =
                totalQuantity - reservedQuantity;

        response.setAvailableQuantity(
                availableQuantity);

        response.setSufficientStock(

                response.getQuantity() > 0

                && availableQuantity >= response.getQuantity());

        response.setLowStock(

                availableQuantity > 0

                && availableQuantity
                        <= inventory.getLowStockThreshold());
    }


    // ==========================================
    // 9. CALCULATE TOTAL CART QUANTITY
    // ==========================================

    private long calculateTotalQuantity(
            List<CheckoutItemResponse> items) {

        if (items == null || items.isEmpty()) {

            return 0L;
        }

        return items.stream()

                .filter(Objects::nonNull)

                .mapToLong(item ->
                        Math.max(0, item.getQuantity()))

                .sum();
    }


    // ==========================================
    // 10. GET AVAILABLE SHIPPING ADDRESSES
    // ==========================================

    public List<CheckoutAddressResponse> getAvailableAddresses(
            String email) {

        Customer customer =
                getCustomer(email);

        return prepareAvailableAddresses(
                customer.getId(),
                null);
    }


    // ==========================================
    // 11. PREPARE CUSTOMER-OWNED ADDRESSES
    // ==========================================

    private List<CheckoutAddressResponse> prepareAvailableAddresses(
            Long customerId,
            Long selectedAddressId) {

        List<Address> addresses =
                addressRepository.findByCustomerId(customerId);

        List<CheckoutAddressResponse> responses =
                new ArrayList<>();

        for (Address address : addresses) {

            responses.add(
                    mapToCheckoutAddress(
                            address,
                            selectedAddressId));
        }

        // Default address appears first.

        responses.sort((first, second) -> {

            int defaultComparison =
                    Boolean.compare(
                            second.isDefaultAddress(),
                            first.isDefaultAddress());

            if (defaultComparison != 0) {

                return defaultComparison;
            }

            return first.getAddressId()
                    .compareTo(second.getAddressId());
        });

        return responses;
    }


    // ==========================================
    // 12. MAP ADDRESS TO CHECKOUT RESPONSE
    // ==========================================

    private CheckoutAddressResponse mapToCheckoutAddress(
            Address address,
            Long selectedAddressId) {

        CheckoutAddressResponse response =
                new CheckoutAddressResponse();

        response.setAddressId(
                address.getId());

        response.setAddressType(
                address.getAddressType());

        response.setFullName(
                address.getFullName());

        response.setPhone(
                address.getPhone());

        response.setAddressLine1(
                address.getAddressLine1());

        response.setAddressLine2(
                address.getAddressLine2());

        response.setCity(
                address.getCity());

        response.setState(
                address.getState());

        response.setPostalCode(
                address.getPostalCode());

        response.setCountry(
                address.getCountry());

        response.setDefaultAddress(
                address.isDefaultAddress());

        response.setSelected(

                selectedAddressId != null

                && selectedAddressId.equals(address.getId()));

        boolean valid =
                checkoutValidationService
                        .hasRequiredAddressFields(response);

        response.setValid(valid);

        response.setValidationMessage(

                valid

                        ? "Shipping address is valid"

                        : "Shipping address information is incomplete");

        return response;
    }


    // ==========================================
    // 13. RESOLVE SELECTED SHIPPING ADDRESS
    // ==========================================

    private CheckoutAddressResponse resolveSelectedAddress(
            Long selectedAddressId,
            List<CheckoutAddressResponse> availableAddresses) {

        if (selectedAddressId == null

                || availableAddresses == null

                || availableAddresses.isEmpty()) {

            return null;
        }

        return availableAddresses.stream()

                .filter(address ->
                        selectedAddressId.equals(
                                address.getAddressId()))

                .findFirst()

                .orElse(null);
    }


    // ==========================================
    // 14. GET AVAILABLE PAYMENT METHODS
    // ==========================================

    public List<CheckoutPaymentMethodResponse> getPaymentMethods(
            String email) {

        getCustomer(email);

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return preparePaymentMethods(
                null,
                settings);
    }


    // ==========================================
    // 15. PREPARE PAYMENT METHODS
    // ==========================================

    private List<CheckoutPaymentMethodResponse> preparePaymentMethods(
            PaymentMethod selectedPaymentMethod,
            ApplicationSettingSnapshot settings) {

        List<CheckoutPaymentMethodResponse> responses =
                new ArrayList<>();

        for (PaymentMethod paymentMethod :
                PaymentMethod.values()) {

            responses.add(
                    mapToPaymentMethodResponse(
                            paymentMethod,
                            selectedPaymentMethod,
                            settings));
        }

        return responses;
    }


    // ==========================================
    // 16. MAP PAYMENT METHOD RESPONSE
    // ==========================================

    private CheckoutPaymentMethodResponse mapToPaymentMethodResponse(
            PaymentMethod paymentMethod,
            PaymentMethod selectedPaymentMethod,
            ApplicationSettingSnapshot settings) {

        CheckoutPaymentMethodResponse response =
                new CheckoutPaymentMethodResponse();

        boolean supportedByStripe =

                paymentMethod == PaymentMethod.CREDIT_CARD

                || paymentMethod == PaymentMethod.DEBIT_CARD;

        boolean configured =
                settings.isPaymentMethodConfigured(
                        paymentMethod);

        boolean gatewayAvailable =

                supportedByStripe

                && paymentConfigurationService
                        .isPaymentGatewayEnabled();

        boolean available =

                configured

                && gatewayAvailable

                && paymentConfigurationService
                        .isPaymentMethodAvailable(
                                paymentMethod,
                                settings);

        response.setPaymentMethod(paymentMethod);

        response.setPaymentGateway(

                supportedByStripe

                        ? PaymentGateway.STRIPE

                        : null);

        response.setDisplayName(
                resolvePaymentMethodDisplayName(
                        paymentMethod));

        response.setDescription(
                resolvePaymentMethodDescription(
                        paymentMethod));

        response.setConfigured(configured);

        response.setGatewayAvailable(
                gatewayAvailable);

        response.setAvailable(available);

        response.setSelected(
                paymentMethod == selectedPaymentMethod);

        response.setRequiresOnlinePayment(
                paymentMethod != PaymentMethod.CASH_ON_DELIVERY);

        if (!supportedByStripe) {

            response.setUnavailableReason(
                    "Payment method is not currently supported");

        } else if (!configured) {

            response.setUnavailableReason(
                    "Payment method is disabled");

        } else if (!gatewayAvailable) {

            response.setUnavailableReason(
                    "Payment gateway is unavailable");

        } else if (!available) {

            response.setUnavailableReason(
                    "Payment method is currently unavailable");

        } else {

            response.setUnavailableReason(null);
        }

        return response;
    }


    // ==========================================
    // 17. RESOLVE PAYMENT METHOD DISPLAY NAME
    // ==========================================

    private String resolvePaymentMethodDisplayName(
            PaymentMethod paymentMethod) {

        return switch (paymentMethod) {

            case CREDIT_CARD -> "Credit Card";

            case DEBIT_CARD -> "Debit Card";

            case UPI -> "UPI";

            case NET_BANKING -> "Net Banking";

            case WALLET -> "Digital Wallet";

            case CASH_ON_DELIVERY -> "Cash on Delivery";
        };
    }


    // ==========================================
    // 18. RESOLVE PAYMENT METHOD DESCRIPTION
    // ==========================================

    private String resolvePaymentMethodDescription(
            PaymentMethod paymentMethod) {

        return switch (paymentMethod) {

            case CREDIT_CARD ->
                    "Pay securely using a credit card";

            case DEBIT_CARD ->
                    "Pay securely using a debit card";

            case UPI ->
                    "Pay using Unified Payments Interface";

            case NET_BANKING ->
                    "Pay using online banking";

            case WALLET ->
                    "Pay using a supported digital wallet";

            case CASH_ON_DELIVERY ->
                    "Pay when your order is delivered";
        };
    }


    // ==========================================
    // 19. PREPARE COUPON INFORMATION
    // ==========================================

    private CheckoutCouponResponse prepareCoupon(
            String email,
            String requestedCouponCode,
            List<CheckoutItemResponse> items,
            ApplicationSettingSnapshot settings) {

        CheckoutCouponResponse response =
                new CheckoutCouponResponse();

        response.setCouponEnabled(settings.isCouponEnabled());
        response.setCouponRequested(false);
        response.setValid(false);
        response.setApplied(false);
        response.setDiscountAmount(ZERO);
        response.setEligibleSubtotal(ZERO);
        response.setRemainingForMinimumOrder(ZERO);

        // 1. Check whether a coupon was requested.

        if (requestedCouponCode == null
                || requestedCouponCode.isBlank()) {

            response.setMessage("No coupon applied");

            return response;
        }

        String couponCode = requestedCouponCode.trim()
                .toUpperCase(Locale.ROOT);

        response.setCouponRequested(true);
        response.setCouponCode(couponCode);

        // 2. Validate global coupon configuration.

        if (!settings.isCouponEnabled()) {

            response.setMessage(
                    "Coupons are currently disabled");

            return response;
        }

        // 3. Validate coupon format.

        if (!couponCode.matches("^[A-Z0-9_-]{3,50}$")) {

            response.setMessage(
                    "Coupon code format is invalid");

            return response;
        }

        // 4. Validate shopping cart.

        if (items == null || items.isEmpty()) {

            response.setMessage(
                    "Add products to your cart before applying a coupon");

            return response;
        }

        if (items.stream().anyMatch(item ->
                item == null || !item.isCheckoutEligible())) {

            response.setMessage(
                    "Resolve cart availability issues before applying a coupon");

            return response;
        }

        // 5. Calculate merchandise subtotal.

        BigDecimal subtotal;

        try {

            subtotal =
                    checkoutPricingService.calculateSubtotal(items);

        } catch (IllegalArgumentException ex) {

            response.setMessage(
                    "Coupon cannot be applied to invalid cart pricing");

            return response;
        }

        response.setEligibleSubtotal(subtotal);

        // 6. Validate coupon using the shared subtotal
        // and application configuration snapshot.

        CouponValidationResponse validation =
                couponService.validateCoupon(
                        email,
                        couponCode,
                        subtotal,
                        settings);

        if (validation == null) {

            response.setMessage(
                    "Coupon validation is unavailable");

            return response;
        }

        // 7. Populate coupon metadata.

        response.setDescription(
                validation.getDescription());

        response.setDiscountType(
                validation.getDiscountType());

        response.setDiscountValue(
                validation.getDiscountValue());

        response.setMinimumOrderAmount(
                validation.getMinimumOrderAmount());

        response.setMaximumDiscountAmount(
                validation.getMaximumDiscountAmount());

        response.setExpiresAt(
                validation.getEndDate());

        response.setRemainingForMinimumOrder(
                validation.getAdditionalAmountRequired() == null
                        ? ZERO
                        : validation.getAdditionalAmountRequired());

        response.setMessage(
                validation.getMessage());

        // 8. Check coupon eligibility.

        if (!validation.isValid()) {

            return response;
        }

        // 9. Validate returned subtotal.

        if (validation.getSubtotal() == null
                || validation.getSubtotal()
                        .compareTo(subtotal) != 0) {

            response.setMessage(
                    "Cart pricing changed. Refresh your checkout preview");

            return response;
        }

        // 10. Validate returned currency.

        if (!Objects.equals(
                settings.getCurrency(),
                validation.getCurrency())) {

            response.setMessage(
                    "Coupon currency does not match checkout currency");

            return response;
        }

        // 11. Validate returned discount.

        BigDecimal discountAmount =
                validation.getDiscountAmount();

        if (discountAmount == null
                || discountAmount.signum() <= 0
                || discountAmount.compareTo(subtotal) > 0
                || discountAmount.stripTrailingZeros().scale() > 2) {

            response.setMessage(
                    "Coupon discount amount is invalid");

            return response;
        }

        // 12. Apply coupon to preview only.

        response.setValid(true);
        response.setApplied(true);
        response.setDiscountAmount(discountAmount);
        response.setRemainingForMinimumOrder(ZERO);

        response.setMessage(
                "Coupon applied successfully");

        return response;
    }

    // ==========================================
    // 20. PREPARE CHECKOUT PRICING
    // ==========================================

    private CheckoutPricingResponse preparePricing(
            List<CheckoutItemResponse> items,
            CheckoutCouponResponse coupon,
            ApplicationSettingSnapshot settings) {

        if (items == null || items.isEmpty()) {

            return checkoutPricingService
                    .createEmptyPricing(settings);
        }

        boolean validItemPricing =
                items.stream().allMatch(item ->

                        item != null

                        && item.isPriceValid()

                        && item.getQuantity() > 0);

        if (!validItemPricing) {

            return checkoutPricingService
                    .createEmptyPricing(settings);
        }

        try {

            return checkoutPricingService.calculatePricing(
                    items,
                    coupon,
                    settings);

        } catch (IllegalArgumentException ex) {

            // Return incomplete pricing.
            // CheckoutValidationService will report
            // INVALID_ORDER_AMOUNT.

            return checkoutPricingService
                    .createEmptyPricing(settings);
        }
    }


    // ==========================================
    // 21. RESOLVE PREVIEW MESSAGE
    // ==========================================

    private String resolvePreviewMessage(
            CheckoutPreviewResponse response) {

        if (response.isCartEmpty()) {

            return "Your shopping cart is empty";
        }

        if (response.isMaintenanceMode()) {

            return "Checkout is temporarily unavailable due to maintenance";
        }

        if (!response.isCheckoutEnabled()) {

            return "Checkout is currently disabled";
        }

        if (response.isCheckoutEligible()) {

            return "Checkout preview is ready. "
                    + "Prices and availability will be revalidated "
                    + "when you place your order";
        }

        if (!response.isPaymentGatewayAvailable()) {

            return "Checkout preview generated, but the "
                    + "payment gateway is currently unavailable";
        }

        if (response.getValidation() != null

                && response.getValidation().hasErrors()) {

            return "Please resolve the checkout validation "
                    + "errors before placing your order";
        }

        return "Checkout preview is not ready. "
                + "Please review your checkout details";
    }
}