package com.replay.domain.player.service;

import com.replay.domain.player.dto.GoogleRegistrationAuthorization;
import com.replay.domain.player.dto.GoogleRegistrationRequest;
import com.replay.domain.player.dto.PlayerRegistrationRequest;
import com.replay.domain.player.entity.*;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerSocialAccountRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PlayerRegistrationService {

    private final PlayerRepository playerRepository;
    private final PlayerSocialAccountRepository playerSocialAccountRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void register(PlayerRegistrationRequest request) {

        String username = normalizeUsername(request.username());
        String nickname = request.nickname().trim();
        String password = request.password();

        validateUsername(username);
        PasswordPolicy.validate(
                password,
                request.confirmPassword()
        );
        validateNickname(nickname);
        validateUsernameAvailable(username);

        createUser(username, password, nickname);
    }

    @Transactional
    public String registerGoogle(
            GoogleRegistrationRequest request,
            GoogleRegistrationAuthorization authorization
    ) {

        if (authorization == null || authorization.isExpired()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "error.registration.google.expired"
            );
        }

        String subject = authorization.subject();

        if (subject == null
                || subject.isBlank()
                || subject.length() > 255) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.google.invalidSubject"
            );
        }

        String username = normalizeUsername(request.username());
        String nickname = request.nickname().trim();

        validateUsername(username);
        validateNickname(nickname);
        validateUsernameAvailable(username);

        if (playerSocialAccountRepository
                .findByProviderAndProviderSubject(
                        SocialProvider.GOOGLE,
                        subject
                )
                .isPresent()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.alreadyUsed"
            );
        }

        Player player = createUser(
                username,
                null,
                nickname
        );

        try {
            playerSocialAccountRepository.saveAndFlush(
                    new PlayerSocialAccount(
                            player,
                            SocialProvider.GOOGLE,
                            subject,
                            authorization.email()
                    )
            );
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.conflict"
            );
        }

        return player.getUsername();
    }

    private String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private void validateUsername(String username) {

        if (!username.matches("[a-z0-9_]{4,30}")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.registration.username.invalid"
            );
        }
    }

    private void validateNickname(String nickname) {

        if (nickname.length() < 2 || nickname.length() > 20) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.registration.nickname.invalid"
            );
        }
    }

    private void validateUsernameAvailable(String username) {

        if (playerRepository.existsByUsername(username)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.username.duplicate"
            );
        }
    }

    private Player createUser(
            String username,
            String password,
            String nickname
    ) {

        Player player = new Player(
                username,
                password != null ? passwordEncoder.encode(password) : null,
                nickname,
                PlayerRole.USER
        );

        try {
            return playerRepository.saveAndFlush(player);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.conflict"
            );
        }
    }

}
