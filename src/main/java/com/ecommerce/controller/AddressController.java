package com.ecommerce.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.service.AddressService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    // 1. Add address
    @PostMapping
    public ResponseEntity<AddressResponse> addAddress(
            Authentication authentication,
            @Valid @RequestBody AddressRequest request) {

        String email = authentication.getName();

        AddressResponse response =
                addressService.addAddress(email, request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // 2. Retrieve all addresses
    @GetMapping
    public ResponseEntity<List<AddressResponse>> getAllAddresses(
            Authentication authentication) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                addressService.getAllAddresses(email));
    }

    // 3. Retrieve specific address
    @GetMapping("/{id}")
    public ResponseEntity<AddressResponse> getAddressById(
            Authentication authentication,
            @PathVariable("id") Long id) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                addressService.getAddressById(email, id));
    }

    // 4. Update address
    @PutMapping("/{id}")
    public ResponseEntity<AddressResponse> updateAddress(
            Authentication authentication,
            @PathVariable("id") Long id,
            @Valid @RequestBody AddressRequest request) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                addressService.updateAddress(email, id, request));
    }

    // 5. Delete address
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAddress(
            Authentication authentication,
            @PathVariable("id") Long id) {

        String email = authentication.getName();

        addressService.deleteAddress(email, id);

        return ResponseEntity.noContent().build();
    }

    // 6. Set default address
    @PatchMapping("/{id}/default")
    public ResponseEntity<AddressResponse> setDefaultAddress(
            Authentication authentication,
            @PathVariable("id") Long id) {

        String email = authentication.getName();

        return ResponseEntity.ok(
                addressService.setDefaultAddress(email, id));
    }
}