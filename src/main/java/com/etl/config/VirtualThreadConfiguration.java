package com.etl.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.util.concurrent.Executors;

/**
 * Configuration for Java 21 Virtual Threads.
 * Enables lightweight concurrency for I/O-bound operations.
 */
@Configuration
public class VirtualThreadConfiguration implements AsyncConfigurer {

    /**
     * Configure async executor to use virtual threads
     */
    @Bean(name = "virtualThreadExecutor")
    @Override
    public AsyncTaskExecutor getAsyncExecutor() {
        return new TaskExecutorAdapter(Executors.newVirtualThreadPerTaskExecutor());
    }

    /**
     * Platform thread executor for CPU-bound tasks (if needed)
     */
    @Bean(name = "platformThreadExecutor")
    public AsyncTaskExecutor platformThreadExecutor() {
        return new TaskExecutorAdapter(
            Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        );
    }
}
