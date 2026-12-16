package com.replay.domain.user.dto;

import java.util.List;

public record UserActivityAreaRequest(
        List<Area> areas
) {

    public record Area(
            Long regionId,
            boolean primary
    ) {
    }
}
