package com.ecommerce.security;

import java.util.Locale;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.ecommerce.entity.Customer;
import com.ecommerce.repository.CustomerRepository;


@Service
public class CustomUserDetailsService
        implements UserDetailsService {

    private final CustomerRepository customerRepository;


    public CustomUserDetailsService(
            CustomerRepository customerRepository) {

        this.customerRepository = customerRepository;

    }


    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        if (email == null || email.isBlank()) {

            throw new UsernameNotFoundException(
                    "Invalid user account"
            );

        }


        String normalizedEmail = email.trim()
                .toLowerCase(Locale.ROOT);


        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new UsernameNotFoundException(
                                "Invalid user account"
                        )
                );


        // Reject deactivated accounts
        if (!customer.isActive()) {

            throw new UsernameNotFoundException(
                    "Invalid user account"
            );

        }


        return User.builder()

                .username(customer.getEmail())

                .password(customer.getPassword())

                .roles(customer.getRole().name())

                .disabled(!customer.isActive())

                .accountExpired(false)

                .accountLocked(false)

                .credentialsExpired(false)

                .build();

    }

}