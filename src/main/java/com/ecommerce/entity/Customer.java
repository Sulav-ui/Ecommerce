package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.Role;

import jakarta.persistence.*;
import lombok.*;


@Entity
@Table(name = "customers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Customer {
	 @Id
	    @GeneratedValue(strategy = GenerationType.IDENTITY)
	    private Long id;

	    @Column(nullable = false, length = 100)
	    private String firstName;

	    @Column(nullable = false, length = 100)
	    private String lastName;

	    @Column(nullable = false, unique = true)
	    private String email;

	    @Column(nullable = false)
	    private String password;

	    @Column(length = 20)
	    private String phone;

	    @Enumerated(EnumType.STRING)
	    @Column(nullable = false)
	    private Role role = Role.CUSTOMER;

	    @Column(nullable = false)
	    private boolean active = true;

	    @Column(updatable = false)
	    private LocalDateTime createdAt;

	    private LocalDateTime updatedAt;

	    @PrePersist
	    public void onCreate() {
	        createdAt = LocalDateTime.now();
	        updatedAt = LocalDateTime.now();
	    }

	    @PreUpdate
	    public void onUpdate() {
	        updatedAt = LocalDateTime.now();
	    }
	
	

}
