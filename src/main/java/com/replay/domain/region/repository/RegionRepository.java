package com.replay.domain.region.repository;

import com.replay.domain.region.entity.Region;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RegionRepository
        extends JpaRepository<Region, Long> {

    @EntityGraph(attributePaths = {"parent"})
    List<Region>
    findAllByCountryCodeAndActiveTrueOrderByDisplayOrderAscIdAsc(
            String countryCode
    );

    List<Region> findAllByCountryCode(String countryCode);

    Optional<Region> findByCountryCodeAndCode(
            String countryCode,
            String code
    );
}
