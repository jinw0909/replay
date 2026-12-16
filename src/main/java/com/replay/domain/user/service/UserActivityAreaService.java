package com.replay.domain.user.service;

import com.replay.domain.region.entity.Region;
import com.replay.domain.region.repository.RegionRepository;
import com.replay.domain.user.dto.UserActivityAreaRequest;
import com.replay.domain.user.dto.UserActivityAreaResponse;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserActivityArea;
import com.replay.domain.user.repository.UserActivityAreaRepository;
import com.replay.domain.user.repository.UserRepository;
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
public class UserActivityAreaService {

    private static final int MAX_AREAS = 5;

    private final UserRepository userRepository;
    private final RegionRepository regionRepository;
    private final UserActivityAreaRepository activityAreaRepository;

    public List<UserActivityAreaResponse> getMyAreas(
            String username
    ) {

        User user = findEnabledUser(username);

        return getAreas(user.getId());
    }

    public List<UserActivityAreaResponse> getPublicAreas(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        User user = findEnabledUser(username);

        return getAreas(user.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateAreas(
            String username,
            UserActivityAreaRequest request
    ) {

        User user = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(this::userNotFound);

        if (request == null || request.areas() == null) {
            throw invalidAreas();
        }

        List<UserActivityAreaRequest.Area> requested =
                request.areas();

        if (requested.size() > MAX_AREAS) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.activityArea.limit"
            );
        }

        Set<Long> regionIds = new HashSet<>();

        int primaryCount = 0;

        for (UserActivityAreaRequest.Area area : requested) {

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

        Map<Long, UserActivityArea> existing =
                new HashMap<>();

        for (UserActivityArea area :
                activityAreaRepository
                        .findAllByUser_IdOrderByDisplayOrderAscIdAsc(
                                user.getId()
                        )) {

            existing.put(
                    area.getRegion().getId(),
                    area
            );
        }

        for (int i = 0; i < requested.size(); i++) {

            UserActivityAreaRequest.Area item =
                    requested.get(i);

            UserActivityArea area =
                    existing.remove(item.regionId());

            if (area != null) {

                area.update(item.primary(), i);

            } else {

                activityAreaRepository.save(
                        new UserActivityArea(
                                user,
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

    private List<UserActivityAreaResponse> getAreas(
            Long userId
    ) {

        return activityAreaRepository
                .findAllWithRegionHierarchy(
                        userId
                )
                .stream()
                .filter(area ->
                        area.getRegion().isActive()
                        && area.getRegion().isSelectable()
                )
                .map(this::toResponse)
                .toList();
    }

    private UserActivityAreaResponse toResponse(
            UserActivityArea area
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

        return new UserActivityAreaResponse(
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

    private User findEnabledUser(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(this::userNotFound);
    }

    private ApiException userNotFound() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.user.notFound"
        );
    }

    private ApiException invalidAreas() {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "error.activityArea.invalid"
        );
    }
}
