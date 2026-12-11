package com.ecommerce.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.ecommerce.config.PasswordConfig;
import com.ecommerce.dto.CustomerRegistrationRequest;
import com.ecommerce.dto.CustomerResponse;
import com.ecommerce.entity.Customer;
import com.ecommerce.enums.Role;
import com.ecommerce.repository.CustomerRepository;

import com.ecommerce.exception.DuplicateEmailException;
import com.ecommerce.dto.CustomerLoginRequest;
import com.ecommerce.exception.InvalidCredentialsException;

import com.ecommerce.dto.LoginResponse;
import com.ecommerce.security.JwtService;

@Service
public class CustomerService {
	
	private final CustomerRepository customerRepository;
	private final PasswordEncoder  passwordEncoder;
	private final JwtService jwtService;
	
	public CustomerService(CustomerRepository customerRepository, PasswordEncoder passwordEncoder,JwtService jwtService) {

	       this.customerRepository = customerRepository;
	       this.passwordEncoder = passwordEncoder;
	       this.jwtService = jwtService;
	    }
	
	public CustomerResponse registerCustomer(CustomerRegistrationRequest request) {
		String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
		
		// Checking duplicate email
		if (customerRepository.existsByEmail(email)) {
		    throw new DuplicateEmailException("Email Already Exists");
		}
		
		  // Validate BCrypt password byte limit
        if (request.getPassword()
                .getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "Password must not exceed 72 bytes");
        }
		
        Customer customer = new Customer();
        customer.setFirstName(request.getFirstName());
        customer.setLastName(request.getLastName());
        customer.setEmail(email);
        customer.setPhone(request.getPhone());
        // Hash password
        customer.setPassword(
                passwordEncoder.encode(request.getPassword()));

        // Assign default role and status
        customer.setRole(Role.CUSTOMER);
        customer.setActive(true);
        
        // Save customer to database
        Customer savedCustomer =
                customerRepository.save(customer);
        
        // Convert Entity to Response DTO
        return mapToResponse(savedCustomer);
		
	}
	  private CustomerResponse mapToResponse(Customer customer) {

	        CustomerResponse response = new CustomerResponse();

	        response.setId(customer.getId());
	        response.setFirstName(customer.getFirstName());
	        response.setLastName(customer.getLastName());
	        response.setEmail(customer.getEmail());
	        response.setPhone(customer.getPhone());
	        response.setRole(customer.getRole());
	        response.setActive(customer.isActive());
	        response.setCreatedAt(customer.getCreatedAt());
	        response.setUpdatedAt(customer.getUpdatedAt());
	        
	        return response;

	  }
	  
	  public LoginResponse loginCustomer(
		        CustomerLoginRequest request) {

		    String email = request.getEmail()
		            .trim()
		            .toLowerCase(Locale.ROOT);

		    Customer customer = customerRepository
		            .findByEmail(email)
		            .orElseThrow(() ->
		                    new InvalidCredentialsException(
		                            "Invalid email or password"));

		    // Validate password length
		    if (request.getPassword()
		            .getBytes(StandardCharsets.UTF_8).length > 72) {

		        throw new InvalidCredentialsException(
		                "Invalid email or password");
		    }

		    // Verify password
		    if (!passwordEncoder.matches(
		            request.getPassword(),
		            customer.getPassword())) {

		        throw new InvalidCredentialsException(
		                "Invalid email or password");
		    }

		    // Check account status
		    if (!customer.isActive()) {

		        throw new InvalidCredentialsException(
		                "Invalid email or password");
		    }

		    // Generate JWT token
		    String token = jwtService.generateToken(
		            customer.getEmail());

		    // Return token and customer details
		    return new LoginResponse(
		            token,
		            "Bearer",
		            mapToResponse(customer)
		    );
		}
	

}
