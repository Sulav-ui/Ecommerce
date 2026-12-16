package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.*;
import com.ecommerce.entity.*;
import com.ecommerce.enums.*;
import com.ecommerce.exception.*;
import com.ecommerce.repository.*;
import com.ecommerce.util.OrderPagination;

import com.ecommerce.service.CouponUsageService.CouponPreparation;
import org.springframework.context.ApplicationEventPublisher;

import com.ecommerce.event.OrderNotificationEvent;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderAddressRepository orderAddressRepository;
    private final StockReservationRepository stockReservationRepository;
    private final CustomerRepository customerRepository;
    private final AddressRepository addressRepository;
    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final CategoryRepository categoryRepository;
    private final PaymentRepository paymentRepository;
    private final CouponUsageService couponUsageService;

    private static final String DEFAULT_CURRENCY = "USD";

    private static final int MONEY_SCALE = 2;

    private static final RoundingMode MONEY_ROUNDING =
            RoundingMode.HALF_UP;

    private static final BigDecimal MAX_ORDER_AMOUNT =
            new BigDecimal("99999999999999999.99");

    private static final BigDecimal MINIMUM_PAYMENT_AMOUNT =
            new BigDecimal("0.50");

    private static final long RESERVATION_EXPIRATION_MINUTES = 15;

    private static final int EXPIRATION_BATCH_SIZE = 100;

    private static final String EXPIRATION_REASON =
            "Order automatically cancelled due to payment timeout";


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================
    
    private final ApplicationEventPublisher eventPublisher;
    
    private final ProductPricingService productPricingService;

    public OrderService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderAddressRepository orderAddressRepository,
            StockReservationRepository stockReservationRepository,
            CustomerRepository customerRepository,
            AddressRepository addressRepository,
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            InventoryService inventoryService,
            CategoryRepository categoryRepository,
            PaymentRepository paymentRepository,
            CouponUsageService couponUsageService, ApplicationEventPublisher eventPublisher, ProductPricingService productPricingService) {

        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.orderAddressRepository = orderAddressRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
        this.categoryRepository = categoryRepository;
        this.paymentRepository = paymentRepository;
        this.couponUsageService = couponUsageService;
        this.eventPublisher = eventPublisher;
        this.productPricingService = productPricingService;
        
    }


    // ==========================================
    // 2. NORMALIZE MONEY
    // ==========================================

    private BigDecimal normalizeMoney(BigDecimal amount) {

        if (amount == null) {

            throw new IllegalArgumentException(
                    "Monetary amount is required");
        }

        if (amount.signum() < 0) {

            throw new IllegalArgumentException(
                    "Monetary amount cannot be negative");
        }

        BigDecimal normalizedAmount = amount.setScale(
                MONEY_SCALE,
                MONEY_ROUNDING);

        if (normalizedAmount.compareTo(MAX_ORDER_AMOUNT) > 0) {

            throw new IllegalArgumentException(
                    "Order amount exceeds supported limit");
        }

        return normalizedAmount;
    }


    // ==========================================
    // 3. NORMALIZE COUPON CODE
    // ==========================================

    private String normalizeCouponCode(String couponCode) {

        if (couponCode == null) {

            return null;
        }

        String normalizedCode = couponCode.trim()
                .toUpperCase(Locale.ROOT);

        if (!normalizedCode.matches("^[A-Z0-9_-]{3,50}$")) {

            throw new InvalidCouponException(
                    "Invalid coupon code format");
        }

        return normalizedCode;
    }


    // ==========================================
    // 4. CALCULATE ITEM SUBTOTAL
    // ==========================================

    private BigDecimal calculateItemSubtotal(
            BigDecimal unitPrice,
            int quantity) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Product quantity must be positive");
        }

        BigDecimal normalizedPrice =
                normalizeMoney(unitPrice);

        BigDecimal subtotal = normalizedPrice.multiply(
                BigDecimal.valueOf(quantity));

        return normalizeMoney(subtotal);
    }


    // ==========================================
    // 5. CALCULATE ORDER SUBTOTAL
    // ==========================================

    private BigDecimal calculateSubtotal(
            List<OrderItem> orderItems) {

        if (orderItems == null || orderItems.isEmpty()) {

            throw new EmptyCartException(
                    "Order must contain at least one product");
        }

        BigDecimal subtotal = orderItems.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return normalizeMoney(subtotal);
    }


    // ==========================================
    // 6. CALCULATE COUPON DISCOUNT
    // ==========================================

    private BigDecimal calculateDiscount(
            CouponPreparation preparation) {

        if (preparation == null) {

            return normalizeMoney(BigDecimal.ZERO);
        }

        return normalizeMoney(
                preparation.discountAmount());
    }


    // ==========================================
    // 7. CALCULATE SHIPPING CHARGE
    // ==========================================

    private BigDecimal calculateShippingCharge(
            BigDecimal subtotal,
            Address shippingAddress) {

        // Shipping charge policies will be implemented later.

        return normalizeMoney(BigDecimal.ZERO);
    }


    // ==========================================
    // 8. CALCULATE TAX
    // ==========================================

    private BigDecimal calculateTax(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            Address shippingAddress) {

        // Location-based tax calculation will be implemented later.

        return normalizeMoney(BigDecimal.ZERO);
    }


    // ==========================================
    // 9. CALCULATE TOTAL AMOUNT
    // ==========================================

    private BigDecimal calculateTotalAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            BigDecimal taxAmount) {

        subtotal = normalizeMoney(subtotal);

        discountAmount = normalizeMoney(discountAmount);

        shippingCharge = normalizeMoney(shippingCharge);

        taxAmount = normalizeMoney(taxAmount);

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Discount cannot exceed order subtotal");
        }

        BigDecimal totalAmount = subtotal
                .subtract(discountAmount)
                .add(shippingCharge)
                .add(taxAmount);

        return normalizeMoney(totalAmount);
    }


    // ==========================================
    // 10. APPLY ORDER PRICING
    // ==========================================

    
    private void applyOrderPricing(
            Order order,
            List<OrderItem> orderItems,
            Address shippingAddress,
            CouponPreparation couponPreparation) {

        // Merchandise total before product discounts

        BigDecimal originalSubtotal =
                calculateOriginalSubtotal(orderItems);

        // Merchandise total after product discounts

        BigDecimal subtotal =
                calculateSubtotal(orderItems);

        // Total product discount savings

        BigDecimal productDiscountAmount =
                calculateProductDiscountAmount(orderItems);

        // Additional coupon discount

        BigDecimal discountAmount =
                calculateDiscount(couponPreparation);

        // Shipping charge

        BigDecimal shippingCharge =
                calculateShippingCharge(
                        subtotal,
                        shippingAddress);

        // Tax amount

        BigDecimal taxAmount =
                calculateTax(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        shippingAddress);

        // Combined product and coupon savings

        BigDecimal totalSavings =
                normalizeMoney(
                        productDiscountAmount.add(discountAmount));

        // Final payable amount

        BigDecimal totalAmount =
                calculateTotalAmount(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        taxAmount);

        if (totalAmount.compareTo(MINIMUM_PAYMENT_AMOUNT) < 0) {

            throw new IllegalArgumentException(
                    "Order total must be at least $0.50");
        }

        order.setOriginalSubtotal(originalSubtotal);

        order.setProductDiscountAmount(productDiscountAmount);

        order.setSubtotal(subtotal);

        order.setCouponCode(
                couponPreparation == null
                        ? null
                        : couponPreparation.couponCode());

        order.setDiscountAmount(discountAmount);

        order.setShippingCharge(shippingCharge);

        order.setTaxAmount(taxAmount);

        order.setTotalSavings(totalSavings);

        order.setTotalAmount(totalAmount);

        order.setCurrency(DEFAULT_CURRENCY);
    }


    // ==========================================
    // 11. GET CUSTOMER BY EMAIL
    // ==========================================

    private Customer getCustomerByEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Authentication required");
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"));

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive");
        }

        return customer;
    }


    // ==========================================
    // 12. GET CUSTOMER WITH DATABASE LOCK
    // ==========================================

    private Customer getCustomerForUpdate(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Authentication required");
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmailForUpdate(normalizedEmail)
                .orElseThrow(() ->
                        new InvalidCredentialsException(
                                "Authentication required"));

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive");
        }

        return customer;
    }


    // ==========================================
    // 13. FIND ORDER
    // ==========================================

    private Order findOrderOrThrow(Long orderId) {

        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }


    // ==========================================
    // 14. FIND CUSTOMER-OWNED ORDER
    // ==========================================

    private Order findOwnedOrder(
            Long orderId,
            Long customerId) {

        return orderRepository
                .findByIdAndCustomerId(
                        orderId,
                        customerId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }


    // ==========================================
    // 15. FIND ORDER WITH DATABASE LOCK
    // ==========================================

    private Order findOrderForUpdate(Long orderId) {

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }


    // ==========================================
    // 16. FIND CUSTOMER ORDER WITH LOCK
    // ==========================================

    private Order findOwnedOrderForUpdate(
            Long orderId,
            Long customerId) {

        return orderRepository
                .findByIdAndCustomerIdForUpdate(
                        orderId,
                        customerId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }


    // ==========================================
    // 17. GENERATE ORDER NUMBER
    // ==========================================

    private String generateOrderNumber() {

        String date = LocalDate.now()
                .format(DateTimeFormatter.BASIC_ISO_DATE);

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);

        return "ORD-" + date + "-" + uniqueId;
    }


    // ==========================================
    // 18. VALIDATE CHECKOUT REQUEST
    // ==========================================

    private void validateCheckoutRequest(
            CheckoutRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Checkout request is required");
        }

        if (request.getAddressId() == null
                || request.getAddressId() <= 0) {

            throw new IllegalArgumentException(
                    "Valid shipping address ID is required");
        }

        if (request.getPaymentMethod() == null) {

            throw new InvalidPaymentMethodException(
                    "Payment method is required");
        }

        String idempotencyKey =
                request.getIdempotencyKey();

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() < 16
                || idempotencyKey.length() > 100
                || !idempotencyKey.equals(
                        idempotencyKey.trim())) {

            throw new IllegalArgumentException(
                    "Invalid idempotency key");
        }

        normalizeCouponCode(request.getCouponCode());
    }


    // ==========================================
    // 19. VALIDATE IDEMPOTENCY REQUEST
    // ==========================================

    private void validateIdempotencyRequest(
            Order existingOrder,
            CheckoutRequest request) {

        boolean sameAddress = Objects.equals(
                existingOrder.getCheckoutAddressId(),
                request.getAddressId());

        boolean samePaymentMethod =
                existingOrder.getPaymentMethod()
                        == request.getPaymentMethod();

        boolean sameCoupon = Objects.equals(
                existingOrder.getCouponCode(),
                normalizeCouponCode(
                        request.getCouponCode()));

        if (!sameAddress
                || !samePaymentMethod
                || !sameCoupon) {

            throw new IdempotencyConflictException(
                    "Idempotency key already used with "
                            + "different checkout parameters");
        }
    }


    // ==========================================
    // 20. FIND CART FOR CHECKOUT
    // ==========================================

    private Cart findCartForCheckout(Long customerId) {

        return cartRepository
                .findByCustomerId(customerId)
                .orElseThrow(() ->
                        new EmptyCartException(
                                "Shopping cart is empty"));
    }


    // ==========================================
    // 21. GET CART ITEMS
    // ==========================================

    private List<CartItem> getCartItemsForCheckout(
            Long cartId) {

        List<CartItem> cartItems = cartItemRepository
                .findByCartIdOrderByIdAsc(cartId);

        if (cartItems.isEmpty()) {

            throw new EmptyCartException(
                    "Shopping cart is empty");
        }

        for (CartItem cartItem : cartItems) {

            if (cartItem.getQuantity() <= 0) {

                throw new IllegalArgumentException(
                        "Cart contains an invalid product quantity");
            }
        }

        return cartItems;
    }


    // ==========================================
    // 22. FIND SHIPPING ADDRESS
    // ==========================================

    private Address findShippingAddress(
            Long addressId,
            Long customerId) {

        return addressRepository
                .findByIdAndCustomerId(
                        addressId,
                        customerId)
                .orElseThrow(() ->
                        new AddressNotFoundException(
                                "Shipping address not found"));
    }


    // ==========================================
    // 23. VALIDATE PAYMENT METHOD
    // ==========================================

    private void validatePaymentMethod(
            PaymentMethod paymentMethod) {

        if (paymentMethod == null) {

            throw new InvalidPaymentMethodException(
                    "Payment method is required");
        }

        switch (paymentMethod) {

            case CREDIT_CARD, DEBIT_CARD -> {

                // Supported payment methods.
            }

            default -> throw new InvalidPaymentMethodException(
                    "Selected payment method is not supported");
        }
    }


    // ==========================================
    // 24. FIND PRODUCT FOR CHECKOUT
    // ==========================================

    private Product findProductForCheckout(
            Long productId) {

        Product product = productRepository
                .findByIdAndDeletedFalseForUpdate(productId)
                .orElseThrow(() ->
                        new ProductNotFoundException(
                                "Product not found: " + productId));

        if (!product.isActive() || product.isDeleted()) {

            throw new ProductUnavailableException(
                    "Product is unavailable: "
                            + product.getName());
        }

        Category category = categoryRepository
                .findByIdAndDeletedFalseForUpdate(
                        product.getCategory().getId())
                .orElseThrow(() ->
                        new ProductUnavailableException(
                                "Product category is unavailable"));

        if (!category.isActive() || category.isDeleted()) {

            throw new ProductUnavailableException(
                    "Product category is unavailable");
        }

        return product;
    }


    // ==========================================
    // 25. CREATE INITIAL ORDER
    // ==========================================

    private Order createInitialOrder(
            Customer customer,
            CheckoutRequest request) {

        Order order = new Order();

        order.setOrderNumber(generateOrderNumber());

        order.setCustomer(customer);

        order.setCustomerFirstName(
                customer.getFirstName());

        order.setCustomerLastName(
                customer.getLastName());

        order.setCustomerEmail(
                customer.getEmail());

        order.setIdempotencyKey(
                request.getIdempotencyKey());

        order.setCheckoutAddressId(
                request.getAddressId());

        order.setOrderStatus(
                OrderStatus.PENDING_PAYMENT);

        order.setPaymentStatus(
                PaymentStatus.INITIATED);

        order.setPaymentMethod(
                request.getPaymentMethod());

        order.setCurrency(DEFAULT_CURRENCY);

        return order;
    }


    // ==========================================
    // 26. CREATE ORDER ITEM SNAPSHOT
    // ==========================================
    private OrderItem createOrderItemSnapshot(
            Order order,
            Product product,
            int quantity,
            LocalDateTime pricingTime) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Product quantity must be positive");
        }

        BigDecimal originalUnitPrice =
                productPricingService.getOriginalPrice(product);

        BigDecimal unitPrice =
                productPricingService.getEffectivePrice(
                        product,
                        pricingTime);

        BigDecimal discountPercentage =
                productPricingService.getEffectiveDiscountPercentage(
                        product,
                        pricingTime);

        BigDecimal discountAmount =
                normalizeMoney(
                        originalUnitPrice.subtract(unitPrice));

        BigDecimal originalSubtotal =
                calculateItemSubtotal(
                        originalUnitPrice,
                        quantity);

        BigDecimal subtotal =
                calculateItemSubtotal(
                        unitPrice,
                        quantity);

        BigDecimal totalSavings =
                normalizeMoney(
                        originalSubtotal.subtract(subtotal));

        OrderItem orderItem = new OrderItem();

        orderItem.setOrder(order);

        orderItem.setProduct(product);

        orderItem.setProductName(product.getName());

        orderItem.setSku(product.getSku());

        orderItem.setImageUrl(product.getImageUrl());

        // Historical product pricing

        orderItem.setOriginalUnitPrice(originalUnitPrice);

        orderItem.setUnitPrice(unitPrice);

        orderItem.setDiscountPercentage(discountPercentage);

        orderItem.setDiscountAmount(discountAmount);

        orderItem.setQuantity(quantity);

        orderItem.setOriginalSubtotal(originalSubtotal);

        orderItem.setSubtotal(subtotal);

        orderItem.setTotalSavings(totalSavings);

        return orderItem;
    }


    // ==========================================
    // 27. PREPARE ORDER ITEMS
    // ==========================================

    private List<OrderItem> prepareOrderItems(
            Order order,
            List<CartItem> cartItems) {

        if (cartItems == null || cartItems.isEmpty()) {

            throw new EmptyCartException(
                    "Shopping cart is empty");
        }

        LocalDateTime pricingTime =
                LocalDateTime.now();

        List<CartItem> sortedCartItems =
                new ArrayList<>(cartItems);

        sortedCartItems.sort(
                Comparator.comparing(
                        item -> item.getProduct().getId()));

        List<OrderItem> orderItems =
                new ArrayList<>();

        for (CartItem cartItem : sortedCartItems) {

            Long productId =
                    cartItem.getProduct().getId();

            Product product =
                    findProductForCheckout(productId);

            OrderItem orderItem =
                    createOrderItemSnapshot(
                            order,
                            product,
                            cartItem.getQuantity(),
                            pricingTime);

            orderItems.add(orderItem);
        }

        return orderItems;
    }

    // ==========================================
    // 28. SAVE ORDER ITEMS
    // ==========================================

    private List<OrderItem> saveOrderItems(
            List<OrderItem> orderItems) {

        return orderItemRepository
                .saveAllAndFlush(orderItems);
    }


    // ==========================================
    // 29. CREATE SHIPPING ADDRESS SNAPSHOT
    // ==========================================

    private OrderAddress createShippingAddressSnapshot(
            Order order,
            Address address) {

        OrderAddress orderAddress =
                new OrderAddress();

        orderAddress.setOrder(order);

        orderAddress.setFullName(
                address.getFullName());

        orderAddress.setPhone(
                address.getPhone());

        orderAddress.setAddressLine1(
                address.getAddressLine1());

        orderAddress.setAddressLine2(
                address.getAddressLine2());

        orderAddress.setCity(
                address.getCity());

        orderAddress.setState(
                address.getState());

        orderAddress.setPostalCode(
                address.getPostalCode());

        orderAddress.setCountry(
                address.getCountry());

        return orderAddress;
    }


    // ==========================================
    // 30. SAVE SHIPPING ADDRESS
    // ==========================================

    private OrderAddress saveShippingAddress(
            OrderAddress orderAddress) {

        return orderAddressRepository
                .saveAndFlush(orderAddress);
    }


    // ==========================================
    // 31. RESERVE INVENTORY
    // ==========================================

    private void reserveInventoryForOrder(
            List<OrderItem> orderItems) {

        LocalDateTime expiresAt =
                LocalDateTime.now().plusMinutes(
                        RESERVATION_EXPIRATION_MINUTES);

        List<StockReservation> reservations =
                new ArrayList<>();

        List<OrderItem> sortedItems =
                new ArrayList<>(orderItems);

        sortedItems.sort(
                Comparator.comparing(
                        item -> item.getProduct().getId()));

        for (OrderItem orderItem : sortedItems) {

            Long productId =
                    orderItem.getProduct().getId();

            int quantity =
                    orderItem.getQuantity();

            inventoryService.reserveStock(
                    productId,
                    quantity);

            StockReservation reservation =
                    new StockReservation();

            reservation.setOrderItem(orderItem);

            reservation.setQuantity(quantity);

            reservation.setReservationStatus(
                    ReservationStatus.RESERVED);

            reservation.setExpiresAt(expiresAt);

            reservations.add(reservation);
        }

        stockReservationRepository
                .saveAllAndFlush(reservations);
    }


    // ==========================================
    // 32. CLEAR CART AFTER CHECKOUT
    // ==========================================

    private void clearCartAfterCheckout(Cart cart) {

        cartItemRepository.deleteByCartId(
                cart.getId());

        cartItemRepository.flush();

        cart.setUpdatedAt(LocalDateTime.now());

        cartRepository.saveAndFlush(cart);
    }


    // ==========================================
    // 33. CHECKOUT WITH OPTIONAL COUPON
    // ==========================================

    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    @Transactional
    public OrderResponse checkout(
            String email,
            CheckoutRequest request) {

        // Validate checkout request.

        validateCheckoutRequest(request);

        // Authenticate and lock customer.

        Customer customer =
                getCustomerForUpdate(email);

        // Check for existing checkout attempt.

        Optional<Order> existingOrder =
                orderRepository
                        .findByCustomerIdAndIdempotencyKey(
                                customer.getId(),
                                request.getIdempotencyKey());

        if (existingOrder.isPresent()) {

            Order order = existingOrder.get();

            validateIdempotencyRequest(
                    order,
                    request);

            return mapToOrderResponse(order);
        }

        // Validate payment method.

        validatePaymentMethod(
                request.getPaymentMethod());

        // Retrieve customer shopping cart.

        Cart cart = findCartForCheckout(
                customer.getId());

        // Retrieve cart items.

        List<CartItem> cartItems =
                getCartItemsForCheckout(
                        cart.getId());

        // Validate shipping address ownership.

        Address shippingAddress =
                findShippingAddress(
                        request.getAddressId(),
                        customer.getId());

        // Prepare initial order.

        Order order = createInitialOrder(
                customer,
                request);

        // Prepare order item snapshots.

        List<OrderItem> orderItems =
                prepareOrderItems(
                        order,
                        cartItems);

        // Calculate subtotal.

        BigDecimal subtotal =
                calculateSubtotal(orderItems);

        // Normalize optional coupon code.

        String couponCode =
                normalizeCouponCode(
                        request.getCouponCode());

        // Validate and lock coupon.

        CouponPreparation couponPreparation =
                null;

        if (couponCode != null) {

            couponPreparation =
                    couponUsageService
                            .prepareCouponForCheckout(
                                    couponCode,
                                    customer.getId(),
                                    subtotal);
        }

        // Apply order pricing.

        applyOrderPricing(
                order,
                orderItems,
                shippingAddress,
                couponPreparation);

        // Persist parent order.

        Order savedOrder =
                orderRepository.saveAndFlush(order);

        // Persist order items.

        List<OrderItem> savedOrderItems =
                saveOrderItems(orderItems);

        // Create shipping address snapshot.

        OrderAddress orderAddress =
                createShippingAddressSnapshot(
                        savedOrder,
                        shippingAddress);

        // Persist shipping address.

        saveShippingAddress(orderAddress);

        // Reserve inventory.

        reserveInventoryForOrder(
                savedOrderItems);

        // Reserve coupon usage.

        if (couponPreparation != null) {

            couponUsageService.reserveCoupon(
                    savedOrder,
                    couponPreparation);
        }

        // Clear shopping cart.

        clearCartAfterCheckout(cart);

        // Return complete order response.

        return mapToOrderResponse(savedOrder);
    }


    // ==========================================
    // 34. MAP ORDER ITEM RESPONSE
    // ==========================================

    private OrderItemResponse mapToOrderItemResponse(
            OrderItem orderItem) {

        OrderItemResponse response =
                new OrderItemResponse();

        BigDecimal unitPrice =
                normalizeMoney(orderItem.getUnitPrice());

        BigDecimal subtotal =
                normalizeMoney(orderItem.getSubtotal());

        BigDecimal originalUnitPrice =
                orderItem.getOriginalUnitPrice() == null
                        ? unitPrice
                        : normalizeMoney(
                                orderItem.getOriginalUnitPrice());

        BigDecimal originalSubtotal =
                orderItem.getOriginalSubtotal() == null
                        ? subtotal
                        : normalizeMoney(
                                orderItem.getOriginalSubtotal());

        BigDecimal discountPercentage =
                orderItem.getDiscountPercentage() == null
                        ? normalizeMoney(BigDecimal.ZERO)
                        : normalizeMoney(
                                orderItem.getDiscountPercentage());

        BigDecimal discountAmount =
                normalizeMoney(
                        originalUnitPrice.subtract(unitPrice));

        BigDecimal totalSavings =
                normalizeMoney(
                        originalSubtotal.subtract(subtotal));

        response.setId(orderItem.getId());

        response.setProductId(
                orderItem.getProduct().getId());

        response.setProductName(
                orderItem.getProductName());

        response.setSku(orderItem.getSku());

        response.setImageUrl(orderItem.getImageUrl());

        response.setOriginalUnitPrice(originalUnitPrice);

        response.setUnitPrice(unitPrice);

        response.setDiscountPercentage(discountPercentage);

        response.setDiscountAmount(discountAmount);

        response.setQuantity(orderItem.getQuantity());

        response.setOriginalSubtotal(originalSubtotal);

        response.setSubtotal(subtotal);

        response.setTotalSavings(totalSavings);

        response.setCreatedAt(orderItem.getCreatedAt());

        return response;
    }

    // ==========================================
    // 35. MAP SHIPPING ADDRESS RESPONSE
    // ==========================================

    private OrderAddressResponse mapToOrderAddressResponse(
            OrderAddress orderAddress) {

        OrderAddressResponse response =
                new OrderAddressResponse();

        response.setId(
                orderAddress.getId());

        response.setFullName(
                orderAddress.getFullName());

        response.setPhone(
                orderAddress.getPhone());

        response.setAddressLine1(
                orderAddress.getAddressLine1());

        response.setAddressLine2(
                orderAddress.getAddressLine2());

        response.setCity(
                orderAddress.getCity());

        response.setState(
                orderAddress.getState());

        response.setPostalCode(
                orderAddress.getPostalCode());

        response.setCountry(
                orderAddress.getCountry());

        response.setCreatedAt(
                orderAddress.getCreatedAt());

        return response;
    }


    // ==========================================
    // 36. CHECK CANCELLATION ELIGIBILITY
    // ==========================================

    private boolean isCancellationAllowed(Order order) {

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            return false;
        }

        return order.getPaymentStatus()
                        == PaymentStatus.INITIATED
                || order.getPaymentStatus()
                        == PaymentStatus.FAILED;
    }


    // ==========================================
    // 37. MAP COMPLETE ORDER RESPONSE
    // ==========================================

    private OrderResponse mapToOrderResponse(
            Order order) {

        List<OrderItem> orderItems =
                orderItemRepository
                        .findByOrderIdOrderByIdAsc(
                                order.getId());

        List<OrderItemResponse> itemResponses =
                orderItems.stream()
                        .map(this::mapToOrderItemResponse)
                        .toList();

        OrderAddress orderAddress =
                orderAddressRepository
                        .findByOrderId(order.getId())
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Order shipping address is missing"));

        long totalQuantity =
                orderItems.stream()
                        .mapToLong(OrderItem::getQuantity)
                        .sum();

        OrderResponse response =
                new OrderResponse();

        // Order information.

        response.setId(
                order.getId());

        response.setOrderNumber(
                order.getOrderNumber());

        // Customer information.

        response.setCustomerId(
                order.getCustomer().getId());

        response.setCustomerFirstName(
                order.getCustomerFirstName());

        response.setCustomerLastName(
                order.getCustomerLastName());

        response.setCustomerEmail(
                order.getCustomerEmail());

        // Order items.

        response.setItems(itemResponses);

        response.setTotalItems(
                itemResponses.size());

        response.setTotalQuantity(
                totalQuantity);

        // Shipping address.

        response.setShippingAddress(
                mapToOrderAddressResponse(orderAddress));

        // Pricing information.

     // Pricing information.

        BigDecimal subtotal =
                normalizeMoney(order.getSubtotal());

        BigDecimal originalSubtotal =
                order.getOriginalSubtotal() == null
                        ? subtotal
                        : normalizeMoney(
                                order.getOriginalSubtotal());

        BigDecimal productDiscountAmount =
                normalizeMoney(
                        originalSubtotal.subtract(subtotal));

        BigDecimal couponDiscountAmount =
                order.getDiscountAmount() == null
                        ? normalizeMoney(BigDecimal.ZERO)
                        : normalizeMoney(
                                order.getDiscountAmount());

        BigDecimal totalSavings =
                normalizeMoney(
                        productDiscountAmount.add(
                                couponDiscountAmount));

        response.setOriginalSubtotal(originalSubtotal);

        response.setProductDiscountAmount(productDiscountAmount);

        response.setSubtotal(subtotal);

        response.setProductDiscountApplied(
                productDiscountAmount.signum() > 0);

        response.setCouponCode(order.getCouponCode());

        response.setDiscountAmount(couponDiscountAmount);

        response.setCouponDiscountApplied(
                couponDiscountAmount.signum() > 0);

        response.setShippingCharge(order.getShippingCharge());

        response.setTaxAmount(order.getTaxAmount());

        response.setTotalSavings(totalSavings);

        response.setTotalAmount(order.getTotalAmount());

        response.setCurrency(order.getCurrency());

        // Order and payment information.

        response.setOrderStatus(
                order.getOrderStatus());

        response.setPaymentStatus(
                order.getPaymentStatus());

        response.setPaymentMethod(
                order.getPaymentMethod());

        // Cancellation information.

        response.setCancellationAllowed(
                isCancellationAllowed(order));

        response.setCancellationReason(
                order.getCancellationReason());

        response.setCancelledAt(
                order.getCancelledAt());

        // Order lifecycle timestamps.

        response.setPlacedAt(
                order.getPlacedAt());

        response.setConfirmedAt(
                order.getConfirmedAt());

        response.setProcessingAt(
                order.getProcessingAt());

        response.setShippedAt(
                order.getShippedAt());

        response.setOutForDeliveryAt(
                order.getOutForDeliveryAt());

        response.setDeliveredAt(
                order.getDeliveredAt());

        // Audit timestamps.

        response.setCreatedAt(
                order.getCreatedAt());

        response.setUpdatedAt(
                order.getUpdatedAt());

        return response;
    }


    // ==========================================
    // 38. GET STOCK RESERVATIONS WITH LOCK
    // ==========================================

    private List<StockReservation> getReservationsForUpdate(
            Long orderId) {

        List<StockReservation> reservations =
                stockReservationRepository
                        .findByOrderIdForUpdate(orderId);

        long expectedCount =
                orderItemRepository.countByOrderId(orderId);

        if (reservations.isEmpty()
                || reservations.size() != expectedCount) {

            throw new IllegalStateException(
                    "Order stock reservation records are incomplete");
        }

        return reservations;
    }


    // ==========================================
    // 39. CHECK RESERVATION EXPIRATION
    // ==========================================

    private boolean isReservationExpired(
            StockReservation reservation,
            LocalDateTime currentTime) {

        return !reservation.getExpiresAt()
                .isAfter(currentTime);
    }


    // ==========================================
    // 40. VALIDATE RESERVATION CONFIRMATION
    // ==========================================

    private void validateReservationForConfirmation(
            StockReservation reservation) {

        if (reservation.getReservationStatus()
                == ReservationStatus.CONFIRMED) {

            return;
        }

        if (reservation.getReservationStatus()
                != ReservationStatus.RESERVED) {

            throw new InvalidReservationStatusException(
                    "Only reserved stock can be confirmed");
        }

        // Verified successful payments may confirm stock
        // that remains reserved after its deadline.
        // Released stock cannot be confirmed.
    }


    // ==========================================
    // 41. CONFIRM RESERVED INVENTORY
    // ==========================================

    private void confirmInventoryForOrder(Order order) {

        List<StockReservation> reservations =
                getReservationsForUpdate(order.getId());

        LocalDateTime currentTime =
                LocalDateTime.now();

        // Validate all reservations first.

        for (StockReservation reservation : reservations) {

            validateReservationForConfirmation(
                    reservation);
        }

        // Confirm each stock reservation.

        for (StockReservation reservation : reservations) {

            if (reservation.getReservationStatus()
                    == ReservationStatus.CONFIRMED) {

                continue;
            }

            Long productId = reservation
                    .getOrderItem()
                    .getProduct()
                    .getId();

            int quantity =
                    reservation.getQuantity();

            inventoryService.confirmStock(
                    productId,
                    quantity);

            reservation.setReservationStatus(
                    ReservationStatus.CONFIRMED);

            reservation.setConfirmedAt(
                    currentTime);
        }

        stockReservationRepository
                .saveAllAndFlush(reservations);
    }


    // ==========================================
    // 42. VALIDATE RESERVATION RELEASE
    // ==========================================

    private void validateReservationForRelease(
            StockReservation reservation) {

        if (reservation.getReservationStatus()
                == ReservationStatus.RELEASED) {

            return;
        }

        if (reservation.getReservationStatus()
                != ReservationStatus.RESERVED) {

            throw new InvalidReservationStatusException(
                    "Only reserved stock can be released");
        }
    }


    // ==========================================
    // 43. RELEASE RESERVED INVENTORY
    // ==========================================

    private void releaseInventoryForOrder(
            Order order,
            String reason) {

        if (reason == null
                || reason.isBlank()
                || reason.length() > 500) {

            throw new IllegalArgumentException(
                    "Valid reservation release reason is required");
        }

        List<StockReservation> reservations =
                getReservationsForUpdate(order.getId());

        LocalDateTime currentTime =
                LocalDateTime.now();

        // Validate all reservations first.

        for (StockReservation reservation : reservations) {

            validateReservationForRelease(
                    reservation);
        }

        // Release each stock reservation.

        for (StockReservation reservation : reservations) {

            if (reservation.getReservationStatus()
                    == ReservationStatus.RELEASED) {

                continue;
            }

            Long productId = reservation
                    .getOrderItem()
                    .getProduct()
                    .getId();

            int quantity =
                    reservation.getQuantity();

            inventoryService.releaseStock(
                    productId,
                    quantity);

            reservation.setReservationStatus(
                    ReservationStatus.RELEASED);

            reservation.setReleasedAt(
                    currentTime);

            reservation.setReleaseReason(
                    reason.trim());
        }

        stockReservationRepository
                .saveAllAndFlush(reservations);
    }


    // ==========================================
    // 44. CHECK EXPIRED RESERVATIONS
    // ==========================================

    private boolean hasExpiredReservations(Order order) {

        List<StockReservation> reservations =
                getReservationsForUpdate(order.getId());

        LocalDateTime currentTime =
                LocalDateTime.now();

        return reservations.stream()
                .anyMatch(reservation ->

                        reservation.getReservationStatus()
                                == ReservationStatus.RESERVED

                        && isReservationExpired(
                                reservation,
                                currentTime));
    }


    // ==========================================
    // 45. REDEEM COUPON
    // ==========================================

    private void redeemCouponForOrder(Order order) {

        if (order.getCouponCode() == null) {

            return;
        }

        couponUsageService.redeemCoupon(order);
    }


    // ==========================================
    // 46. RELEASE COUPON
    // ==========================================

    private void releaseCouponForOrder(
            Order order,
            String reason) {

        if (order.getCouponCode() == null) {

            return;
        }

        couponUsageService.releaseCoupon(
                order,
                reason);
    }


    // ==========================================
    // 47. GET CUSTOMER ORDER HISTORY
    // ==========================================

    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getCustomerOrders(
            String email,
            OrderStatus orderStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Customer customer =
                getCustomerByEmail(email);

        Pageable pageable =
                OrderPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection);

        Page<Order> orders;

        if (orderStatus == null) {

            orders = orderRepository.findByCustomerId(
                    customer.getId(),
                    pageable);

        } else {

            orders = orderRepository
                    .findByCustomerIdAndOrderStatus(
                            customer.getId(),
                            orderStatus,
                            pageable);
        }

        Page<OrderResponse> responsePage =
                orders.map(this::mapToOrderResponse);

        return new PageResponse<>(responsePage);
    }


    // ==========================================
    // 48. GET CUSTOMER ORDER BY ID
    // ==========================================

    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    @Transactional(readOnly = true)
    public OrderResponse getCustomerOrderById(
            String email,
            Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        Customer customer =
                getCustomerByEmail(email);

        Order order = findOwnedOrder(
                orderId,
                customer.getId());

        return mapToOrderResponse(order);
    }


    // ==========================================
    // 49. GET ALL ORDERS
    // ==========================================

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getAllOrders(
            OrderStatus orderStatus,
            PaymentStatus paymentStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Pageable pageable =
                OrderPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection);

        Page<Order> orders;

        if (orderStatus != null && paymentStatus != null) {

            orders = orderRepository
                    .findByOrderStatusAndPaymentStatus(
                            orderStatus,
                            paymentStatus,
                            pageable);

        } else if (orderStatus != null) {

            orders = orderRepository
                    .findByOrderStatus(
                            orderStatus,
                            pageable);

        } else if (paymentStatus != null) {

            orders = orderRepository
                    .findByPaymentStatus(
                            paymentStatus,
                            pageable);

        } else {

            orders = orderRepository.findAll(pageable);
        }

        Page<OrderResponse> responsePage =
                orders.map(this::mapToOrderResponse);

        return new PageResponse<>(responsePage);
    }


    // ==========================================
    // 50. GET ADMIN ORDER BY ID
    // ==========================================

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        Order order =
                findOrderOrThrow(orderId);

        return mapToOrderResponse(order);
    }


    // ==========================================
    // 51. VALIDATE CANCELLATION REQUEST
    // ==========================================

    private void validateCancellationRequest(
            CancelOrderRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Cancellation request is required");
        }

        String reason =
                request.getCancellationReason();

        if (reason == null || reason.isBlank()) {

            throw new IllegalArgumentException(
                    "Cancellation reason is required");
        }

        if (reason.length() > 500) {

            throw new IllegalArgumentException(
                    "Cancellation reason must not exceed 500 characters");
        }
    }


    // ==========================================
    // 52. VALIDATE ORDER CANCELLATION
    // ==========================================

    private void validateOrderForCancellation(
            Order order) {

        OrderStatus orderStatus =
                order.getOrderStatus();

        if (orderStatus == OrderStatus.SHIPPED
                || orderStatus == OrderStatus.OUT_FOR_DELIVERY
                || orderStatus == OrderStatus.DELIVERED) {

            throw new OrderCancellationException(
                    "Order cannot be cancelled after shipment");
        }

        if (order.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || order.getPaymentStatus()
                == PaymentStatus.REFUNDED) {

            throw new OrderCancellationException(
                    "Paid order cancellation requires refund processing");
        }

        if (!isCancellationAllowed(order)) {

            throw new OrderCancellationException(
                    "Order is not eligible for cancellation");
        }
    }


    // ==========================================
    // 53. VALIDATE PAYMENT BEFORE CANCELLATION
    // ==========================================

    private void validatePaymentBeforeCancellation(
            Order order) {

        var existingPayment = paymentRepository
                .findByOrderIdForUpdate(order.getId());

        // No payment has been initiated.

        if (existingPayment.isEmpty()) {

            return;
        }

        var payment = existingPayment.get();

        // Gateway has confirmed cancellation.

        if (payment.getPaymentStatus()
                == PaymentStatus.CANCELLED) {

            return;
        }

        // Paid orders require a refund workflow.

        if (payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED) {

            throw new OrderCancellationException(
                    "Paid orders require a refund workflow");
        }

        // Payment outcome remains unresolved.

        throw new OrderCancellationException(
                "Payment must be reconciled before cancelling order");
    }


    // ==========================================
    // 54. MARK ORDER AS CANCELLED
    // ==========================================

    private void markOrderAsCancelled(
            Order order,
            String reason) {

        order.setOrderStatus(
                OrderStatus.CANCELLED);

        if (order.getPaymentStatus()
                == PaymentStatus.INITIATED) {

            order.setPaymentStatus(
                    PaymentStatus.CANCELLED);
        }

        order.setCancellationReason(
                reason.trim());

        order.setCancelledAt(
                LocalDateTime.now());
    }


    // ==========================================
    // 55. CANCEL CUSTOMER ORDER
    // ==========================================

    @PreAuthorize(
        "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    @Transactional
    public OrderResponse cancelCustomerOrder(
            String email,
            Long orderId,
            CancelOrderRequest request) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid order ID");
        }

        validateCancellationRequest(request);

        Customer customer =
                getCustomerForUpdate(email);

        Order order =
                findOwnedOrderForUpdate(
                        orderId,
                        customer.getId());

        // Prevent duplicate cancellation.

        if (order.getOrderStatus()
                == OrderStatus.CANCELLED) {

            return mapToOrderResponse(order);
        }

        // Validate cancellation eligibility.

        validateOrderForCancellation(order);

        // Validate payment outcome.

        validatePaymentBeforeCancellation(order);

        String reason =
                request.getCancellationReason().trim();

        // Release reserved inventory.

        releaseInventoryForOrder(
                order,
                reason);

        // Release reserved coupon.

        releaseCouponForOrder(
                order,
                reason);

        // Cancel order.

        markOrderAsCancelled(
                order,
                reason);

        Order savedOrder =
                orderRepository.saveAndFlush(order);

        return mapToOrderResponse(savedOrder);
    }


    // ==========================================
    // 56. VALIDATE ORDER STATUS REQUEST
    // ==========================================

    private void validateOrderStatusRequest(
            UpdateOrderStatusRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Order status update request is required");
        }

        if (request.getOrderStatus() == null) {

            throw new IllegalArgumentException(
                    "Order status is required");
        }
    }


    // ==========================================
    // 57. VALIDATE ORDER STATUS TRANSITION
    // ==========================================

    private void validateOrderStatusTransition(
            Order order,
            OrderStatus newStatus) {

        OrderStatus currentStatus =
                order.getOrderStatus();

        // Only paid orders can be fulfilled.

        if (order.getPaymentStatus()
                != PaymentStatus.SUCCESS) {

            throw new InvalidOrderStatusException(
                    "Order payment must be successful before fulfillment");
        }

        boolean validTransition = switch (currentStatus) {

            case PLACED ->
                    newStatus == OrderStatus.CONFIRMED;

            case CONFIRMED ->
                    newStatus == OrderStatus.PROCESSING;

            case PROCESSING ->
                    newStatus == OrderStatus.SHIPPED;

            case SHIPPED ->
                    newStatus == OrderStatus.OUT_FOR_DELIVERY;

            case OUT_FOR_DELIVERY ->
                    newStatus == OrderStatus.DELIVERED;

            default -> false;
        };

        if (!validTransition) {

            throw new InvalidOrderStatusException(
                    "Invalid order status transition from "
                            + currentStatus
                            + " to "
                            + newStatus);
        }
    }


    // ==========================================
    // 58. UPDATE ORDER STATUS TIMESTAMP
    // ==========================================

    private void updateOrderStatusTimestamp(
            Order order,
            OrderStatus newStatus) {

        LocalDateTime currentTime =
                LocalDateTime.now();

        switch (newStatus) {

            case CONFIRMED ->
                    order.setConfirmedAt(currentTime);

            case PROCESSING ->
                    order.setProcessingAt(currentTime);

            case SHIPPED ->
                    order.setShippedAt(currentTime);

            case OUT_FOR_DELIVERY ->
                    order.setOutForDeliveryAt(currentTime);

            case DELIVERED ->
                    order.setDeliveredAt(currentTime);

            default -> throw new InvalidOrderStatusException(
                    "Unsupported fulfillment status: "
                            + newStatus);
        }
    }


    // ==========================================
    // 59. UPDATE ORDER STATUS
    // ==========================================

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
    @Transactional
    public OrderResponse updateOrderStatus(
            Long orderId,
            UpdateOrderStatusRequest request) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        validateOrderStatusRequest(request);

        Order order =
                findOrderForUpdate(orderId);

        OrderStatus newStatus =
                request.getOrderStatus();

        // Prevent duplicate status updates.

        if (order.getOrderStatus() == newStatus) {

            return mapToOrderResponse(order);
        }

        validateOrderStatusTransition(
                order,
                newStatus);

        order.setOrderStatus(newStatus);

        updateOrderStatusTimestamp(
                order,
                newStatus);

        Order updatedOrder =
                orderRepository.saveAndFlush(order);

        return mapToOrderResponse(updatedOrder);
    }


    // ==========================================
    // 60. GET EXPIRED ORDER IDS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Long> getExpiredOrderIds() {

        return stockReservationRepository
                .findExpiredOrderIds(
                        ReservationStatus.RESERVED,
                        LocalDateTime.now(),
                        PageRequest.of(
                                0,
                                EXPIRATION_BATCH_SIZE));
    }


    // ==========================================
    // 61. CHECK ORDER EXPIRATION ELIGIBILITY
    // ==========================================

    private boolean isOrderEligibleForExpiration(
            Order order) {

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            return false;
        }

        if (order.getPaymentStatus()
                != PaymentStatus.INITIATED

                && order.getPaymentStatus()
                != PaymentStatus.FAILED) {

            return false;
        }

        return hasExpiredReservations(order);
    }


    // ==========================================
    // 62. EXPIRE UNPAID ORDER
    // ==========================================

    @Transactional
    public boolean expireOrder(Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid order ID");
        }

        Order order =
                findOrderForUpdate(orderId);

        // Verify payment before locking reservations.

        var existingPayment = paymentRepository
                .findByOrderIdForUpdate(order.getId());

        if (existingPayment.isPresent()) {

            var payment = existingPayment.get();

            if (payment.getPaymentStatus()
                    != PaymentStatus.CANCELLED) {

                return false;
            }
        }

        // Check expiration eligibility.

        if (!isOrderEligibleForExpiration(order)) {

            return false;
        }

        // Release reserved inventory.

        releaseInventoryForOrder(
                order,
                EXPIRATION_REASON);

        // Release reserved coupon.

        releaseCouponForOrder(
                order,
                EXPIRATION_REASON);

        // Cancel expired order.

        markOrderAsCancelled(
                order,
                EXPIRATION_REASON);

        orderRepository.saveAndFlush(order);

        return true;
    }


    // ==========================================
    // 63. CONFIRM ORDER AFTER SUCCESSFUL PAYMENT
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void confirmOrderAfterPayment(Long orderId) {

        Order order =
                findOrderForUpdate(orderId);

        // Prevent duplicate confirmation.

        if (order.getPaymentStatus()
                == PaymentStatus.SUCCESS) {

            return;
        }

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStatusException(
                    "Order is not awaiting payment");
        }

        if (order.getPaymentStatus()
                != PaymentStatus.INITIATED

                && order.getPaymentStatus()
                != PaymentStatus.FAILED) {

            throw new InvalidOrderStatusException(
                    "Order payment status does not allow confirmation");
        }

        // Confirm reserved inventory.
        // This method must only be called after
        // verified successful gateway payment.

        confirmInventoryForOrder(order);

        // Redeem reserved coupon.

        redeemCouponForOrder(order);

        // Update payment status.

        order.setPaymentStatus(
                PaymentStatus.SUCCESS);

        // Update order status.

        order.setOrderStatus(
                OrderStatus.PLACED);

        order.setPlacedAt(
                LocalDateTime.now());

        orderRepository.saveAndFlush(order);
    }


    // ==========================================
    // 64. CANCEL ORDER AFTER GATEWAY CANCELLATION
    // ==========================================

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelOrderAfterPaymentCancellation(
            Long orderId,
            String reason) {

        if (reason == null
                || reason.isBlank()
                || reason.length() > 500) {

            throw new IllegalArgumentException(
                    "Valid cancellation reason is required");
        }

        Order order =
                findOrderForUpdate(orderId);

        // Verify gateway payment cancellation.

        var payment = paymentRepository
                .findByOrderIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderCancellationException(
                                "Payment record not found"));

        if (payment.getPaymentStatus()
                != PaymentStatus.CANCELLED) {

            throw new OrderCancellationException(
                    "Gateway payment cancellation is not confirmed");
        }

        // Prevent duplicate cancellation.

        if (order.getOrderStatus()
                == OrderStatus.CANCELLED) {

            order.setPaymentStatus(
                    PaymentStatus.CANCELLED);

            orderRepository.saveAndFlush(order);

            return;
        }

        // Only unpaid orders can be cancelled here.

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new OrderCancellationException(
                    "Order requires a separate cancellation workflow");
        }

        // Release reserved inventory.

        releaseInventoryForOrder(
                order,
                reason);

        // Release reserved coupon.

        releaseCouponForOrder(
                order,
                reason);

        // Update payment status.

        order.setPaymentStatus(
                PaymentStatus.CANCELLED);

        // Cancel order.

        markOrderAsCancelled(
                order,
                reason);

        orderRepository.saveAndFlush(order);
    }
    
 // ==========================================
 // PUBLISH ORDER NOTIFICATION
 // ==========================================

 private void publishOrderNotification(Order order) {

     if (order.getOrderStatus()
             == OrderStatus.PENDING_PAYMENT) {

         return;
     }

     eventPublisher.publishEvent(

             new OrderNotificationEvent(

                     order.getCustomer().getId(),

                     order.getId(),

                     order.getOrderNumber(),

                     order.getOrderStatus()
             )
     );
 }
 
 private BigDecimal calculateOriginalSubtotal(
	        List<OrderItem> orderItems) {

	    if (orderItems == null || orderItems.isEmpty()) {

	        throw new EmptyCartException(
	                "Order must contain at least one product");
	    }

	    BigDecimal originalSubtotal = orderItems.stream()
	            .map(OrderItem::getOriginalSubtotal)
	            .reduce(BigDecimal.ZERO, BigDecimal::add);

	    return normalizeMoney(originalSubtotal);
	}


	private BigDecimal calculateProductDiscountAmount(
	        List<OrderItem> orderItems) {

	    BigDecimal originalSubtotal =
	            calculateOriginalSubtotal(orderItems);

	    BigDecimal discountedSubtotal =
	            calculateSubtotal(orderItems);

	    return normalizeMoney(
	            originalSubtotal.subtract(discountedSubtotal)
	    );
	}

}