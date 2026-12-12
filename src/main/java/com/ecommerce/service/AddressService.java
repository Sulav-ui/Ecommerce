package com.ecommerce.service;

import java.util.List;
import java.util.Comparator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.AddressRequest;
import com.ecommerce.dto.AddressResponse;
import com.ecommerce.entity.Address;
import com.ecommerce.entity.Customer;
import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.exception.AddressNotFoundException;
import com.ecommerce.repository.AddressRepository;
import com.ecommerce.repository.CustomerRepository;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final CustomerRepository customerRepository;

    public AddressService(
            AddressRepository addressRepository,
            CustomerRepository customerRepository) {

        this.addressRepository = addressRepository;
        this.customerRepository = customerRepository;
    }

    // Retrieve customer for read operations
    private Customer getCustomerByEmail(String email) {

        return customerRepository.findByEmail(email)
                .orElseThrow(() ->
                    new InvalidCredentialsException(
                        "Authentication required"));
    }

    // Retrieve customer with pessimistic write lock
    private Customer getCustomerForUpdate(String email) {

        return customerRepository.findByEmailForUpdate(email)
                .orElseThrow(() ->
                    new InvalidCredentialsException(
                        "Authentication required"));
    }

    // Map request DTO to entity
    private void mapRequestToEntity(
            AddressRequest request, Address address) {

        address.setAddressType(request.getAddressType());
        address.setFullName(request.getFullName().trim());
        address.setPhone(request.getPhone().trim());
        address.setAddressLine1(request.getAddressLine1().trim());
        address.setAddressLine2(request.getAddressLine2());
        address.setCity(request.getCity().trim());
        address.setState(request.getState().trim());
        address.setPostalCode(request.getPostalCode().trim());
        address.setCountry(request.getCountry().trim());
    }

    // Map entity to response DTO
    private AddressResponse mapToResponse(Address address) {

        AddressResponse response = new AddressResponse();

        response.setId(address.getId());
        response.setAddressType(address.getAddressType());
        response.setFullName(address.getFullName());
        response.setPhone(address.getPhone());
        response.setAddressLine1(address.getAddressLine1());
        response.setAddressLine2(address.getAddressLine2());
        response.setCity(address.getCity());
        response.setState(address.getState());
        response.setPostalCode(address.getPostalCode());
        response.setCountry(address.getCountry());
        response.setDefaultAddress(address.isDefaultAddress());
        response.setCreatedAt(address.getCreatedAt());
        response.setUpdatedAt(address.getUpdatedAt());

        return response;
    }

    // Add new address
    @Transactional
    public AddressResponse addAddress(
            String email, AddressRequest request) {

        // Acquire pessimistic write lock
        Customer customer = getCustomerForUpdate(email);

        boolean firstAddress =
                !addressRepository.existsByCustomerId(
                        customer.getId());

        Address address = new Address();

        address.setCustomer(customer);

        mapRequestToEntity(request, address);

        boolean makeDefault =
                firstAddress || request.isDefaultAddress();

        if (makeDefault) {

            addressRepository
                .findByCustomerIdAndDefaultAddressTrue(
                        customer.getId())
                .ifPresent(existingAddress -> {

                    existingAddress.setDefaultAddress(false);
                    addressRepository.save(existingAddress);
                });
        }

        address.setDefaultAddress(makeDefault);

        Address savedAddress = addressRepository.save(address);

        return mapToResponse(savedAddress);
    }

    // Retrieve all customer addresses
    @Transactional(readOnly = true)
    public List<AddressResponse> getAllAddresses(String email) {

        Customer customer = getCustomerByEmail(email);

        return addressRepository
                .findByCustomerId(customer.getId())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // Verify address ownership
    private Address getOwnedAddress(
            Long addressId, Long customerId) {

        return addressRepository
                .findByIdAndCustomerId(addressId, customerId)
                .orElseThrow(() ->
                    new AddressNotFoundException(
                        "Address not found"));
    }

    // Retrieve individual address
    @Transactional(readOnly = true)
    public AddressResponse getAddressById(
            String email, Long addressId) {

        Customer customer = getCustomerByEmail(email);

        Address address = getOwnedAddress(
                addressId, customer.getId());

        return mapToResponse(address);
    }

    // Update existing address
    @Transactional
    public AddressResponse updateAddress(
            String email, Long addressId,
            AddressRequest request) {

        // Acquire pessimistic write lock
        Customer customer = getCustomerForUpdate(email);

        Address address = getOwnedAddress(
                addressId, customer.getId());

        mapRequestToEntity(request, address);

        if (request.isDefaultAddress()
                && !address.isDefaultAddress()) {

            addressRepository
                .findByCustomerIdAndDefaultAddressTrue(
                        customer.getId())
                .ifPresent(existingAddress -> {

                    existingAddress.setDefaultAddress(false);
                    addressRepository.save(existingAddress);
                });

            address.setDefaultAddress(true);
        }

        Address updatedAddress =
                addressRepository.saveAndFlush(address);

        return mapToResponse(updatedAddress);
    }

    // Delete address
    @Transactional
    public void deleteAddress(String email, Long addressId) {

        // Acquire pessimistic write lock
        Customer customer = getCustomerForUpdate(email);

        Address address = getOwnedAddress(
                addressId, customer.getId());

        boolean wasDefault = address.isDefaultAddress();

        addressRepository.delete(address);
        addressRepository.flush();

        if (wasDefault) {

            addressRepository
                .findByCustomerId(customer.getId())
                .stream()
                .min(Comparator.comparing(Address::getId))
                .ifPresent(newDefaultAddress -> {

                    newDefaultAddress.setDefaultAddress(true);
                    addressRepository.save(newDefaultAddress);
                });
        }
    }

    // Change default address
    @Transactional
    public AddressResponse setDefaultAddress(
            String email, Long addressId) {

        // Acquire pessimistic write lock
        Customer customer = getCustomerForUpdate(email);

        Address address = getOwnedAddress(
                addressId, customer.getId());

        if (address.isDefaultAddress()) {

            return mapToResponse(address);
        }

        addressRepository
            .findByCustomerIdAndDefaultAddressTrue(
                    customer.getId())
            .ifPresent(existingAddress -> {

                existingAddress.setDefaultAddress(false);
                addressRepository.save(existingAddress);
            });

        address.setDefaultAddress(true);

        Address updatedAddress =
                addressRepository.saveAndFlush(address);

        return mapToResponse(updatedAddress);
    }
}