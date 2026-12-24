package com.replay.domain.player.service;

import com.replay.domain.region.entity.Region;
import com.replay.domain.region.repository.RegionRepository;
import com.replay.domain.player.dto.PlayerActivityAreaRequest;
import com.replay.domain.player.dto.PlayerActivityAreaResponse;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.PlayerActivityArea;
import com.replay.domain.player.repository.PlayerActivityAreaRepository;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerActivityAreaService {

    private static final int MAX_AREAS = 5;

    private final PlayerRepository playerRepository;
    private final RegionRepository regionRepository;
    private final PlayerActivityAreaRepository activityAreaRepository;

    public List<PlayerActivityAreaResponse> getMyAreas(
            String username
    ) {

        Player player = findEnabledUser(username);

        return getAreas(player.getId());
    }

    public List<PlayerActivityAreaResponse> getPublicAreas(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        Player player = findEnabledUser(username);

        return getAreas(player.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateAreas(
            String username,
            PlayerActivityAreaRequest request
    ) {

        Player player = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(this::userNotFound);

        if (request == null || request.areas() == null) {
            throw invalidAreas();
        }

        List<PlayerActivityAreaRequest.Area> requested =
                request.areas();

        if (requested.size() > MAX_AREAS) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.activityArea.limit"
            );
        }

        Set<Long> regionIds = new HashSet<>();

        int primaryCount = 0;

        for (PlayerActivityAreaRequest.Area area : requested) {

            if (area == null
                    || area.regionId() == null
                    || !regionIds.add(area.regionId())) {

                throw invalidAreas();
            }

            if (area.primary()) {
                primaryCount++;
            }
        }

        if (primaryCount > 1) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.activityArea.primary"
            );
        }

        Map<Long, Region> regionMap = new HashMap<>();

        for (Region region :
                regionRepository.findAllById(regionIds)) {

            if (!region.isActive()
                    || !region.isSelectable()) {

                throw invalidAreas();
            }

            regionMap.put(region.getId(), region);
        }

        if (regionMap.size() != regionIds.size()) {
            throw invalidAreas();
        }

        Map<Long, PlayerActivityArea> existing =
                new HashMap<>();

        for (PlayerActivityArea area :
                activityAreaRepository
                        .findAllByPlayer_IdOrderByDisplayOrderAscIdAsc(
                                player.getId()
                        )) {

            existing.put(
                    area.getRegion().getId(),
                    area
            );
        }

        for (int i = 0; i < requested.size(); i++) {

            PlayerActivityAreaRequest.Area item =
                    requested.get(i);

            PlayerActivityArea area =
                    existing.remove(item.regionId());

            if (area != null) {

                area.update(item.primary(), i);

            } else {

                activityAreaRepository.save(
                        new PlayerActivityArea(
                                player,
                                regionMap.get(item.regionId()),
                                item.primary(),
                                i
                        )
                );
            }
        }

        activityAreaRepository.deleteAll(
                existing.values()
        );
    }

    private List<PlayerActivityAreaResponse> getAreas(
            Long playerId
    ) {

        return activityAreaRepository
                .findAllWithRegionHierarchy(
                        playerId
                )
                .stream()
                .filter(area ->
                        area.getRegion().isActive()
                        && area.getRegion().isSelectable()
                )
                .map(this::toResponse)
                .toList();
    }

    private PlayerActivityAreaResponse toResponse(
            PlayerActivityArea area
    ) {

        Region region = area.getRegion();

        Deque<String> names = new ArrayDeque<>();
        Deque<String> englishNames = new ArrayDeque<>();

        Region current = region;

        while (current != null) {

            names.addFirst(current.getName());
            englishNames.addFirst(current.getNameEn());

            current = current.getParent();
        }

        return new PlayerActivityAreaResponse(
                region.getId(),
                region.getCountryCode(),
                region.getCode(),
                region.getName(),
                region.getNameEn(),
                String.join(" ", names),
                String.join(" ", englishNames),
                area.isPrimaryArea(),
                area.getDisplayOrder()
        );
    }

    private Player findEnabledUser(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(this::userNotFound);
    }

    private ApiException userNotFound() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.player.notFound"
        );
    }

    private ApiException invalidAreas() {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "error.activityArea.invalid"
        );
    }
}
