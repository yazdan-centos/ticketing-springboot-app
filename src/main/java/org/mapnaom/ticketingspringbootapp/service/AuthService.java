package org.mapnaom.ticketingspringbootapp.service;

import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.dto.auth.LoginRequest;
import org.mapnaom.ticketingspringbootapp.dto.auth.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);

    AuthUser me(AuthUser caller);

    AuthUser resolvePrincipal(long userId);
}
