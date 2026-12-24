package com.replay.domain.player.service;

import com.replay.domain.player.dto.PublicProfileResponse;
import com.replay.domain.player.dto.PlayerSearchResponse;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.PlayerProfile;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerProfileRepository;
import com.replay.global.exception.ApiException;
import com.replay.infra.storage.s3.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicProfileService {

    private final PlayerRepository playerRepository;
    private final PlayerProfileRepository playerProfileRepository;
    private final S3Service s3Service;

    public List<PlayerSearchResponse> searchUsers(
            String currentUsername,
            String keyword
    ) {

        Player currentPlayer = findEnabledUser(currentUsername);

        String query = keyword == null
                ? ""
                : keyword.trim();

        if (query.length() < 2 || query.length() > 50) {
            return List.of();
        }

        List<Player> players = playerRepository
                .findTop20ByUsernameStartingWithIgnoreCaseAndEnabledTrueAndIdNotOrderByUsernameAsc(
                        query,
                        currentPlayer.getId()
                );

        if (players.isEmpty()) {
            return List.of();
        }

        List<Long> playerIds = players.stream()
                .map(Player::getId)
                .toList();

        Map<Long, String> imageUrls = new HashMap<>();

        playerProfileRepository.findAllById(playerIds)
                .forEach(profile -> {

                    String imageUrl = getImageUrl(profile);

                    if (imageUrl != null) {
                        imageUrls.put(
                                profile.getPlayerId(),
                                imageUrl
                        );
                    }
                });

        return players.stream()
                .map(player -> new PlayerSearchResponse(
                        player.getId(),
                        player.getUsername(),
                        player.getNickname(),
                        imageUrls.get(player.getId())
                ))
                .toList();
    }

    public PublicProfileResponse getProfile(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        Player player = findEnabledUser(username);

        PlayerProfile profile = playerProfileRepository
                .findById(player.getId())
                .orElse(null);

        return PublicProfileResponse.from(
                player,
                profile,
                getImageUrl(profile)
        );
    }

    private String getImageUrl(PlayerProfile profile) {

        if (profile == null
                || profile.getProfileImageKey() == null) {
            return null;
        }

        return s3Service.presignOptionalImage(
                profile.getProfileImageKey()
        );
    }

    private Player findEnabledUser(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.player.notFound"
                ));
    }
}
