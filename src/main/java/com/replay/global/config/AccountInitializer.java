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
public class AccountInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // Admin
    @Value("${replay.admin.username:}")
    private String adminUsername;

    @Value("${replay.admin.password:}")
    private String adminPassword;

    @Value("${replay.admin.nickname:Admin}")
    private String adminNickname;

    // User
    @Value("${replay.user.username:}")
    private String userUsername;

    @Value("${replay.user.password:}")
    private String userPassword;

    @Value("${replay.user.nickname:Player}")
    private String userNickname;

    // Coach
    @Value("${replay.coach.username:}")
    private String coachUsername;

    @Value("${replay.coach.password:}")
    private String coachPassword;

    @Value("${replay.coach.nickname:Coach}")
    private String coachNickname;

    @Override
    public void run(ApplicationArguments args) {

        createAccount(
                adminUsername,
                adminPassword,
                adminNickname,
                UserRole.ADMIN
        );

        createAccount(
                userUsername,
                userPassword,
                userNickname,
                UserRole.USER
        );

        createAccount(
                coachUsername,
                coachPassword,
                coachNickname,
                UserRole.COACH
        );
    }

    private void createAccount(
            String username,
            String password,
            String nickname,
            UserRole role
    ) {

        if (username.isBlank() || password.isBlank()) {
            return;
        }

        if (userRepository.existsByUsername(username)) {
            return;
        }

        User user = new User(
                username,
                passwordEncoder.encode(password),
                nickname,
                role
        );

        userRepository.save(user);
    }
}