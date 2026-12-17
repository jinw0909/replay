package com.replay.domain.video.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.service.CategoryNameTranslator;
import com.replay.domain.video.dto.VideoCategoryRow;
import com.replay.domain.video.repository.VideoCategoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VideoCategoryQueryService {

    private final VideoCategoryLinkRepository videoCategoryLinkRepository;
    private final CategoryNameTranslator categoryNameTranslator;

    public Map<Long, List<CategoryResponse>> getCategoryMap(
            List<Long> videoIds
    ) {

        if (videoIds.isEmpty()) {
            return Map.of();
        }

        return videoCategoryLinkRepository
                .findCategoryRowsByVideoIds(videoIds)
                .stream()
                .collect(Collectors.groupingBy(
                        VideoCategoryRow::videoId,
                        Collectors.mapping(
                                row -> categoryNameTranslator.translate(
                                        row.toCategoryResponse()
                                ),
                                Collectors.toList()
                        )
                ));
    }
}
