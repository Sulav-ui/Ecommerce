package com.ecommerce.scheduler;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.service.OrderService;

@Component
public class OrderExpirationScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    OrderExpirationScheduler.class);

    private final OrderService orderService;

    public OrderExpirationScheduler(
            OrderService orderService) {

        this.orderService = orderService;
    }

    @Scheduled(
            fixedDelayString =
                    "${order.expiration.scheduler-delay:60000}",
            initialDelayString =
                    "${order.expiration.initial-delay:60000}")
    public void processExpiredOrders() {

        List<Long> expiredOrderIds =
                orderService.getExpiredOrderIds();

        if (expiredOrderIds.isEmpty()) {

            return;
        }

        int expiredCount = 0;

        for (Long orderId : expiredOrderIds) {

            try {

                boolean expired =
                        orderService.expireOrder(orderId);

                if (expired) {

                    expiredCount++;

                    logger.info(
                            "Expired order successfully: {}",
                            orderId);
                }

            } catch (Exception ex) {

                logger.error(
                        "Failed to expire order: {}",
                        orderId,
                        ex);
            }
        }

        logger.info(
                "Order expiration completed. Candidates: {}, Expired: {}",
                expiredOrderIds.size(),
                expiredCount);
    }
}