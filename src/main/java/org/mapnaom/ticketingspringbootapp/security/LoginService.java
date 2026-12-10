package org.mapnaom.ticketingspringbootapp.security;

import java.time.Instant;
import org.mapnaom.ticketingspringbootapp.dto.*;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LoginService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordEncoder passwords, JwtEncoder encoder) {
        this.users = users;
        this.passwords = passwords;
        this.encoder = encoder;
        this.dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }

    public LoginResponse login(LoginRequest request) {
        var user = users.findByUsername(request.username()).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !passwords.matches(request.password(), hash) || user == null || !user.isActive()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(SecurityConfig.ISSUER).subject(user.getId().toString())
                .issuedAt(now).expiresAt(now.plusSeconds(1800)).claim("ver", user.getVersion()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", 1800, Access.principal(user));
    }
}
