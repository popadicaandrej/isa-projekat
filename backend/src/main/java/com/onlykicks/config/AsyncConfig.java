package com.onlykicks.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncConfig {

    // Poseban pool za brisanje slika iz MinIO-a, da ne zauzima niti koje obradjuju HTTP zahteve
    @Bean(name = "storageExecutor")
    ThreadPoolTaskExecutor storageExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(10_000);
        executor.setThreadNamePrefix("storage-");
        executor.initialize();
        return executor;
    }
}
