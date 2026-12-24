package com.replay.global.config;

import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.PlayerRole;
import com.replay.domain.player.repository.PlayerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountInitializer implements ApplicationRunner {

    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;

    // Admin
    @Value("${replay.admin.username:}")
    private String adminUsername;

    @Value("${replay.admin.password:}")
    private String adminPassword;

    @Value("${replay.admin.nickname:Admin}")
    private String adminNickname;

    // User
    @Value("${replay.player.username:}")
    private String userUsername;

    @Value("${replay.player.password:}")
    private String userPassword;

    @Value("${replay.player.nickname:Player}")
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
                PlayerRole.ADMIN
        );

        createAccount(
                userUsername,
                userPassword,
                userNickname,
                PlayerRole.USER
        );

        createAccount(
                coachUsername,
                coachPassword,
                coachNickname,
                PlayerRole.USER
        );
    }

    private void createAccount(
            String username,
            String password,
            String nickname,
            PlayerRole role
    ) {

        if (username.isBlank() || password.isBlank()) {
            return;
        }

        if (playerRepository.existsByUsername(username)) {
            return;
        }

        Player player = new Player(
                username,
                passwordEncoder.encode(password),
                nickname,
                role
        );

        playerRepository.save(player);
    }
}