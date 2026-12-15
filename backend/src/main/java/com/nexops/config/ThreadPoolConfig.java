package com.nexops.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Custom thread pools isolating parallel read aggregations from background async tasks.
 */
@Configuration
@EnableAsync
public class ThreadPoolConfig {

    /**
     * IO-intensive pool for parallel query aggregation (e.g., Dashboard CompletableFuture fan-out).
     */
    @Bean("nexopsQueryExecutor")
    public Executor nexopsQueryExecutor() {
        int cpu = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(4, cpu * 2));
        executor.setMaxPoolSize(Math.max(8, cpu * 4));
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("nexops-query-");
        // CallerRunsPolicy provides natural backpressure without silently dropping queries
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * Background pool for non-blocking async tasks (e.g., @Async audit log persistence).
     */
    @Bean("nexopsAsyncExecutor")
    public Executor nexopsAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(200);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("nexops-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
