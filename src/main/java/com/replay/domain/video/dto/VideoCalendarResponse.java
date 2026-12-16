package com.replay.domain.video.dto;

import java.time.LocalDate;
import java.util.List;

public record VideoCalendarResponse(
        String month,
        List<Day> days
) {

    public record Day(
            LocalDate date,
            long count
    ) {
    }
}
