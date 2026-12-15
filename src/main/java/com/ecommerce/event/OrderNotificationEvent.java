package com.ecommerce.event;

import com.ecommerce.enums.OrderStatus;

public record OrderNotificationEvent(

        Long customerId,

        Long orderId,

        String orderNumber,

        OrderStatus orderStatus

) {
}