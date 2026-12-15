package com.replay.domain.connection.dto;

import java.util.List;

public record ConnectionsResponse(
        List<ConnectionSummaryResponse> observers,
        List<ConnectionSummaryResponse> observing
) {
}
