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
import com.ecommerce.dto.CustomerUpdateRequest;
import org.springframework.transaction.annotation.Transactional;
import com.ecommerce.dto.ChangePasswordRequest;
import java.nio.charset.StandardCharsets;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;

import com.ecommerce.event.CustomerNotificationEvent;
import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

@Service
public class CustomerService {
	
	private final CustomerRepository customerRepository;
	private final PasswordEncoder  passwordEncoder;
	private final JwtService jwtService;
	private final ApplicationEventPublisher eventPublisher;
	
	public CustomerService(CustomerRepository customerRepository, PasswordEncoder passwordEncoder,JwtService jwtService, ApplicationEventPublisher eventPublisher) {

	       this.customerRepository = customerRepository;
	       this.passwordEncoder = passwordEncoder;
	       this.jwtService = jwtService;
	       this.eventPublisher = eventPublisher;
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
	  
	 
	  public CustomerResponse getCustomerProfile(String email) {

		    Customer customer = customerRepository.findByEmail(email)
		            .orElseThrow(() ->
		                new InvalidCredentialsException("Authentication required")
		            );

		    return mapToResponse(customer);
		}
	  
	  @Transactional
	  public CustomerResponse updateCustomerProfile(
	          String email, CustomerUpdateRequest request) {

	      Customer customer = customerRepository.findByEmail(email)
	              .orElseThrow(() ->
	                  new InvalidCredentialsException("Authentication required")
	              );

	      customer.setFirstName(request.getFirstName().trim());
	      customer.setLastName(request.getLastName().trim());
	      customer.setPhone(request.getPhone());

	      Customer updatedCustomer = customerRepository.save(customer);

	      return mapToResponse(updatedCustomer);
	  }
	  
	  
	  @Transactional
	  public void changePassword(
	          String email, ChangePasswordRequest request) {

	      Customer customer = customerRepository.findByEmail(email)
	              .orElseThrow(() ->
	                  new InvalidCredentialsException("Authentication required")
	              );

	      // Verify current password
	      if (request.getCurrentPassword()
	              .getBytes(StandardCharsets.UTF_8).length > 72
	              || !passwordEncoder.matches(
	                  request.getCurrentPassword(),
	                  customer.getPassword())) {

	          throw new IllegalArgumentException(
	                  "Current password is incorrect");
	      }

	      // Verify new password and confirmation
	      if (!request.getNewPassword()
	              .equals(request.getConfirmPassword())) {

	          throw new IllegalArgumentException(
	                  "New password and confirm password do not match");
	      }

	      // Validate BCrypt byte limit
	      if (request.getNewPassword()
	              .getBytes(StandardCharsets.UTF_8).length > 72) {

	          throw new IllegalArgumentException(
	                  "Password must not exceed 72 bytes");
	      }

	      // Prevent reuse of current password
	      if (passwordEncoder.matches(
	              request.getNewPassword(),
	              customer.getPassword())) {

	          throw new IllegalArgumentException(
	                  "New password must be different from current password");
	      }

	      // Hash and update the password
	      customer.setPassword(
	              passwordEncoder.encode(request.getNewPassword()));

	      // Save updated customer
	      customerRepository.save(customer);
	  }
	  
	// ==========================================
	// PUBLISH REGISTRATION NOTIFICATION
	// ==========================================

	private void publishRegistrationNotification(
	        Customer customer) {

	    eventPublisher.publishEvent(
	            new CustomerNotificationEvent(
	                    customer.getId(),

	                    "Welcome to our store!",

	                    "Hello " + customer.getFirstName()
	                            + ", your account has been "
	                            + "registered successfully.",

	                    NotificationType.ACCOUNT_REGISTERED,

	                    NotificationPriority.NORMAL,

	                    "ACCOUNT_REGISTERED:"
	                            + customer.getId()
	            ));
	}
	
	// ==========================================
	// PUBLISH PASSWORD CHANGE NOTIFICATION
	// ==========================================

	private void publishPasswordChangeNotification(
	        Customer customer) {

	    eventPublisher.publishEvent(
	            new CustomerNotificationEvent(
	                    customer.getId(),

	                    "Password changed successfully",

	                    "Your account password has been changed. "
	                            + "If you did not make this change, "
	                            + "please contact customer support.",

	                    NotificationType.PASSWORD_CHANGED,

	                    NotificationPriority.HIGH,

	                    "PASSWORD_CHANGED:"
	                            + customer.getId()
	                            + ":"
	                            + UUID.randomUUID()
	            ));
	}

}
