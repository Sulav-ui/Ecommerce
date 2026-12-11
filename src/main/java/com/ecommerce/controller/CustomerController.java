package com.ecommerce.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.CustomerRegistrationRequest;
import com.ecommerce.dto.CustomerResponse;
import com.ecommerce.service.CustomerService;

import jakarta.validation.Valid;

import com.ecommerce.dto.CustomerLoginRequest;

import com.ecommerce.dto.LoginResponse;

@RestController
@RequestMapping("/api/auth")
public class CustomerController {
	 private final CustomerService customerService;

	    public CustomerController(CustomerService customerService) {
	        this.customerService = customerService;
	    }

	    @PostMapping("/register")
	    public ResponseEntity<CustomerResponse> registerCustomer(
	            @Valid @RequestBody CustomerRegistrationRequest request) {

	        CustomerResponse response =
	                customerService.registerCustomer(request);

	        return ResponseEntity
	                .status(HttpStatus.CREATED)
	                .body(response);
	    }
	    
	    @PostMapping("/login")
	    public ResponseEntity<LoginResponse> loginCustomer(
	            @Valid @RequestBody CustomerLoginRequest request) {

	        LoginResponse response =
	                customerService.loginCustomer(request);

	        return ResponseEntity.ok(response);
	    }

}
