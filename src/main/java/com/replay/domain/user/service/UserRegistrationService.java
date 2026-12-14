package com.replay.domain.user.service;

import com.replay.domain.user.dto.GoogleRegistrationAuthorization;
import com.replay.domain.user.dto.GoogleRegistrationRequest;
import com.replay.domain.user.dto.UserRegistrationRequest;
import com.replay.domain.user.entity.SocialProvider;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserRole;
import com.replay.domain.user.entity.UserSocialAccount;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserSocialAccountRepository;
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
public class UserRegistrationService {

    private final UserRepository userRepository;
    private final UserSocialAccountRepository userSocialAccountRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void register(UserRegistrationRequest request) {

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

        User user = createUser(
                username,
                null,
                nickname
        );

        try {
            userSocialAccountRepository.saveAndFlush(
                    new UserSocialAccount(
                            user,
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

        return user.getUsername();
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

        if (userRepository.existsByUsername(username)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.username.duplicate"
            );
        }
    }

    private User createUser(
            String username,
            String password,
            String nickname
    ) {

        User user = new User(
                username,
                password != null ? passwordEncoder.encode(password) : null,
                nickname,
                UserRole.USER
        );

        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.conflict"
            );
        }
    }

}
