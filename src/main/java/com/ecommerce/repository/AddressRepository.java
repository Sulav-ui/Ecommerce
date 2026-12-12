package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Address;

@Repository
public interface AddressRepository
        extends JpaRepository<Address, Long> {

    List<Address> findByCustomerId(Long customerId);

    Optional<Address> findByIdAndCustomerId(
            Long id, Long customerId);

    Optional<Address> findByCustomerIdAndDefaultAddressTrue(
            Long customerId);

    boolean existsByCustomerId(Long customerId);

    long countByCustomerId(Long customerId);
}