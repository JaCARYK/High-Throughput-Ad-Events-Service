package com.xboxads.eventservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * ── Async Processing Configuration ───────────────────────────────
 *
 * WHY ASYNC?
 *   When an ad impression fires during gameplay, the response must return
 *   in <50ms or the player sees a blank tile. We accept the event on the
 *   HTTP thread and hand off processing to a dedicated thread pool.
 *
 * ┌─────────────┐     ┌──────────────────┐     ┌─────────────────┐
 * │  HTTP Thread │────▶│  Bounded Queue   │────▶│  Worker Threads │
 * │  (returns    │     │  (backpressure   │     │  (aggregate +   │
 * │   immediately)│     │   at 10,000)     │     │   export)       │
 * └─────────────┘     └──────────────────┘     └─────────────────┘
 *
 * DESIGN DECISIONS:
 *
 *   1. Fixed thread pool (not cached) → Predictable memory usage.
 *      A cached pool under load would spawn unlimited threads and OOM.
 *
 *   2. Queue capacity = 10,000 → This is our backpressure boundary.
 *      If the queue fills up, we reject with CallerRunsPolicy (the HTTP
 *      thread processes it itself, slowing intake  - graceful degradation).
 *
 *   3. CallerRunsPolicy (not AbortPolicy) → We never DROP events.
 *      In ad systems, a dropped event = lost revenue data. We'd rather
 *      slow down than lose data. This is a core principle.
 */
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    @Bean(name = "eventProcessorExecutor")
    public Executor eventProcessorExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        // Core pool: 8 threads always alive, ready to process events instantly
        executor.setCorePoolSize(8);

        // Max pool: scales to 32 under burst traffic (e.g., game launch spike)
        executor.setMaxPoolSize(32);

        // Queue: 10,000 events buffered before backpressure kicks in
        executor.setQueueCapacity(10_000);

        // Thread naming for debugging  - shows up in thread dumps and logs
        executor.setThreadNamePrefix("ad-event-worker-");

        // ── CRITICAL: Backpressure Policy ──
        // CallerRunsPolicy = if queue is full, the HTTP thread processes
        // the event itself. This slows ingestion gracefully instead of
        // throwing exceptions or dropping events.
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        executor.initialize();
        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return eventProcessorExecutor();
    }
}
