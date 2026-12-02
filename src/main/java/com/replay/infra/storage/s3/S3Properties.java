package com.replay.infra.storage.s3;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "replay.storage.s3")
public record S3Properties(
        String region,
        String bucket,
        String profile
) {
}
