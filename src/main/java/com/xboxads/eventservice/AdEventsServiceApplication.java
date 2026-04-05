package com.xboxads.eventservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ╔══════════════════════════════════════════════════════════════════╗
 * ║         HIGH THROUGHPUT AD EVENTS SERVICE                       ║
 * ║         Publisher Ads & Monetization Platform                   ║
 * ╚══════════════════════════════════════════════════════════════════╝
 *
 * WHAT THIS SERVICE DOES:
 *   Ingests ad impression and click events at high throughput,
 *   aggregates them in real-time, and exports metrics to BigQuery.
 *
 * WHY THESE ANNOTATIONS:
 *   @EnableAsync    → Event ingestion is non-blocking. We accept the HTTP
 *                     request immediately and process asynchronously so the
 *                     ad-serving pipeline never stalls waiting on our backend.
 *   @EnableScheduling → Aggregation and BigQuery export run on a fixed
 *                       interval (batch), not per-request. This keeps write
 *                       amplification low and BigQuery costs predictable.
 */
@SpringBootApplication
@EnableAsync
@EnableScheduling
public class AdEventsServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdEventsServiceApplication.class, args);
    }
}
