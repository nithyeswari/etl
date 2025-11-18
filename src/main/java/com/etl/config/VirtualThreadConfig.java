package com.etl.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Configuration for Virtual Threads (Java 21+) and async processing.
 * Virtual threads provide lightweight concurrency for I/O-bound tasks.
 */
@Configuration
@EnableAsync
public class VirtualThreadConfig implements AsyncConfigurer {

    /**
     * Virtual thread executor for Java 21+.
     * Provides lightweight threads that are ideal for I/O-bound tasks.
     */
    @Bean(name = "virtualThreadExecutor")
    @Profile("!test")
    public Executor virtualThreadExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    /**
     * Fallback traditional thread pool executor for Java < 21 or testing.
     */
    @Bean(name = "threadPoolExecutor")
    public Executor threadPoolExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(50);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("etl-async-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        // Try to use virtual threads if available (Java 21+)
        try {
            return virtualThreadExecutor();
        } catch (Exception e) {
            // Fall back to thread pool for older Java versions
            return threadPoolExecutor();
        }
    }
}
