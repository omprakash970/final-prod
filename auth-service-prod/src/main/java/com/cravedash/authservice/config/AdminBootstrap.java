package com.cravedash.authservice.config;

import com.cravedash.authservice.entity.Role;
import com.cravedash.authservice.entity.User;
import com.cravedash.authservice.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Creates the very first ADMIN from BOOTSTRAP_ADMIN_* environment variables when no ADMIN exists.
 * Without this there is no way to create the first ADMIN, because only an ADMIN may create
 * ADMIN / RESTAURANT_OWNER accounts.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String email;
    private final String password;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${bootstrap.admin.username:}") String username,
            @Value("${bootstrap.admin.email:}") String email,
            @Value("${bootstrap.admin.password:}") String password) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.username = username;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {

        if (username.isBlank() || email.isBlank() || password.isBlank()) {
            return;
        }

        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }

        if (password.length() < 8) {
            log.warn("Bootstrap admin NOT created: BOOTSTRAP_ADMIN_PASSWORD must be at least 8 characters");
            return;
        }

        if (userRepository.existsByUsername(username.trim())
                || userRepository.existsByEmail(email.trim().toLowerCase(Locale.ROOT))) {
            log.warn("Bootstrap admin NOT created: username or email already in use by a non-admin account");
            return;
        }

        userRepository.save(User.builder()
                .username(username.trim())
                .email(email.trim().toLowerCase(Locale.ROOT))
                .password(passwordEncoder.encode(password))
                .role(Role.ADMIN)
                .build());

        log.info("Bootstrap ADMIN account '{}' created", username.trim());
    }
}
