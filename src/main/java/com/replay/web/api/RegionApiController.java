package com.replay.web.api;

import com.replay.domain.region.dto.RegionResponse;
import com.replay.domain.region.service.RegionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/regions")
public class RegionApiController {

    private final RegionService regionService;

    @GetMapping
    public List<RegionResponse> getRegions(
            @RequestParam(defaultValue = "KR")
            String countryCode
    ) {

        return regionService.getRegions(countryCode);
    }
}
