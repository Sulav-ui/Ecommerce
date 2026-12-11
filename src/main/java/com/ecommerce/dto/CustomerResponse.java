package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.Role;

import lombok.*;

@Getter
@Setter
public class CustomerResponse {
	
    private Long id;

    private String firstName;

    private String lastName;

    private String email;

    private String phone;

    private Role role;

    private boolean active;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}
