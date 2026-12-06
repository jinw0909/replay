package com.replay.domain.connection.dto;

import java.util.List;

public record ConnectionsResponse(

        ConnectionSummaryResponse coach,

        List<ConnectionSummaryResponse> students,

        List<ConnectionSummaryResponse> observers,

        List<ConnectionSummaryResponse> observing

) {
}