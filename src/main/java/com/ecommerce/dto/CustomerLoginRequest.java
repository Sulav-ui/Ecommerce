package com.ecommerce.dto;

import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CustomerLoginRequest {
	
	   @NotBlank(message = "Email is required")
	   @Email(message = "Invalid email format")
	   private String email;

	   @NotBlank(message = "Password is required")
	   private String password;

}
