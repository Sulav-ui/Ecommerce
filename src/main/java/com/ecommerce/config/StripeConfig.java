package com.ecommerce.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;

import com.stripe.Stripe;

import jakarta.annotation.PostConstruct;

@Configuration
public class StripeConfig {

    private static final Logger logger =
            LoggerFactory.getLogger(StripeConfig.class);

    private final StripeProperties stripeProperties;


    // 1. Constructor injection

    public StripeConfig(StripeProperties stripeProperties) {
        this.stripeProperties = stripeProperties;
    }


    // 2. Initialize Stripe configuration

    @PostConstruct
    public void initializeStripe() {

        if (!stripeProperties.isEnabled()) {

            logger.info("Stripe payment integration is disabled");

            return;
        }

        validateStripeConfiguration();

        Stripe.apiKey =
                stripeProperties.getApi().getSecretKey();

        Stripe.setConnectTimeout(10000);

        Stripe.setReadTimeout(30000);

        Stripe.setMaxNetworkRetries(2);

        logger.info(
                "Stripe payment gateway initialized in test mode"
        );
    }


    // 3. Validate Stripe configuration

    private void validateStripeConfiguration() {

        String secretKey =
                stripeProperties.getApi().getSecretKey();

        String publishableKey =
                stripeProperties.getApi().getPublishableKey();

        String webhookSecret =
                stripeProperties.getWebhook().getSecret();


        // Validate environment

        if (stripeProperties.isLiveMode()) {

            throw new IllegalStateException(
                    "Stripe live mode is not supported"
            );
        }


        // Validate secret key

        if (secretKey == null || secretKey.isBlank()) {

            throw new IllegalStateException(
                    "Stripe secret key is required"
            );
        }

        if (!secretKey.startsWith("sk_test_")) {

            throw new IllegalStateException(
                    "A Stripe test secret key is required"
            );
        }


        // Validate optional publishable key

        if (publishableKey != null
                && !publishableKey.isBlank()
                && !publishableKey.startsWith("pk_test_")) {

            throw new IllegalStateException(
                    "Invalid Stripe test publishable key"
            );
        }


        // Validate webhook signing secret

        if (webhookSecret == null
                || webhookSecret.isBlank()
                || !webhookSecret.startsWith("whsec_")) {

            throw new IllegalStateException(
                    "A valid Stripe webhook signing secret is required"
            );
        }
    }

}