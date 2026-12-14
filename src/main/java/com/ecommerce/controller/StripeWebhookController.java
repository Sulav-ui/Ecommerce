package com.ecommerce.controller;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.service.StripeWebhookService;

@RestController
@RequestMapping("/api/webhooks")
public class StripeWebhookController {

    private final StripeWebhookService stripeWebhookService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public StripeWebhookController(
            StripeWebhookService stripeWebhookService) {

        this.stripeWebhookService = stripeWebhookService;
    }


    // ==========================================
    // 2. RECEIVE STRIPE WEBHOOK
    // ==========================================

    @PostMapping(
            value = "/stripe",
            consumes = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<Void> receiveStripeWebhook(

            @RequestBody String payload,

            @RequestHeader("Stripe-Signature")
            String signatureHeader) {

        // Verify signature and register webhook event

        stripeWebhookService.receiveWebhook(
                payload,
                signatureHeader
        );

        // Acknowledge successful event registration

        return ResponseEntity.ok().build();
    }

}