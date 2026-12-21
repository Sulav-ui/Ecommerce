package com.ecommerce.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.ecommerce.security.JwtAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter
            jwtAuthenticationFilter;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter) {

        this.jwtAuthenticationFilter =
                jwtAuthenticationFilter;
    }


    // ==========================================
    // 2. SECURITY FILTER CHAIN
    // ==========================================

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            .csrf(csrf -> csrf.disable())

            .authorizeHttpRequests(auth -> auth

                // ==========================================
                // PUBLIC AUTHENTICATION ENDPOINTS
                // ==========================================

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login"
                ).permitAll()


                // ==========================================
                // PUBLIC CATEGORY ENDPOINTS
                // ==========================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/categories",
                    "/api/categories/**"
                ).permitAll()


                // ==========================================
                // PUBLIC PRODUCT ENDPOINTS
                // ==========================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/products",
                    "/api/products/**"
                ).permitAll()


                // ==========================================
                // PUBLIC APPLICATION CONFIGURATION
                // ==========================================

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/configuration",
                    "/api/configuration/payment-methods"
                ).permitAll()


                // ==========================================
                // STRIPE WEBHOOK ENDPOINT
                // ==========================================

                .requestMatchers(
                    HttpMethod.POST,
                    "/api/webhooks/stripe"
                ).permitAll()


                // ==========================================
                // ADMIN ENDPOINTS
                // ==========================================

                // Includes administrator order cancellation
                // management and retry endpoints.

                .requestMatchers(
                    "/api/admin/**"
                ).hasRole("ADMIN")


                // ==========================================
                // OPERATIONS ENDPOINTS
                // ==========================================

                .requestMatchers(
                    "/api/operations/**"
                ).hasAnyRole("ADMIN", "OPERATIONS")


                // ==========================================
                // CUSTOMER ORDER CANCELLATION ENDPOINTS
                // ==========================================

                .requestMatchers(
                    "/api/customer/order-cancellations",
                    "/api/customer/order-cancellations/**"
                ).hasRole("CUSTOMER")


                // ==========================================
                // CUSTOMER ENDPOINTS
                // ==========================================

                .requestMatchers(
                    "/api/customers/**",
                    "/api/addresses/**",
                    "/api/cart",
                    "/api/cart/**",
                    "/api/wishlist",
                    "/api/wishlist/**",
                    "/api/orders",
                    "/api/orders/**",
                    "/api/payments",
                    "/api/payments/**"
                ).hasRole("CUSTOMER")


                // ==========================================
                // CHECKOUT ENDPOINTS
                // ==========================================

                .requestMatchers(
                    "/api/checkout",
                    "/api/checkout/**"
                ).hasRole("CUSTOMER")


                // ==========================================
                // TEMPORARY TEST ENDPOINTS
                // ==========================================

                .requestMatchers(
                    "/api/test/**"
                ).authenticated()


                // ==========================================
                // DENY UNDEFINED ENDPOINTS
                // ==========================================

                .anyRequest().denyAll()

            )


            // ==========================================
            // 3. STATELESS SESSION MANAGEMENT
            // ==========================================

            .sessionManagement(session -> session

                .sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )


            // ==========================================
            // 4. EXCEPTION HANDLING
            // ==========================================

            .exceptionHandling(exception -> exception

                // Handle 401 Unauthorized.

                .authenticationEntryPoint(
                    (request, response, ex) -> {

                        response.setStatus(401);

                        response.setContentType(
                            "application/json"
                        );

                        response.getWriter().write(
                            "{\"status\":401,"
                            + "\"message\":\"Authentication required\"}"
                        );
                    }
                )

                // Handle 403 Forbidden.

                .accessDeniedHandler(
                    (request, response, ex) -> {

                        response.setStatus(403);

                        response.setContentType(
                            "application/json"
                        );

                        response.getWriter().write(
                            "{\"status\":403,"
                            + "\"message\":\"Access denied\"}"
                        );
                    }
                )
            )


            // ==========================================
            // 5. DISABLE DEFAULT AUTHENTICATION
            // ==========================================

            .formLogin(form -> form.disable())

            .httpBasic(basic -> basic.disable())


            // ==========================================
            // 6. REGISTER JWT AUTHENTICATION FILTER
            // ==========================================

            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }


    // ==========================================
    // 7. PREVENT DUPLICATE FILTER REGISTRATION
    // ==========================================

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter>
            jwtFilterRegistration() {

        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(
                        jwtAuthenticationFilter
                );

        registration.setEnabled(false);

        return registration;
    }

}