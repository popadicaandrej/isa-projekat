package com.onlykicks.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String frontendUrl, Jwt jwt, Mail mail, Storage storage) {

    public record Jwt(String secret, int ttlHours) {
    }

    public record Mail(String from, int batchSize, int maxAttempts) {
    }

    public record Storage(String endpoint, String publicUrl, String bucket, String accessKey, String secretKey,
                          long maxImageSize, int uploadUrlMinutes, int tmpMaxAgeMinutes) {
    }
}
