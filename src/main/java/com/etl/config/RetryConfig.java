package com.etl.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

/**
 * Configuration for Spring Retry support.
 * Enables declarative retry functionality using @Retryable annotation.
 */
@Configuration
@EnableRetry
public class RetryConfig {
    // Retry configuration is handled by @Retryable annotations on service methods
}
