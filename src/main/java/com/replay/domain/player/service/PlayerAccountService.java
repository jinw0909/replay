package com.replay.domain.player.service;

import com.replay.domain.player.dto.PlayerPasswordUpdateRequest;
import com.replay.domain.player.dto.PlayerPasswordSetupRequest;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.SocialProvider;
import com.replay.domain.player.dto.GooglePasswordSetupAuthorization;
import com.replay.domain.player.repository.PlayerSocialAccountRepository;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class PlayerAccountService {

    private static final Duration PASSWORD_SETUP_VALIDITY =
            Duration.ofMinutes(5);

    private final PlayerRepository playerRepository;

    private final PlayerSocialAccountRepository playerSocialAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final PersistentTokenRepository persistentTokenRepository;

    @Transactional(readOnly = true)
    public boolean hasPassword(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ))
                .hasPassword();
    }

    @Transactional(readOnly = true)
    public GooglePasswordSetupAuthorization preparePasswordSetup(
            String username
    ) {

        Player player = findPasswordSetupUser(username);

        if (playerSocialAccountRepository
                .findByPlayer_IdAndProvider(
                        player.getId(),
                        SocialProvider.GOOGLE
                ).isEmpty()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.notLinked"
            );
        }

        return new GooglePasswordSetupAuthorization(
                player.getId(),
                player.getUpdatedAt(),
                Instant.now().plus(PASSWORD_SETUP_VALIDITY)
        );
    }

    @Transactional(readOnly = true)
    public GooglePasswordSetupAuthorization verifyPasswordSetup(
            String username,
            GooglePasswordSetupAuthorization authorization,
            String subject
    ) {

        if (authorization == null || authorization.isExpired()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.setup.expired"
            );
        }

        Player player = findPasswordSetupUser(username);

        if (!player.getId().equals(authorization.playerId())
                || !Objects.equals(
                        player.getUpdatedAt(),
                        authorization.userUpdatedAt()
                )) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "error.account.google.invalidAuthorization"
            );
        }

        var account = playerSocialAccountRepository
                .findByPlayer_IdAndProvider(
                        player.getId(),
                        SocialProvider.GOOGLE
                )
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "error.account.google.notLinked"
                ));

        if (!Objects.equals(
                account.getProviderSubject(),
                subject
        )) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "error.account.password.setup.googleMismatch"
            );
        }

        return new GooglePasswordSetupAuthorization(
                player.getId(),
                player.getUpdatedAt(),
                Instant.now().plus(PASSWORD_SETUP_VALIDITY)
        );
    }

    private Player findPasswordSetupUser(String username) {

        Player player = playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (player.hasPassword()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.password.setup.alreadySet"
            );
        }

        return player;
    }

    @Transactional
    public void setupPassword(
            String username,
            GooglePasswordSetupAuthorization authorization,
            PlayerPasswordSetupRequest request
    ) {

        Player player = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (authorization == null || authorization.isExpired()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.setup.expired"
            );
        }

        if (!player.getId().equals(authorization.playerId())
                || !Objects.equals(
                        player.getUpdatedAt(),
                        authorization.userUpdatedAt()
                )) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "error.account.google.invalidAuthorization"
            );
        }

        if (player.hasPassword()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.password.setup.alreadySet"
            );
        }

        if (playerSocialAccountRepository
                .findByPlayer_IdAndProvider(
                        player.getId(),
                        SocialProvider.GOOGLE
                ).isEmpty()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.notLinked"
            );
        }

        String newPassword = request.newPassword();

        PasswordPolicy.validate(
                newPassword,
                request.confirmPassword()
        );

        updatePassword(player, newPassword);
    }

    @Transactional
    public void changePassword(
            String username,
            PlayerPasswordUpdateRequest request
    ) {

        Player player = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (!player.hasPassword()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.notSet"
            );
        }

        if (!passwordEncoder.matches(
                request.currentPassword(),
                player.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        String newPassword = request.newPassword();

        PasswordPolicy.validate(
                newPassword,
                request.confirmPassword()
        );

        if (passwordEncoder.matches(
                newPassword,
                player.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.same"
            );
        }

        updatePassword(player, newPassword);
    }

    private void updatePassword(
            Player player,
            String newPassword
    ) {

        player.changePassword(
                passwordEncoder.encode(newPassword)
        );

        persistentTokenRepository.removeUserTokens(
                player.getUsername()
        );
    }

}