package com.replay.domain.player.dto;

import java.util.List;

public record PlayerActivityAreaRequest(
        List<Area> areas
) {

    public record Area(
            Long regionId,
            boolean primary
    ) {
    }
}
