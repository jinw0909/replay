package com.replay.domain.user.service;

import com.replay.domain.user.dto.UserPasswordUpdateRequest;
import com.replay.domain.user.dto.UserPasswordSetupRequest;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.SocialProvider;
import com.replay.domain.user.dto.GooglePasswordSetupAuthorization;
import com.replay.domain.user.repository.UserSocialAccountRepository;
import com.replay.domain.user.repository.UserRepository;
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
public class UserAccountService {

    private static final Duration PASSWORD_SETUP_VALIDITY =
            Duration.ofMinutes(5);

    private final UserRepository userRepository;

    private final UserSocialAccountRepository userSocialAccountRepository;

    private final PasswordEncoder passwordEncoder;

    private final PersistentTokenRepository persistentTokenRepository;

    @Transactional(readOnly = true)
    public boolean hasPassword(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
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

        User user = findPasswordSetupUser(username);

        if (userSocialAccountRepository
                .findByUser_IdAndProvider(
                        user.getId(),
                        SocialProvider.GOOGLE
                ).isEmpty()) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.google.notLinked"
            );
        }

        return new GooglePasswordSetupAuthorization(
                user.getId(),
                user.getUpdatedAt(),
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

        User user = findPasswordSetupUser(username);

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

        var account = userSocialAccountRepository
                .findByUser_IdAndProvider(
                        user.getId(),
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
                user.getId(),
                user.getUpdatedAt(),
                Instant.now().plus(PASSWORD_SETUP_VALIDITY)
        );
    }

    private User findPasswordSetupUser(String username) {

        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (user.hasPassword()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.password.setup.alreadySet"
            );
        }

        return user;
    }

    @Transactional
    public void setupPassword(
            String username,
            GooglePasswordSetupAuthorization authorization,
            UserPasswordSetupRequest request
    ) {

        User user = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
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

        if (user.hasPassword()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.account.password.setup.alreadySet"
            );
        }

        if (userSocialAccountRepository
                .findByUser_IdAndProvider(
                        user.getId(),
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

        updatePassword(user, newPassword);
    }

    @Transactional
    public void changePassword(
            String username,
            UserPasswordUpdateRequest request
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
                request.currentPassword(),
                user.getPassword()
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
                user.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.same"
            );
        }

        updatePassword(user, newPassword);
    }

    private void updatePassword(
            User user,
            String newPassword
    ) {

        user.changePassword(
                passwordEncoder.encode(newPassword)
        );

        persistentTokenRepository.removeUserTokens(
                user.getUsername()
        );
    }

}