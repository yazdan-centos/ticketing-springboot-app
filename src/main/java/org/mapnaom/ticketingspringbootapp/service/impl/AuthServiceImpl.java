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
import io.jsonwebtoken.Jwts;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;

@Service
@Transactional
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository users;
    private final PermissionService permissions;
    private final AuthenticationManager loginManager;
    private final SecretKey jwtKey;

    private static final long LIFETIME_SECONDS = 28800;

    @Override
    public LoginResponse login(LoginRequest request) {
        String username = request.username().strip();
        org.springframework.security.core.Authentication authenticated;
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا گذرواژه نادرست است.");
        }
        try {
            authenticated = loginManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(username, request.password()));
        } catch (BadCredentialsException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "نام کاربری یا گذرواژه نادرست است.");
        } catch (DisabledException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "حساب کاربری غیرفعال است.");
        }
        var identity = (org.mapnaom.ticketingspringbootapp.config.LoginPrincipal) authenticated.getPrincipal();
        User user = users.lockById(identity.id())
                .filter(row -> row.isActive() && row.getVersion() == identity.version())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "احراز هویت ناموفق بود."));
        Instant now = Instant.now();
        String token = Jwts.builder().subject(user.getId().toString()).issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(LIFETIME_SECONDS))).signWith(jwtKey, Jwts.SIG.HS256).compact();
        return new LoginResponse(token, LoginResponse.TokenType.Bearer, LIFETIME_SECONDS, principal(user));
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
