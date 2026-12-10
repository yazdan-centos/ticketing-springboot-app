package org.mapnaom.ticketingspringbootapp.dto.auth;

public record LoginResponse(
    String accessToken,
    TokenType tokenType,
    long expiresIn,
    AuthUser user
) {
    public enum TokenType { Bearer }
}
