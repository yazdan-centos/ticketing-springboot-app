package org.mapnaom.ticketingspringbootapp.dto;



public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        AuthUser user) {}
