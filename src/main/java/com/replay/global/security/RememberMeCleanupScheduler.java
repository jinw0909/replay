package com.replay.global.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Slf4j
@Component
public class RememberMeCleanupScheduler {

    private final JdbcPersistentTokenRepository tokenRepository;

    private final int tokenValiditySeconds;

    public RememberMeCleanupScheduler(
            JdbcPersistentTokenRepository tokenRepository,

            @Value("${replay.security.remember-me-validity-seconds}")
            int tokenValiditySeconds
    ) {

        this.tokenRepository = tokenRepository;
        this.tokenValiditySeconds = tokenValiditySeconds;
    }

    @Scheduled(
            cron = "${replay.security.remember-me-cleanup-cron}",
            zone = "Asia/Seoul"
    )
    public void cleanupExpiredTokens() {

        Instant cutoff = Instant.now()
                .minusSeconds(tokenValiditySeconds);

        int deleted = tokenRepository.deleteExpiredTokens(cutoff);

        log.info(
                "Expired remember-me tokens deleted: {}",
                deleted
        );
    }
}