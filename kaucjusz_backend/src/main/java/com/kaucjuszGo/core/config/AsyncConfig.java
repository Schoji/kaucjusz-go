package com.kaucjuszGo.core.config;

import java.util.concurrent.Executor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;

@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig {
    public static final String RECEIPT_PROCESSING_EXECUTOR = "receiptProcessingExecutor";

    private final ReceiptScannerProperties properties;
    
    AsyncConfig(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    @Bean(name = RECEIPT_PROCESSING_EXECUTOR)
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getWorkerPoolSize());
        executor.setMaxPoolSize(properties.getWorkerPoolSize());
        executor.setQueueCapacity(properties.getWorkerQueueCapacity());
        executor.setThreadNamePrefix("receipt-worker-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

}
