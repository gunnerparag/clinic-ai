package com.example.clinicai.config;

import java.time.Clock;
import java.util.concurrent.Executor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class InfraConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** One ingestion job at a time: local Ollama is the bottleneck and should not starve chat. */
    @Bean("ingestionExecutor")
    Executor ingestionExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setQueueCapacity(50);
        ex.setThreadNamePrefix("ingest-");
        ex.initialize();
        return ex;
    }
}
