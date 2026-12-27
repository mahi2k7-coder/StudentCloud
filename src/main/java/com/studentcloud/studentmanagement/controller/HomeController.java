package com.studentcloud.studentmanagement.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    // API welcome endpoint
    @GetMapping("/api/home")
    public String home() {
        return "Welcome to StudentCloud - Student Management System!";
    }

}