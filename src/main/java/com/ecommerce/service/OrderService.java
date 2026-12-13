package com.ecommerce.service;

import org.springframework.stereotype.Service;

import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.CartItemRepository;
import com.ecommerce.repository.CartRepository;
import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderAddressRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.StockReservationRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import com.ecommerce.entity.OrderAddress;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.ecommerce.dto.CancelOrderRequest;
import com.ecommerce.exception.OrderCancellationException;
import com.ecommerce.dto.UpdateOrderStatusRequest;
import com.ecommerce.exception.InvalidOrderStatusException;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.util.OrderPagination;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.StockReservation;
import com.ecommerce.enums.ReservationStatus;
import com.ecommerce.repository.CategoryRepository;

import com.ecommerce.dto.CheckoutRequest;

import com.ecommerce.entity.Address;
import com.ecommerce.entity.Cart;
import com.ecommerce.entity.CartItem;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Category;

import com.ecommerce.enums.PaymentMethod;

import com.ecommerce.exception.AddressNotFoundException;
import com.ecommerce.exception.EmptyCartException;
import com.ecommerce.exception.InvalidPaymentMethodException;
import com.ecommerce.exception.ProductNotFoundException;
import com.ecommerce.exception.ProductUnavailableException;
import com.ecommerce.exception.IdempotencyConflictException;

import java.util.Locale;

import com.ecommerce.entity.Customer;
import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.entity.Order;
import com.ecommerce.exception.OrderNotFoundException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import com.ecommerce.dto.OrderResponse;
import com.ecommerce.dto.OrderItemResponse;
import com.ecommerce.dto.OrderAddressResponse;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;

import com.ecommerce.entity.OrderItem;

import com.ecommerce.exception.InvalidReservationStatusException;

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
    
    private static final String DEFAULT_CURRENCY = "USD";

    private static final int MONEY_SCALE = 2;

    private static final RoundingMode MONEY_ROUNDING =
            RoundingMode.HALF_UP;

    private static final BigDecimal MAX_ORDER_AMOUNT =
            new BigDecimal("99999999999999999.99");
    
    private static final long RESERVATION_EXPIRATION_MINUTES = 15;
    
    private final CategoryRepository categoryRepository;
    
    private static final int EXPIRATION_BATCH_SIZE = 100;

    private static final String EXPIRATION_REASON =
            "Order automatically cancelled due to payment timeout";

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
            InventoryService inventoryService, CategoryRepository categoryRepository) {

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
    }
    
    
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
    
    
    private OrderAddress createShippingAddressSnapshot(
            Order order,
            Address address) {

        OrderAddress orderAddress = new OrderAddress();

        orderAddress.setOrder(order);

        orderAddress.setFullName(address.getFullName());

        orderAddress.setPhone(address.getPhone());

        orderAddress.setAddressLine1(
                address.getAddressLine1());

        orderAddress.setAddressLine2(
                address.getAddressLine2());

        orderAddress.setCity(address.getCity());

        orderAddress.setState(address.getState());

        orderAddress.setPostalCode(
                address.getPostalCode());

        orderAddress.setCountry(address.getCountry());

        return orderAddress;
    }
    
    private OrderAddress saveShippingAddress(
            OrderAddress orderAddress) {

        return orderAddressRepository
                .saveAndFlush(orderAddress);
    }
    
    
    private BigDecimal calculateDiscount(
            BigDecimal subtotal) {

        // Coupon and discount logic will be implemented later.

        return normalizeMoney(BigDecimal.ZERO);
    }
    
    private BigDecimal calculateShippingCharge(
            BigDecimal subtotal,
            Address shippingAddress) {

        // Shipping charge policies will be implemented later.

        return normalizeMoney(BigDecimal.ZERO);
    }
    
    
    private BigDecimal calculateTax(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            Address shippingAddress) {

        // Location-based tax calculation will be implemented later.

        return normalizeMoney(BigDecimal.ZERO);
    }
    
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
    
    private void applyOrderPricing(
            Order order,
            List<OrderItem> orderItems,
            Address shippingAddress) {

        BigDecimal subtotal =
                calculateSubtotal(orderItems);

        BigDecimal discountAmount =
                calculateDiscount(subtotal);

        BigDecimal shippingCharge =
                calculateShippingCharge(
                        subtotal,
                        shippingAddress);

        BigDecimal taxAmount =
                calculateTax(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        shippingAddress);

        BigDecimal totalAmount =
                calculateTotalAmount(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        taxAmount);

        order.setSubtotal(subtotal);

        order.setDiscountAmount(discountAmount);

        order.setShippingCharge(shippingCharge);

        order.setTaxAmount(taxAmount);

        order.setTotalAmount(totalAmount);

        order.setCurrency(DEFAULT_CURRENCY);
    }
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
    
    
    private OrderItem createOrderItemSnapshot(
            Order order,
            Product product,
            int quantity) {

        if (quantity <= 0) {
            throw new IllegalArgumentException(
                    "Product quantity must be positive");
        }

        BigDecimal unitPrice =
                normalizeMoney(product.getPrice());

        BigDecimal subtotal =
                calculateItemSubtotal(unitPrice, quantity);

        OrderItem orderItem = new OrderItem();

        orderItem.setOrder(order);

        orderItem.setProduct(product);

        orderItem.setProductName(product.getName());

        orderItem.setSku(product.getSku());

        orderItem.setImageUrl(product.getImageUrl());

        orderItem.setUnitPrice(unitPrice);

        orderItem.setQuantity(quantity);

        orderItem.setSubtotal(subtotal);

        return orderItem;
    }
    
    private List<OrderItem> prepareOrderItems(
            Order order,
            List<CartItem> cartItems) {

        if (cartItems == null || cartItems.isEmpty()) {

            throw new EmptyCartException(
                    "Shopping cart is empty");
        }

        List<CartItem> sortedCartItems =
                new ArrayList<>(cartItems);

        sortedCartItems.sort(
                Comparator.comparing(
                        item -> item.getProduct().getId()));

        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : sortedCartItems) {

            Long productId =
                    cartItem.getProduct().getId();

            Product product =
                    findProductForCheckout(productId);

            OrderItem orderItem =
                    createOrderItemSnapshot(
                            order,
                            product,
                            cartItem.getQuantity());

            orderItems.add(orderItem);
        }

        return orderItems;
    }
    
    private List<OrderItem> saveOrderItems(
            List<OrderItem> orderItems) {

        return orderItemRepository
                .saveAllAndFlush(orderItems);
    }
    
    private Order findOrderOrThrow(Long orderId) {

        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }
    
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
    
    private Order findOrderForUpdate(Long orderId) {

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"));
    }
    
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
    
    private String generateOrderNumber() {

        String date = LocalDate.now()
                .format(DateTimeFormatter.BASIC_ISO_DATE);

        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);

        return "ORD-" + date + "-" + uniqueId;
    }
    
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

        String idempotencyKey = request.getIdempotencyKey();

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() < 16
                || idempotencyKey.length() > 100
                || !idempotencyKey.equals(idempotencyKey.trim())) {

            throw new IllegalArgumentException(
                    "Invalid idempotency key");
        }
    }
    
    private Cart findCartForCheckout(Long customerId) {

        return cartRepository
                .findByCustomerId(customerId)
                .orElseThrow(() ->
                        new EmptyCartException(
                                "Shopping cart is empty"));
    }
    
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
    
    
    private void validatePaymentMethod(
            PaymentMethod paymentMethod) {

        if (paymentMethod == null) {
            throw new InvalidPaymentMethodException(
                    "Payment method is required");
        }

        switch (paymentMethod) {

            case CREDIT_CARD, DEBIT_CARD -> {
                // Supported for initial checkout
            }

            default -> throw new InvalidPaymentMethodException(
                    "Selected payment method is not supported");
        }
    }
    
    
    private Product findProductForCheckout(Long productId) {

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

        order.setCustomerEmail(customer.getEmail());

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
    
    private void reserveInventoryForOrder(
            List<OrderItem> orderItems) {

        LocalDateTime expiresAt = LocalDateTime.now()
                .plusMinutes(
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

            int quantity = orderItem.getQuantity();

            // Reserve stock using existing InventoryService.

            inventoryService.reserveStock(
                    productId,
                    quantity);

            // Create order-specific reservation record.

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
    
    private void clearCartAfterCheckout(Cart cart) {

        cartItemRepository.deleteByCartId(
                cart.getId());

        cartItemRepository.flush();

        cart.setUpdatedAt(LocalDateTime.now());

        cartRepository.saveAndFlush(cart);
    }
    
    @Transactional
    public OrderResponse checkout(
            String email,
            CheckoutRequest request) {

        // 1. Validate checkout request.

        validateCheckoutRequest(request);

        // 2. Authenticate and lock customer.

        Customer customer =
                getCustomerForUpdate(email);

        // 3. Check for an existing checkout attempt.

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

        // 4. Validate payment method.

        validatePaymentMethod(
                request.getPaymentMethod());

        // 5. Retrieve customer shopping cart.

        Cart cart = findCartForCheckout(
                customer.getId());

        // 6. Retrieve and validate cart items.

        List<CartItem> cartItems =
                getCartItemsForCheckout(
                        cart.getId());

        // 7. Validate shipping address ownership.

        Address shippingAddress =
                findShippingAddress(
                        request.getAddressId(),
                        customer.getId());

        // 8. Prepare initial order.

        Order order = createInitialOrder(
                customer,
                request);

        // 9. Prepare historical order item snapshots.

        List<OrderItem> orderItems =
                prepareOrderItems(
                        order,
                        cartItems);

        // 10. Calculate complete order pricing.

        applyOrderPricing(
                order,
                orderItems,
                shippingAddress);

        // 11. Persist parent order.

        Order savedOrder =
                orderRepository.saveAndFlush(order);

        // 12. Persist order items.

        List<OrderItem> savedOrderItems =
                saveOrderItems(orderItems);

        // 13. Create shipping address snapshot.

        OrderAddress orderAddress =
                createShippingAddressSnapshot(
                        savedOrder,
                        shippingAddress);

        // 14. Persist shipping address.

        saveShippingAddress(orderAddress);

        // 15. Reserve inventory.

        reserveInventoryForOrder(
                savedOrderItems);

        // 16. Clear customer shopping cart.

        clearCartAfterCheckout(cart);

        // 17. Return complete order response.

        return mapToOrderResponse(savedOrder);
    }
    
    private void validateIdempotencyRequest(
            Order existingOrder,
            CheckoutRequest request) {

        boolean sameAddress = request.getAddressId()
                .equals(existingOrder.getCheckoutAddressId());

        boolean samePaymentMethod =
                existingOrder.getPaymentMethod()
                        == request.getPaymentMethod();

        if (!sameAddress || !samePaymentMethod) {

            throw new IdempotencyConflictException(
                    "Idempotency key already used with "
                            + "different checkout parameters");
        }
    }
    
    
    private OrderItemResponse mapToOrderItemResponse(
            OrderItem orderItem) {

        OrderItemResponse response =
                new OrderItemResponse();

        response.setId(orderItem.getId());

        response.setProductId(
                orderItem.getProduct().getId());

        response.setProductName(
                orderItem.getProductName());

        response.setSku(orderItem.getSku());

        response.setImageUrl(orderItem.getImageUrl());

        response.setUnitPrice(orderItem.getUnitPrice());

        response.setQuantity(orderItem.getQuantity());

        response.setSubtotal(orderItem.getSubtotal());

        response.setCreatedAt(orderItem.getCreatedAt());

        return response;
    }
    
    private OrderAddressResponse mapToOrderAddressResponse(
            OrderAddress orderAddress) {

        OrderAddressResponse response =
                new OrderAddressResponse();

        response.setId(orderAddress.getId());

        response.setFullName(orderAddress.getFullName());

        response.setPhone(orderAddress.getPhone());

        response.setAddressLine1(
                orderAddress.getAddressLine1());

        response.setAddressLine2(
                orderAddress.getAddressLine2());

        response.setCity(orderAddress.getCity());

        response.setState(orderAddress.getState());

        response.setPostalCode(
                orderAddress.getPostalCode());

        response.setCountry(orderAddress.getCountry());

        response.setCreatedAt(
                orderAddress.getCreatedAt());

        return response;
    }
    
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
    
    private void validateOrderForCancellation(Order order) {

        OrderStatus orderStatus = order.getOrderStatus();

        if (orderStatus == OrderStatus.SHIPPED
                || orderStatus == OrderStatus.OUT_FOR_DELIVERY
                || orderStatus == OrderStatus.DELIVERED) {

            throw new OrderCancellationException(
                    "Order cannot be cancelled after shipment");
        }

        if (order.getPaymentStatus()
                == PaymentStatus.SUCCESS) {

            throw new OrderCancellationException(
                    "Paid order cancellation requires refund processing");
        }

        if (!isCancellationAllowed(order)) {

            throw new OrderCancellationException(
                    "Order is not eligible for cancellation");
        }
    }
    
    private void markOrderAsCancelled(
            Order order,
            String reason) {

        order.setOrderStatus(OrderStatus.CANCELLED);

        if (order.getPaymentStatus()
                == PaymentStatus.INITIATED) {

            order.setPaymentStatus(
                    PaymentStatus.CANCELLED);
        }

        order.setCancellationReason(reason.trim());

        order.setCancelledAt(LocalDateTime.now());
    }
    
    @PreAuthorize("hasRole('CUSTOMER')")
    @Transactional
    public OrderResponse cancelCustomerOrder(
            String email,
            Long orderId,
            CancelOrderRequest request) {

        // 1. Validate order ID.

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        // 2. Validate cancellation request.

        validateCancellationRequest(request);

        // 3. Retrieve authenticated customer.

        Customer customer = getCustomerForUpdate(email);

        // 4. Retrieve and lock customer-owned order.

        Order order = findOwnedOrderForUpdate(
                orderId,
                customer.getId());

        // 5. Prevent duplicate cancellation.

        if (order.getOrderStatus()
                == OrderStatus.CANCELLED) {

            return mapToOrderResponse(order);
        }

        // 6. Validate cancellation eligibility.

        validateOrderForCancellation(order);

        // 7. Retrieve cancellation reason.

        String reason =
                request.getCancellationReason().trim();

        // 8. Release reserved inventory.

        releaseInventoryForOrder(order, reason);

        // 9. Update order cancellation information.

        markOrderAsCancelled(order, reason);

        // 10. Persist updated order.

        Order cancelledOrder =
                orderRepository.saveAndFlush(order);

        // 11. Return complete order response.

        return mapToOrderResponse(cancelledOrder);
    }
    
    private OrderResponse mapToOrderResponse(Order order) {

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

        long totalQuantity = orderItems.stream()
                .mapToLong(OrderItem::getQuantity)
                .sum();

        OrderResponse response = new OrderResponse();

        // Order information

        response.setId(order.getId());

        response.setOrderNumber(
                order.getOrderNumber());

        // Customer information

        response.setCustomerId(
                order.getCustomer().getId());

        response.setCustomerFirstName(
                order.getCustomerFirstName());

        response.setCustomerLastName(
                order.getCustomerLastName());

        response.setCustomerEmail(
                order.getCustomerEmail());

        // Order items

        response.setItems(itemResponses);

        response.setTotalItems(itemResponses.size());

        response.setTotalQuantity(totalQuantity);

        // Shipping address

        response.setShippingAddress(
                mapToOrderAddressResponse(orderAddress));

        // Pricing information

        response.setSubtotal(order.getSubtotal());

        response.setDiscountAmount(
                order.getDiscountAmount());

        response.setShippingCharge(
                order.getShippingCharge());

        response.setTaxAmount(order.getTaxAmount());

        response.setTotalAmount(order.getTotalAmount());

        response.setCurrency(order.getCurrency());

        // Order and payment status

        response.setOrderStatus(order.getOrderStatus());

        response.setPaymentStatus(order.getPaymentStatus());

        response.setPaymentMethod(order.getPaymentMethod());

        // Cancellation information

        response.setCancellationAllowed(
                isCancellationAllowed(order));

        response.setCancellationReason(
                order.getCancellationReason());

        response.setCancelledAt(order.getCancelledAt());

        // Order tracking timestamps

        response.setPlacedAt(order.getPlacedAt());

        response.setConfirmedAt(order.getConfirmedAt());

        response.setProcessingAt(order.getProcessingAt());

        response.setShippedAt(order.getShippedAt());

        response.setOutForDeliveryAt(
                order.getOutForDeliveryAt());

        response.setDeliveredAt(order.getDeliveredAt());

        // Audit timestamps

        response.setCreatedAt(order.getCreatedAt());

        response.setUpdatedAt(order.getUpdatedAt());

        return response;
    }
    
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
    
    private boolean isReservationExpired(
            StockReservation reservation,
            LocalDateTime currentTime) {

        return !reservation.getExpiresAt()
                .isAfter(currentTime);
    }
    
    private void validateReservationForConfirmation(
            StockReservation reservation,
            LocalDateTime currentTime) {

        if (reservation.getReservationStatus()
                == ReservationStatus.CONFIRMED) {

            return;
        }

        if (reservation.getReservationStatus()
                != ReservationStatus.RESERVED) {

            throw new InvalidReservationStatusException(
                    "Only reserved stock can be confirmed");
        }

        if (isReservationExpired(
                reservation,
                currentTime)) {

            throw new InvalidReservationStatusException(
                    "Stock reservation has expired");
        }
    }
    
    private void confirmInventoryForOrder(Order order) {

        List<StockReservation> reservations =
                getReservationsForUpdate(order.getId());

        LocalDateTime currentTime = LocalDateTime.now();

        // Validate all reservations before modifying inventory.

        for (StockReservation reservation : reservations) {

            validateReservationForConfirmation(
                    reservation,
                    currentTime);
        }

        for (StockReservation reservation : reservations) {

            if (reservation.getReservationStatus()
                    == ReservationStatus.CONFIRMED) {

                continue;
            }

            Long productId = reservation
                    .getOrderItem()
                    .getProduct()
                    .getId();

            int quantity = reservation.getQuantity();

            // Deduct physical and reserved inventory.

            inventoryService.confirmStock(
                    productId,
                    quantity);

            reservation.setReservationStatus(
                    ReservationStatus.CONFIRMED);

            reservation.setConfirmedAt(currentTime);
        }

        stockReservationRepository
                .saveAllAndFlush(reservations);
    }
    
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

        LocalDateTime currentTime = LocalDateTime.now();

        // Validate all reservations before releasing stock.

        for (StockReservation reservation : reservations) {

            validateReservationForRelease(reservation);
        }

        for (StockReservation reservation : reservations) {

            if (reservation.getReservationStatus()
                    == ReservationStatus.RELEASED) {

                continue;
            }

            Long productId = reservation
                    .getOrderItem()
                    .getProduct()
                    .getId();

            int quantity = reservation.getQuantity();

            // Release reserved inventory.

            inventoryService.releaseStock(
                    productId,
                    quantity);

            reservation.setReservationStatus(
                    ReservationStatus.RELEASED);

            reservation.setReleasedAt(currentTime);

            reservation.setReleaseReason(reason.trim());
        }

        stockReservationRepository
                .saveAllAndFlush(reservations);
    }
    
    private boolean hasExpiredReservations(Order order) {

        List<StockReservation> reservations =
                getReservationsForUpdate(order.getId());

        LocalDateTime currentTime = LocalDateTime.now();

        return reservations.stream()
                .anyMatch(reservation ->
                        reservation.getReservationStatus()
                                == ReservationStatus.RESERVED
                        && isReservationExpired(
                                reservation,
                                currentTime));
    }
    
    
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getCustomerOrders(
            String email,
            OrderStatus orderStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Customer customer = getCustomerByEmail(email);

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
    
    @Transactional(readOnly = true)
    public OrderResponse getCustomerOrderById(
            String email,
            Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        Customer customer = getCustomerByEmail(email);

        Order order = findOwnedOrder(
                orderId,
                customer.getId());

        return mapToOrderResponse(order);
    }
    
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
    
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        Order order = findOrderOrThrow(orderId);

        return mapToOrderResponse(order);
    }
    
    private void validateCancellationRequest(
            CancelOrderRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Cancellation request is required");
        }

        String reason = request.getCancellationReason();

        if (reason == null || reason.isBlank()) {

            throw new IllegalArgumentException(
                    "Cancellation reason is required");
        }

        if (reason.length() > 500) {

            throw new IllegalArgumentException(
                    "Cancellation reason must not exceed 500 characters");
        }
    }
    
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
    
    private void validateOrderStatusTransition(
            Order order,
            OrderStatus newStatus) {

        OrderStatus currentStatus =
                order.getOrderStatus();

        // Only successfully paid orders can be fulfilled.

        if (order.getPaymentStatus()
                != PaymentStatus.SUCCESS) {

            throw new InvalidOrderStatusException(
                    "Order payment must be successful before fulfillment");
        }

        // Validate the requested status transition.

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
    
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATIONS')")
    @Transactional
    public OrderResponse updateOrderStatus(
            Long orderId,
            UpdateOrderStatusRequest request) {

        // 1. Validate order ID.

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        // 2. Validate request.

        validateOrderStatusRequest(request);

        // 3. Retrieve and lock order.

        Order order = findOrderForUpdate(orderId);

        // 4. Retrieve requested status.

        OrderStatus newStatus =
                request.getOrderStatus();

        // 5. Handle duplicate status requests.

        if (order.getOrderStatus() == newStatus) {

            return mapToOrderResponse(order);
        }

        // 6. Validate status transition.

        validateOrderStatusTransition(
                order,
                newStatus);

        // 7. Update order status.

        order.setOrderStatus(newStatus);

        // 8. Update corresponding timestamp.

        updateOrderStatusTimestamp(
                order,
                newStatus);

        // 9. Persist updated order.

        Order updatedOrder =
                orderRepository.saveAndFlush(order);

        // 10. Return complete order response.

        return mapToOrderResponse(updatedOrder);
    }
    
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
    
    @Transactional
    public boolean expireOrder(Long orderId) {

        // 1. Validate order ID.

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required");
        }

        // 2. Retrieve and lock order.

        Order order = findOrderForUpdate(orderId);

        // 3. Revalidate expiration eligibility.

        if (!isOrderEligibleForExpiration(order)) {

            return false;
        }

        // 4. Release reserved inventory.

        releaseInventoryForOrder(
                order,
                EXPIRATION_REASON);

        // 5. Mark order as cancelled.

        markOrderAsCancelled(
                order,
                EXPIRATION_REASON);

        // 6. Persist updated order.

        orderRepository.saveAndFlush(order);

        return true;
    }
}