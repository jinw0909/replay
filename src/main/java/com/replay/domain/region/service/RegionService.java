package com.replay.domain.region.service;

import com.replay.domain.region.dto.RegionResponse;
import com.replay.domain.region.repository.RegionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegionService {

    private final RegionRepository regionRepository;

    public List<RegionResponse> getRegions(
            String countryCode
    ) {

        return regionRepository
                .findAllByCountryCodeAndActiveTrueOrderByDisplayOrderAscIdAsc(
                        countryCode.trim().toUpperCase(Locale.ROOT)
                )
                .stream()
                .map(RegionResponse::from)
                .toList();
    }
}
