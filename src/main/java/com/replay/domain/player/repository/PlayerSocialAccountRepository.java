package com.replay.domain.player.repository;

import com.replay.domain.player.entity.SocialProvider;
import com.replay.domain.player.entity.PlayerSocialAccount;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlayerSocialAccountRepository
        extends JpaRepository<PlayerSocialAccount, Long> {

    @EntityGraph(attributePaths = "player")
    Optional<PlayerSocialAccount> findByProviderAndProviderSubject(
            SocialProvider provider,
            String providerSubject
    );

    Optional<PlayerSocialAccount> findByPlayer_IdAndProvider(
            Long playerId,
            SocialProvider provider
    );
}