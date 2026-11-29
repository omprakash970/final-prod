package com.cravedash.authservice.service;

import com.cravedash.authservice.dto.AuthResponse;
import com.cravedash.authservice.dto.LoginRequest;
import com.cravedash.authservice.dto.RegisterRequest;
import com.cravedash.authservice.entity.Role;
import com.cravedash.authservice.entity.User;
import com.cravedash.authservice.exception.ApiException;
import com.cravedash.authservice.repository.UserRepository;
import com.cravedash.authservice.security.CurrentUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Public self-registration is limited to CUSTOMER accounts.
     * ADMIN and RESTAURANT_OWNER accounts can only be created by an authenticated ADMIN.
     */
    @Transactional
    public User register(RegisterRequest request, CurrentUser actor) {

        Role role = request.role();

        if (role != Role.CUSTOMER) {
            if (actor.isAnonymous()) {
                throw ApiException.unauthorized(
                        "Authentication required to create " + role + " accounts");
            }
            if (!actor.isAdmin()) {
                throw ApiException.forbidden(
                        "Only an ADMIN can create " + role + " accounts");
            }
        }

        if (role == Role.RESTAURANT_OWNER && request.restaurantId() == null) {
            throw ApiException.badRequest(
                    "restaurantId is required for RESTAURANT_OWNER accounts");
        }

        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByUsername(username)) {
            throw ApiException.conflict("Username already exists");
        }

        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email already exists");
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .role(role)
                .restaurantId(role == Role.RESTAURANT_OWNER ? request.restaurantId() : null)
                .build();

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        // Same message for unknown user and wrong password (no user enumeration)
        User user = userRepository
                .findByUsername(request.username().trim())
                .orElseThrow(() -> ApiException.unauthorized("Invalid username or password"));

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw ApiException.unauthorized("Invalid username or password");
        }

        return new AuthResponse(
                jwtService.generateToken(user),
                "Bearer",
                user.getUsername(),
                user.getRole().name(),
                user.getId(),
                user.getRestaurantId(),
                jwtService.getExpirationSeconds()
        );
    }
}
