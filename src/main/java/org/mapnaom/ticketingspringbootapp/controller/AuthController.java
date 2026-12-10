package org.mapnaom.ticketingspringbootapp.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.auth.LoginRequest;
import org.mapnaom.ticketingspringbootapp.dto.auth.LoginResponse;
import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService service;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public AuthUser me(@AuthenticationPrincipal AuthUser caller) {
        return service.me(caller);
    }
}
