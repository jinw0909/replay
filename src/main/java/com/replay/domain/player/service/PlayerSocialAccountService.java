package com.replay.domain.player.service;

import com.replay.domain.player.dto.GoogleAccountStatusResponse;
import com.replay.domain.player.dto.GoogleLinkAuthorization;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.SocialProvider;
import com.replay.domain.player.entity.PlayerSocialAccount;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerSocialAccountRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PlayerSocialAccountService {

    private static final Duration LINK_VALIDITY =
            Duration.ofMinutes(5);

    private final PlayerRepository playerRepository;

    private final PlayerSocialAccountRepository
            playerSocialAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final PersistentTokenRepository persistentTokenRepository;

    @Transactional(readOnly = true)
    public GoogleLinkAuthorization prepareGoogleLink(
            String username,
            String currentPassword
    ) {

        Player player = playerRepository.findByUsername(username)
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
                currentPassword,
                player.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        validateNotLinked(player.getId());

        return new GoogleLinkAuthorization(
                player.getId(),
                player.getUpdatedAt(),
                Instant.now().plus(LINK_VALIDITY)
        );
    }

    @Transactional
    public void linkGoogle(
            String username,
            GoogleLinkAuthorization authorization,
            String subject,
            String email
    ) {

        if (authorization == null
                || !authorization.expiresAt()
                .isAfter(Instant.now())) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.google.expired"
            );
        }

        Player player = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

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

        validateNotLinked(player.getId());

        if (subject == null
                || subject.isBlank()
                || subject.length() > 255) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.google.invalidSubject"
            );
        }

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

        try {

            playerSocialAccountRepository.saveAndFlush(
                    new PlayerSocialAccount(
                            player,
                            SocialProvider.GOOGLE,
                            subject,
                            email
                    )
            );

        } catch (DataIntegrityViolationException exception) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.conflict"
            );
        }
    }

    private void validateNotLinked(Long playerId) {

        if (playerSocialAccountRepository
                .findByPlayer_IdAndProvider(
                        playerId,
                        SocialProvider.GOOGLE
                )
                .isPresent()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.alreadyLinked"
            );
        }
    }

    @Transactional(readOnly = true)
    public Optional<String> findGoogleUsername(String subject) {

        return playerSocialAccountRepository
                .findByProviderAndProviderSubject(
                        SocialProvider.GOOGLE,
                        subject
                )
                .map(PlayerSocialAccount::getPlayer)
                .map(Player::getUsername);
    }


    @Transactional(readOnly = true)
    public GoogleAccountStatusResponse getGoogleAccountStatus(
            String username
    ) {

        Player player = playerRepository
                .findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        return playerSocialAccountRepository
                .findByPlayer_IdAndProvider(
                        player.getId(),
                        SocialProvider.GOOGLE
                )
                .map(account ->
                        new GoogleAccountStatusResponse(
                                true,
                                account.getEmail()
                        )
                )
                .orElseGet(() ->
                        new GoogleAccountStatusResponse(
                                false,
                                null
                        )
                );
    }

    @Transactional
    public void unlinkGoogle(
            String username,
            String currentPassword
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
                currentPassword,
                player.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        PlayerSocialAccount account =
                playerSocialAccountRepository
                        .findByPlayer_IdAndProvider(
                                player.getId(),
                                SocialProvider.GOOGLE
                        )
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.CONFLICT,
                                "error.account.google.notLinked"
                        ));

        playerSocialAccountRepository.delete(account);

        persistentTokenRepository.removeUserTokens(
                player.getUsername()
        );
    }



}