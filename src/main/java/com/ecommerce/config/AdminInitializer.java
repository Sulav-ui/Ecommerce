package com.ecommerce.config;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.ecommerce.entity.Customer;
import com.ecommerce.enums.Role;
import com.ecommerce.repository.CustomerRepository;

@Component
@Profile("admin-setup")
public class AdminInitializer implements CommandLineRunner {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.email}")
    private String adminEmail;

    @Value("${admin.password}")
    private String adminPassword;

    public AdminInitializer(
            CustomerRepository customerRepository,
            PasswordEncoder passwordEncoder) {

        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {

        String email = adminEmail.trim()
                .toLowerCase(Locale.ROOT);

        if (customerRepository.existsByEmail(email)) {

            System.out.println("Admin setup skipped: email already exists");
            return;
        }

        if (adminPassword.length() < 12 ||
            adminPassword.getBytes(
                java.nio.charset.StandardCharsets.UTF_8).length > 72) {

            throw new IllegalArgumentException(
                    "Admin password must be at least 12 characters and at most 72 bytes");
        }

        Customer admin = new Customer();

        admin.setFirstName("System");
        admin.setLastName("Administrator");
        admin.setEmail(email);
        admin.setPassword(
                passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        admin.setActive(true);

        customerRepository.save(admin);

        System.out.println("Administrator account created successfully");
    }
}