package com.replay.global.config;

import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserRole;
import com.replay.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${replay.admin.username:}")
    private String username;

    @Value("${replay.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {

        if (username.isBlank() || password.isBlank()) {
            return;
        }

        if (userRepository.existsByUsername(username)) {
            return;
        }

        User admin = new User(
                username,
                passwordEncoder.encode(password),
                "Admin",
                UserRole.ADMIN
        );

        userRepository.save(admin);
    }
}
