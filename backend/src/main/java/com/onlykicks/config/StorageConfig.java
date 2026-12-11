package com.onlykicks.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
public class StorageConfig {

    private static final Region REGION = Region.US_EAST_1;

    // Backend razgovara sa MinIO-om unutar Docker mreze (http://minio:9000)
    @Bean
    S3Client s3Client(AppProperties props) {
        return S3Client.builder()
                .endpointOverride(URI.create(props.storage().endpoint()))
                .region(REGION)
                .credentialsProvider(credentials(props))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }

    // Presigned URL se potpisuje za javnu adresu (http://localhost:9000), jer ga koristi browser
    @Bean
    S3Presigner s3Presigner(AppProperties props) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(props.storage().publicUrl()))
                .region(REGION)
                .credentialsProvider(credentials(props))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    private static StaticCredentialsProvider credentials(AppProperties props) {
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(props.storage().accessKey(), props.storage().secretKey()));
    }
}
