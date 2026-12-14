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
public class JwtAuthenticationFilter extends OncePerRequestFilter {
	 private final JwtService jwtService;
	    private final CustomUserDetailsService userDetailsService;

	    public JwtAuthenticationFilter(
	            JwtService jwtService,
	            CustomUserDetailsService userDetailsService) {

	        this.jwtService = jwtService;
	        this.userDetailsService = userDetailsService;
	    }

	    @Override
	    protected void doFilterInternal(
	            HttpServletRequest request,
	            HttpServletResponse response,
	            FilterChain filterChain)
	            throws ServletException, IOException {

	        String authHeader = request.getHeader("Authorization");

	        // Check whether JWT is present
	        if (authHeader == null ||
	                !authHeader.startsWith("Bearer ")) {

	            filterChain.doFilter(request, response);
	            return;
	        }

	        // Extract JWT token
	        String jwt = authHeader.substring(7);

	        try {

	            // Extract customer email
	            String email = jwtService.extractEmail(jwt);

	            if (email != null &&
	                    SecurityContextHolder.getContext()
	                    .getAuthentication() == null) {

	                UserDetails userDetails =
	                        userDetailsService.loadUserByUsername(email);

	                // Validate token and account status
	                if (userDetails.isEnabled() &&
	                        jwtService.isTokenValid(
	                                jwt, userDetails.getUsername())) {

	                    UsernamePasswordAuthenticationToken authToken =
	                            new UsernamePasswordAuthenticationToken(
	                                    userDetails,
	                                    null,
	                                    userDetails.getAuthorities());

	                    authToken.setDetails(
	                            new WebAuthenticationDetailsSource()
	                                    .buildDetails(request));

	                    SecurityContextHolder.getContext()
	                            .setAuthentication(authToken);
	                }
	            }

	        } catch (JwtException | IllegalArgumentException |
	                 UsernameNotFoundException ex) {

	            SecurityContextHolder.clearContext();

	            response.setStatus(
	                    HttpServletResponse.SC_UNAUTHORIZED);

	            response.setContentType("application/json");

	            response.getWriter().write(
	                    "{\"status\":401,\"message\":\"Invalid or expired token\"}");

	            return;
	        }

	        filterChain.doFilter(request, response);
	    }
	    
	    @Override
	    protected boolean shouldNotFilter(
	            HttpServletRequest request) {

	        return "POST".equalsIgnoreCase(request.getMethod())
	                && "/api/webhooks/stripe".equals(
	                        request.getServletPath()
	                );
	    }

}
