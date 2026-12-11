package com.ecommerce.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {

    @GetMapping("/api/test")
    public String test() {
        return "E-Commerce API is running";
    }

    @GetMapping("/api/customers/test")
    public String customerTest() {
        return "Customer access successful";
    }

    @GetMapping("/api/admin/test")
    public String adminTest() {
        return "Admin access successful";
    }

    @GetMapping("/api/operations/test")
    public String operationsTest() {
        return "Operations access successful";
    }
}