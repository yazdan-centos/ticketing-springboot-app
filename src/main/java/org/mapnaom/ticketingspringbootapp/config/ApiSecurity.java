package org.mapnaom.ticketingspringbootapp.config;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import java.util.ArrayList;
import java.util.List;
import org.mapnaom.ticketingspringbootapp.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.web.cors.*;
import static org.springframework.http.HttpMethod.*;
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
    DaoAuthenticationProvider databaseProvider(UserRepository users, PasswordEncoder passwords) {
        var provider = new DaoAuthenticationProvider(username -> {
            var account = users.findByUsernameIgnoreCase(username)
                    .orElseThrow(() -> new UsernameNotFoundException("Unknown username"));
            return User.withUsername(account.getUsername()).password(account.getPassword())
                    .roles(account.getRole().name()).disabled(!account.isActive()).build();
        });
        provider.setPasswordEncoder(passwords);
        return provider;
    }

    @Bean
    AuthenticationManager loginManager(DaoAuthenticationProvider databaseProvider) {
        return new ProviderManager(databaseProvider);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${ticketing.cors.allowed-origins:}") List<String> origins) {
        var config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }

    @Bean
    SecurityFilterChain apiFilterChain(HttpSecurity http, AuthService auth, ObjectMapper json,
                                      CorsConfigurationSource corsConfigurationSource, SecretKey key) throws Exception {
        JwtParser parser = Jwts
                .parser()
                .verifyWith(key)
                .sig()
                .clear()
                .add(Jwts.SIG.HS256)
                .and().build();
        AuthenticationManager bearerManager = authentication -> {
            String token = ((BearerTokenAuthenticationToken) authentication).getToken();
            long id;
            try {
                var claims = parser.parseSignedClaims(token).getPayload();
                if (claims.getExpiration() == null) throw new InvalidBearerTokenException("Missing expiration");
                id = Long.parseLong(claims.getSubject());
            } catch (JwtException | IllegalArgumentException ex) {
                throw new InvalidBearerTokenException("Invalid access token", ex);
            }
            var caller = auth.resolvePrincipal(id);
            var authorities = new ArrayList<SimpleGrantedAuthority>();
            authorities.add(new SimpleGrantedAuthority("ROLE_" + caller.role().name()));
            caller.permissions().forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.authority())));
            return UsernamePasswordAuthenticationToken.authenticated(caller, null, authorities);
        };
        return http.securityMatcher("/api/**")
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(routes -> routes
                        .requestMatchers(POST, "/api/auth/login").permitAll()
                        .requestMatchers(GET, "/api/dashboard/stats").hasAuthority("dashboard.view")
                        .requestMatchers(GET, "/api/dashboard/expert-workloads").hasAnyRole("MANAGER", "ADMIN")
                        .requestMatchers(GET, "/api/permissions/**").hasAuthority("permissions.view")
                        .requestMatchers(PUT, "/api/permissions/**").hasAuthority("permissions.edit")
                        .requestMatchers(GET, "/api/categories").hasAnyAuthority("categories.view", "tickets.create")
                        .requestMatchers(GET, "/api/categories/*").hasAuthority("categories.view")
                        .requestMatchers(POST, "/api/categories").hasAuthority("categories.create")
                        .requestMatchers(PUT, "/api/categories/*").hasAuthority("categories.edit")
                        .requestMatchers(DELETE, "/api/categories/*").hasAuthority("categories.delete")
                        .requestMatchers(GET, "/api/contracts").hasAnyAuthority("contracts.view", "tickets.create")
                        .requestMatchers(GET, "/api/contracts/*").hasAuthority("contracts.view")
                        .requestMatchers(POST, "/api/contracts").hasAuthority("contracts.create")
                        .requestMatchers(PUT, "/api/contracts/*").hasAuthority("contracts.edit")
                        .requestMatchers(DELETE, "/api/contracts/*").hasAuthority("contracts.delete")
                        .requestMatchers(GET, "/api/customers").hasAuthority("customers.view")
                        .requestMatchers(GET, "/api/customers/*").authenticated()
                        .requestMatchers(POST, "/api/customers").hasAuthority("customers.create")
                        .requestMatchers(PUT, "/api/customers/*").hasAuthority("customers.edit")
                        .requestMatchers(DELETE, "/api/customers/*").hasAuthority("customers.delete")
                        .requestMatchers(GET, "/api/users").hasAnyAuthority("users.view", "tickets.assign")
                        .requestMatchers(GET, "/api/users/*").hasAuthority("users.view")
                        .requestMatchers(POST, "/api/users").hasAuthority("users.create")
                        .requestMatchers(PUT, "/api/users/*").hasAuthority("users.edit")
                        .requestMatchers(DELETE, "/api/users/*").hasAuthority("users.delete")
                        .requestMatchers(GET, "/api/tickets/**").hasAuthority("tickets.view")
                        .requestMatchers(POST, "/api/tickets").hasAuthority("tickets.create")
                        .requestMatchers(PUT, "/api/tickets/*").hasAuthority("tickets.edit")
                        .requestMatchers(DELETE, "/api/tickets/*").hasAuthority("tickets.delete")
                        .requestMatchers(POST, "/api/tickets/*/comments").hasAuthority("tickets.comment")
                        .requestMatchers(POST, "/api/tickets/*/assign").hasAuthority("tickets.assign")
                        .requestMatchers(POST, "/api/tickets/*/status").hasAuthority("tickets.changeStatus")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.authenticationManagerResolver(request -> bearerManager)
                        .authenticationEntryPoint((req, res, ex) -> failure(json, req, res, HttpStatus.UNAUTHORIZED)))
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
