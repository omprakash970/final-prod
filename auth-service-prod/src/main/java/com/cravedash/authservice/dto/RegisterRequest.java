package com.cravedash.authservice.dto;

import com.cravedash.authservice.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank
        @Size(min = 3, max = 50)
        String username,

        @NotBlank
        @Email
        @Size(max = 254)
        String email,

        // BCrypt only uses the first 72 bytes, so cap the length
        @NotBlank
        @Size(min = 8, max = 72, message = "size must be between 8 and 72")
        String password,

        @NotNull
        Role role,

        Long restaurantId

) {}
