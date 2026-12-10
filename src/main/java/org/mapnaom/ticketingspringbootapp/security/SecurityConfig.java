package org.mapnaom.ticketingspringbootapp.security;

import java.security.Principal;
import java.util.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.mapnaom.ticketingspringbootapp.web.ApiError;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableJpaAuditing
@EnableMethodSecurity
public class SecurityConfig {
    static final String ISSUER = "ticketing-api";

    @Bean
    SecretKey jwtKey(@Value("${ticketing.jwt-secret}") String encoded) {
        byte[] key = Base64.getDecoder().decode(encoded);
        if (key.length < 32) throw new IllegalArgumentException("JWT signing key requires at least 32 bytes");
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        return decoder;
    }

    @Bean
    PasswordEncoder passwords() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    AuditorAware<String> auditor() {
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .map(Principal::getName);
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http, UserRepository users, ObjectMapper json,
                            @Value("${ticketing.frontend-origin:http://localhost:5173}") String origin) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(origin));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        return http.csrf(AbstractHttpConfigurer::disable).cors(c -> c.configurationSource(request -> cors))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers("/api/**").authenticated().anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwt -> authenticate(jwt, users))).authenticationEntryPoint((req, res, ex) -> ApiError.write(json, req, res, HttpStatus.UNAUTHORIZED)))
                .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) ->
                        ApiError.write(json, req, res, HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((req, res, ex) -> ApiError.write(json, req, res, HttpStatus.FORBIDDEN)))
                .build();
    }

    private UsernamePasswordAuthenticationToken authenticate(Jwt jwt, UserRepository users) {
        long userId;
        try {
            userId = Long.parseLong(Objects.requireNonNull(jwt.getSubject()));
        } catch (NumberFormatException ex) {
            throw new InvalidBearerTokenException("Invalid token subject");
        }
        if (!(jwt.getClaim("ver") instanceof Number version) || jwt.getExpiresAt() == null) {
            throw new InvalidBearerTokenException("Incomplete token");
        }
        var user = users.findById(userId)
                .filter(account -> account.isActive() && account.getVersion() == version.longValue())
                .orElseThrow(() -> new InvalidBearerTokenException("Account has changed"));
        var principal = Access.principal(user);
        var authorities = principal.permissions().stream().map(SimpleGrantedAuthority::new).toList();
        return new UsernamePasswordAuthenticationToken(principal, null, authorities) {
            @Override
            public String getName() {
                return principal.username();
            }
        };
    }
}
