package com.ecommerce.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "stripe")
public class StripeProperties {

    private boolean enabled = false;

    private boolean liveMode = false;

    private Api api = new Api();

    private Webhook webhook = new Webhook();


    @Getter
    @Setter
    public static class Api {

        private String secretKey;

        private String publishableKey;

    }


    @Getter
    @Setter
    public static class Webhook {

        private String secret;

    }

}