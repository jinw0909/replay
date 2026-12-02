package com.replay.domain.video.dto;

import jakarta.validation.constraints.*;

public record VideoUploadInitRequest(

        @NotBlank
        @Size(max = 255)
        String originalFilename,

        @NotBlank
        @Pattern(regexp = "video/(mp4|quicktime|webm)")
        String contentType,

        @Positive
        @Max(524288000)
        long sizeBytes,

        @NotBlank
        @Pattern(regexp = "[a-fA-F0-9]{64}")
        String sha256

) {
}