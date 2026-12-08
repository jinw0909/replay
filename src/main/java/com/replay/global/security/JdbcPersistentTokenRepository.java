package com.replay.global.security;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.web.authentication.rememberme.PersistentRememberMeToken;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Date;

@RequiredArgsConstructor
public class JdbcPersistentTokenRepository
        implements PersistentTokenRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void createNewToken(
            PersistentRememberMeToken token
    ) {

        jdbcTemplate.update("""
                INSERT INTO persistent_logins
                    (username, series, token, last_used)
                VALUES (?, ?, ?, ?)
                """,
                token.getUsername(),
                token.getSeries(),
                token.getTokenValue(),
                new Timestamp(token.getDate().getTime())
        );
    }

    @Override
    public void updateToken(
            String series,
            String tokenValue,
            Date lastUsed
    ) {

        int updated = jdbcTemplate.update("""
                UPDATE persistent_logins
                SET token = ?, last_used = ?
                WHERE series = ?
                """,
                tokenValue,
                new Timestamp(lastUsed.getTime()),
                series
        );

        if (updated != 1) {
            throw new DataRetrievalFailureException(
                    "Persistent login token no longer exists"
            );
        }
    }

    @Override
    public PersistentRememberMeToken getTokenForSeries(
            String seriesId
    ) {

        return jdbcTemplate.query("""
                SELECT username, series, token, last_used
                FROM persistent_logins
                WHERE series = ?
                """,
                (rs, rowNum) -> new PersistentRememberMeToken(
                        rs.getString("username"),
                        rs.getString("series"),
                        rs.getString("token"),
                        rs.getTimestamp("last_used")
                ),
                seriesId
        ).stream().findFirst().orElse(null);
    }

    @Override
    public void removeUserTokens(String username) {

        jdbcTemplate.update("""
                DELETE FROM persistent_logins
                WHERE username = ?
                """,
                username
        );
    }

    public int deleteExpiredTokens(Instant cutoff) {

        return jdbcTemplate.update("""
            DELETE FROM persistent_logins
            WHERE last_used < ?
            """,
                Timestamp.from(cutoff)
        );
    }

}

