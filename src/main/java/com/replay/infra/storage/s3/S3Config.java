package com.replay.infra.storage.s3;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.InstanceProfileCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@EnableConfigurationProperties(S3Properties.class)
public class S3Config {

    @Bean(destroyMethod = "close")
    @Profile("local")
    public ProfileCredentialsProvider localCredentialsProvider(
            S3Properties properties
    ) {
        return ProfileCredentialsProvider.create(
                properties.profile()
        );
    }

    @Bean(destroyMethod = "close")
    @Profile("prod")
    public InstanceProfileCredentialsProvider prodCredentialsProvider() {
        return InstanceProfileCredentialsProvider.create();
    }

    @Bean(destroyMethod = "close")
    public S3Client s3Client(
            S3Properties properties,
            AwsCredentialsProvider credentialsProvider
    ) {
        return S3Client.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentialsProvider)
                .build();
    }

    @Bean(destroyMethod = "close")
    public S3Presigner s3Presigner(
            S3Properties properties,
            AwsCredentialsProvider credentialsProvider
    ) {
        return S3Presigner.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentialsProvider)
                .build();
    }
}
