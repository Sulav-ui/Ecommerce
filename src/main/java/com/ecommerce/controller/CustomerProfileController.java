package com.ecommerce.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import jakarta.validation.Valid;

import com.ecommerce.dto.CustomerUpdateRequest;

import com.ecommerce.dto.CustomerResponse;
import com.ecommerce.service.CustomerService;

import com.ecommerce.dto.ChangePasswordRequest;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
public class CustomerProfileController {

    private final CustomerService customerService;

    public CustomerProfileController(
            CustomerService customerService) {

        this.customerService = customerService;
    }

    @GetMapping("/me")
    public ResponseEntity<CustomerResponse> getMyProfile(
            Authentication authentication) {

        String email = authentication.getName();

        CustomerResponse response =
                customerService.getCustomerProfile(email);

        return ResponseEntity.ok(response);
    }
    
    
    @PutMapping("/me")
    public ResponseEntity<CustomerResponse> updateMyProfile(
            Authentication authentication,
            @Valid @RequestBody CustomerUpdateRequest request) {

        String email = authentication.getName();

        CustomerResponse response =
                customerService.updateCustomerProfile(email, request);

        return ResponseEntity.ok(response);
    }
    
    @PutMapping("/me/password")
    public ResponseEntity<Map<String, String>> changePassword(
            Authentication authentication,
            @Valid @RequestBody ChangePasswordRequest request) {

        String email = authentication.getName();

        customerService.changePassword(email, request);

        return ResponseEntity.ok(
            Map.of("message", "Password changed successfully")
        );
    }
}