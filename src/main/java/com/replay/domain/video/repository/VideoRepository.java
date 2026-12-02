package com.replay.domain.video.repository;

import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {

    Page<Video> findByOwner_IdAndStatus(
            Long ownerId,
            VideoStatus status,
            Pageable pageable
    );

    Optional<Video> findByIdAndOwner_Id(
            Long id,
            Long ownerId
    );

    Optional<Video> findByOwner_IdAndSha256(
            Long ownerId,
            String sha256
    );
}
