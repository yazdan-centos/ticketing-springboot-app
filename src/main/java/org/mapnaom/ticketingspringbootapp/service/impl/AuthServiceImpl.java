package org.mapnaom.ticketingspringbootapp.service.impl;

import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.mapnaom.ticketingspringbootapp.dto.auth.*;
import org.mapnaom.ticketingspringbootapp.entity.User;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.service.PermissionService;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

@Service
@Transactional
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository users;
    private final PermissionService permissions;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;

    private static final long LIFETIME_SECONDS = 28800;

    @Override
    public LoginResponse login(LoginRequest request) {
        User user = users.findByUsernameIgnoreCase(request.username().strip())
                .filter(row -> passwords.matches(request.password(), row.getPassword()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا گذرواژه نادرست است."));
        if (!user.isActive()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "حساب کاربری غیرفعال است.");
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().subject(user.getId().toString()).issuedAt(now)
                .expiresAt(now.plusSeconds(LIFETIME_SECONDS)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var jwt = encoder.encode(JwtEncoderParameters.from(header, claims));
        return new LoginResponse(jwt.getTokenValue(), LoginResponse.TokenType.Bearer, LIFETIME_SECONDS, principal(user));
    }

    @Override
    @Transactional(readOnly = true)
    public AuthUser resolvePrincipal(long userId) {
        return users.findById(userId).filter(User::isActive).map(this::principal)
                .orElseThrow(() -> new org.springframework.security.oauth2.server.resource.InvalidBearerTokenException(
                        "احراز هویت ناموفق بود."));
    }

    private AuthUser principal(User user) {
        var effective = permissions.getUser(null, user.getId()).effective();
        return new AuthUser(user.getId(), user.getUsername(), user.getFullName(), user.getRole(),
                user.getCustomer() == null ? null : user.getCustomer().getId(), effective);
    }

    @Override
    public AuthUser me(AuthUser caller) {
        return caller;
    }
}
