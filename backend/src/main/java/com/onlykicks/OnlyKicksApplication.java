package com.onlykicks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.security.Security;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@EnableAsync
public class OnlyKicksApplication {

    public static void main(String[] args) {
        // JVM inace 10 s pamti da servis (npr. MinIO) "ne postoji", pa ga ne bi video odmah posle ponovnog pokretanja
        Security.setProperty("networkaddress.cache.negative.ttl", "0");
        Security.setProperty("networkaddress.cache.ttl", "10");
        SpringApplication.run(OnlyKicksApplication.class, args);
    }
}
