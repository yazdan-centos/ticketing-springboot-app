package org.mapnaom.ticketingspringbootapp.config;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.SecretKey;
import org.mapnaom.ticketingspringbootapp.dto.auth.AuthUser;
import org.mapnaom.ticketingspringbootapp.service.AuthService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/** Single JWT entry point shared by HTTP resource-server calls and STOMP CONNECT frames. */
@Component
public class JwtAuthenticator {
    private final AuthService auth;
    private final JwtParser parser;

    public JwtAuthenticator(AuthService auth, SecretKey key) {
        this.auth = auth;
        this.parser = Jwts.parser().verifyWith(key).sig().clear().add(Jwts.SIG.HS256).and().build();
    }

    public Authentication authenticateBearer(String token) {
        long id;
        try {
            var claims = parser.parseSignedClaims(token).getPayload();
            if (claims.getExpiration() == null) throw new InvalidBearerTokenException("Missing expiration");
            id = Long.parseLong(claims.getSubject());
        } catch (JwtException | IllegalArgumentException ex) {
            throw new InvalidBearerTokenException("Invalid access token", ex);
        }
        AuthUser caller = auth.resolvePrincipal(id);
        var authorities = new ArrayList<SimpleGrantedAuthority>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + caller.role().name()));
        caller.permissions().forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.authority())));
        return UsernamePasswordAuthenticationToken.authenticated(caller, null, authorities);
    }

    /** WebSocket principal name is the user ID so private user destinations are resolved server-side. */
    public Authentication authenticateWebSocket(String token) {
        Authentication verified = authenticateBearer(token);
        AuthUser caller = (AuthUser) verified.getPrincipal();
        return UsernamePasswordAuthenticationToken.authenticated(
                new WebSocketPrincipal(caller), null, verified.getAuthorities());
    }

    public static List<String> principalNames(AuthUser user) {
        return List.of(Long.toString(user.id()));
    }
}
