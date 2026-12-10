package org.mapnaom.ticketingspringbootapp.web;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.security.LoginService;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final LoginService service;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(service.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUser> me(@AuthenticationPrincipal AuthUser user) {
        return ResponseEntity.ok(user);
    }
}
