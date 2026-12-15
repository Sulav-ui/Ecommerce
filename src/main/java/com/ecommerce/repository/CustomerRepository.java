package com.ecommerce.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ecommerce.entity.Customer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

import com.ecommerce.enums.Role;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
	
	List<Customer> findByRoleAndActiveTrue(Role role);
	
	Optional<Customer> findByEmail(String email);
	
	boolean existsByEmail(String email);
	
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT c FROM Customer c WHERE c.email = :email")
	Optional<Customer> findByEmailForUpdate(
	        @Param("email") String email);
	
	
}
