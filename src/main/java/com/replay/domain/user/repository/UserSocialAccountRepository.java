package com.replay.domain.user.repository;

import com.replay.domain.user.entity.SocialProvider;
import com.replay.domain.user.entity.UserSocialAccount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserSocialAccountRepository
        extends JpaRepository<UserSocialAccount, Long> {

    @EntityGraph(attributePaths = "user")
    Optional<UserSocialAccount> findByProviderAndProviderSubject(
            SocialProvider provider,
            String providerSubject
    );

    Optional<UserSocialAccount> findByUser_IdAndProvider(
            Long userId,
            SocialProvider provider
    );
}