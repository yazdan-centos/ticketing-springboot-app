package org.mapnaom.ticketingspringbootapp.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.SecurityFilterChain;
import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.mapnaom.ticketingspringbootapp.dto.common.ApiError;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
public class ApiSecurity {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey jwtKey(@Value("${ticketing.jwt-secret:}") String configured) {
        byte[] key;
        if (configured.isBlank()) {
            key = new byte[32];
            new SecureRandom().nextBytes(key);
        } else {
            key = Base64.getDecoder().decode(configured);
            if (key.length < 32) throw new IllegalArgumentException("ticketing.jwt-secret requires at least 256 bits");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey key) {
        return NimbusJwtDecoder.withSecretKey(key).build();
    }

    @Bean
    SecurityFilterChain apiFilterChain(HttpSecurity http, AuthService auth, ObjectMapper json) throws Exception {
        return http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(routes -> routes.requestMatchers(org.springframework.http.HttpMethod.POST,
                        "/api/auth/login").permitAll().anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(token -> {
                    long id;
                    try {
                        id = Long.parseLong(token.getSubject());
                    } catch (NumberFormatException ex) {
                        throw new InvalidBearerTokenException("Invalid subject");
                    }
                    var caller = auth.resolvePrincipal(id);
                    var authorities = caller.permissions().stream().map(key -> new SimpleGrantedAuthority(key.authority())).toList();
                    return UsernamePasswordAuthenticationToken.authenticated(caller, null, authorities);
                })).authenticationEntryPoint((req, res, ex) -> failure(json, req, res, HttpStatus.UNAUTHORIZED)))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) ->
                        failure(json, req, res, HttpStatus.UNAUTHORIZED)).accessDeniedHandler((req, res, ex) ->
                        failure(json, req, res, HttpStatus.FORBIDDEN)))
                .build();
    }

    private void failure(ObjectMapper json, HttpServletRequest request, HttpServletResponse response,
                         HttpStatus status) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        String path = request.getRequestURI().substring(request.getContextPath().length() + 4);
        String message = status == HttpStatus.UNAUTHORIZED ? "احراز هویت ناموفق بود." : "شما مجاز به انجام این عملیات نیستید.";
        json.writeValue(response.getOutputStream(), new ApiError(Instant.now(), status.value(), status.getReasonPhrase(),
                message, path, null));
    }
}
