package com.replay.domain.user.service;

import com.replay.domain.user.dto.GoogleAccountStatusResponse;
import com.replay.domain.user.dto.GoogleLinkAuthorization;
import com.replay.domain.user.entity.SocialProvider;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserSocialAccount;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserSocialAccountRepository;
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
public class UserSocialAccountService {

    private static final Duration LINK_VALIDITY =
            Duration.ofMinutes(5);

    private final UserRepository userRepository;

    private final UserSocialAccountRepository
            userSocialAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final PersistentTokenRepository persistentTokenRepository;

    @Transactional(readOnly = true)
    public GoogleLinkAuthorization prepareGoogleLink(
            String username,
            String currentPassword
    ) {

        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (!user.hasPassword()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.notSet"
            );
        }

        if (!passwordEncoder.matches(
                currentPassword,
                user.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        validateNotLinked(user.getId());

        return new GoogleLinkAuthorization(
                user.getId(),
                user.getUpdatedAt(),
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

        User user = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (!user.getId().equals(authorization.userId())
                || !Objects.equals(
                user.getUpdatedAt(),
                authorization.userUpdatedAt()
        )) {

            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "error.account.google.invalidAuthorization"
            );
        }

        validateNotLinked(user.getId());

        if (subject == null
                || subject.isBlank()
                || subject.length() > 255) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.google.invalidSubject"
            );
        }

        if (userSocialAccountRepository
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

            userSocialAccountRepository.saveAndFlush(
                    new UserSocialAccount(
                            user,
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

    private void validateNotLinked(Long userId) {

        if (userSocialAccountRepository
                .findByUser_IdAndProvider(
                        userId,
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

        return userSocialAccountRepository
                .findByProviderAndProviderSubject(
                        SocialProvider.GOOGLE,
                        subject
                )
                .map(UserSocialAccount::getUser)
                .map(User::getUsername);
    }


    @Transactional(readOnly = true)
    public GoogleAccountStatusResponse getGoogleAccountStatus(
            String username
    ) {

        User user = userRepository
                .findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        return userSocialAccountRepository
                .findByUser_IdAndProvider(
                        user.getId(),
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

        User user = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (!user.hasPassword()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.notSet"
            );
        }

        if (!passwordEncoder.matches(
                currentPassword,
                user.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        UserSocialAccount account =
                userSocialAccountRepository
                        .findByUser_IdAndProvider(
                                user.getId(),
                                SocialProvider.GOOGLE
                        )
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.CONFLICT,
                                "error.account.google.notLinked"
                        ));

        userSocialAccountRepository.delete(account);

        persistentTokenRepository.removeUserTokens(
                user.getUsername()
        );
    }



}