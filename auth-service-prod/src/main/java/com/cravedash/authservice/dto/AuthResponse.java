package com.cravedash.authservice.dto;

public record AuthResponse(

        String token,
        String type,
        String username,
        String role,
        Long userId,
        Long restaurantId,
        long expiresInSeconds

) {}
