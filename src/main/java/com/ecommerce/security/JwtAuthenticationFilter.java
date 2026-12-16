package com.ecommerce.security;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


@Component
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {


    private final JwtService jwtService;

    private final CustomUserDetailsService userDetailsService;


    public JwtAuthenticationFilter(

            JwtService jwtService,

            CustomUserDetailsService userDetailsService
    ) {

        this.jwtService = jwtService;

        this.userDetailsService = userDetailsService;

    }


    // ==========================================
    // 1. JWT AUTHENTICATION
    // ==========================================

    @Override
    protected void doFilterInternal(

            HttpServletRequest request,

            HttpServletResponse response,

            FilterChain filterChain

    ) throws ServletException, IOException {


        String authHeader =
                request.getHeader("Authorization");


        // Continue without JWT authentication
        // when no Bearer token is provided.

        if (authHeader == null
                || !authHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);

            return;

        }


        String jwt = authHeader.substring(7).trim();


        // Reject empty JWT tokens.

        if (jwt.isBlank()) {

            sendUnauthorizedResponse(response);

            return;

        }


        try {

            // Extract customer email.

            String email = jwtService.extractEmail(jwt);


            if (email == null || email.isBlank()) {

                sendUnauthorizedResponse(response);

                return;

            }


            if (SecurityContextHolder.getContext()
                    .getAuthentication() == null) {


                // Retrieve current account information
                // directly from the database.

                UserDetails userDetails =
                        userDetailsService
                                .loadUserByUsername(email);


                // Validate current account status.

                if (!userDetails.isEnabled()

                        || !userDetails.isAccountNonLocked()

                        || !userDetails.isAccountNonExpired()

                        || !userDetails
                                .isCredentialsNonExpired()) {

                    sendUnauthorizedResponse(response);

                    return;

                }


                // Validate JWT signature, subject
                // and expiration through JwtService.

                if (!jwtService.isTokenValid(
                        jwt,
                        userDetails.getUsername()
                )) {

                    sendUnauthorizedResponse(response);

                    return;

                }


                // Create authenticated security token.

                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(

                                userDetails,

                                null,

                                userDetails.getAuthorities()
                        );


                authToken.setDetails(

                        new WebAuthenticationDetailsSource()
                                .buildDetails(request)
                );


                // Establish authentication.

                SecurityContextHolder.getContext()
                        .setAuthentication(authToken);

            }

        } catch (

                JwtException

                | IllegalArgumentException

                | UsernameNotFoundException ex

        ) {

            sendUnauthorizedResponse(response);

            return;

        }


        filterChain.doFilter(request, response);

    }


    // ==========================================
    // 2. UNAUTHORIZED RESPONSE
    // ==========================================

    private void sendUnauthorizedResponse(

            HttpServletResponse response

    ) throws IOException {


        SecurityContextHolder.clearContext();


        response.setStatus(
                HttpServletResponse.SC_UNAUTHORIZED
        );


        response.setContentType("application/json");

        response.setCharacterEncoding("UTF-8");


        response.getWriter().write(
                """
                {
                    "status": 401,
                    "message": "Invalid or expired token"
                }
                """
        );

    }


    // ==========================================
    // 3. EXCLUDE STRIPE WEBHOOKS
    // ==========================================

    @Override
    protected boolean shouldNotFilter(

            HttpServletRequest request
    ) {

        return "POST".equalsIgnoreCase(
                request.getMethod()
        )

                && "/api/webhooks/stripe".equals(
                        request.getServletPath()
                );

    }

}