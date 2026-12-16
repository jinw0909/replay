package com.replay.global.config;

import com.replay.domain.region.entity.Region;
import com.replay.domain.region.repository.RegionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class RegionInitializer implements ApplicationRunner {

    private final RegionRepository regionRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) throws Exception {

        initialize("KR");
    }

    private void initialize(String countryCode) throws Exception {

        String path = "data/regions/" + countryCode + ".csv";

        ClassPathResource resource =
                new ClassPathResource(path);

        Map<String, Region> regions = new HashMap<>();

        for (Region region :
                regionRepository.findAllByCountryCode(countryCode)) {

            regions.put(region.getCode(), region);
        }

        Set<String> processed = new HashSet<>();

        int created = 0;
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        resource.getInputStream(),
                        StandardCharsets.UTF_8
                )
        )) {

            String header = reader.readLine();

            if (!"code,parent_code,name,name_en,selectable,display_order"
                    .equals(header)) {

                throw new IllegalStateException(
                        "Invalid region CSV header: " + path
                );
            }

            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {

                lineNumber++;

                if (line.isBlank()) continue;

                String[] fields = line.split(",", -1);

                if (fields.length != 6) {

                    throw new IllegalStateException(
                            "Invalid region CSV line: " + lineNumber
                    );
                }

                String code = fields[0].trim();
                String parentCode = fields[1].trim();
                String name = fields[2].trim();
                String nameEn = fields[3].trim();

                if (code.isBlank()
                        || name.isBlank()
                        || nameEn.isBlank()) {

                    throw new IllegalStateException(
                            "Missing region data: " + lineNumber
                    );
                }

                if (!processed.add(code)) {

                    throw new IllegalStateException(
                            "Duplicate region code: " + code
                    );
                }

                if (!"true".equals(fields[4])
                        && !"false".equals(fields[4])) {

                    throw new IllegalStateException(
                            "Invalid selectable value: " + code
                    );
                }

                boolean selectable =
                        Boolean.parseBoolean(fields[4]);

                int displayOrder =
                        Integer.parseInt(fields[5]);

                if (displayOrder < 0) {

                    throw new IllegalStateException(
                            "Invalid display order: " + code
                    );
                }

                Region parent = null;

                if (!parentCode.isBlank()) {

                    parent = regions.get(parentCode);

                    if (parent == null
                            || parentCode.equals(code)) {

                        throw new IllegalStateException(
                                "Invalid parent region: " + code
                        );
                    }
                }

                if (regions.containsKey(code)) {

                    skipped++;
                    continue;
                }

                Region region = new Region(
                        countryCode,
                        code,
                        parent,
                        name,
                        nameEn,
                        selectable,
                        displayOrder
                );

                regionRepository.save(region);

                regions.put(code, region);

                created++;
            }
        }

        log.info(
                "Region initialization: country={}, created={}, skipped={}",
                countryCode,
                created,
                skipped
        );
    }
}
