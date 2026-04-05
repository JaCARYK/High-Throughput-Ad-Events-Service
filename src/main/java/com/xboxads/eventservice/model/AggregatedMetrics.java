package com.xboxads.eventservice.model;

import java.util.Map;

/**
 * ── Aggregated Metrics Snapshot ───────────────────────────────────
 *
 * This is what the dashboard and monitoring systems consume.
 * It's a point-in-time snapshot of the service's health and ad performance.
 *
 * WHY THESE FIELDS:
 *   - totalImpressions/totalClicks → Raw volume. At ad-platform scale, we expect
 *     millions per hour. If these flatline, something is broken upstream.
 *   - overallCtr → Click-Through Rate across all publishers. Industry
 *     benchmark is 0.5-2%. If it spikes to 50%, that's click fraud.
 *   - ctrByPublisher → Per-publisher breakdown. Lets us identify which
 *     game publishers have the most engaged ad experiences.
 *   - eventsPerSecond → Throughput gauge. This is THE metric for capacity
 *     planning. If it approaches our tested ceiling, we scale out.
 *   - p95LatencyMs → 95th percentile ingest latency. If this spikes,
 *     players are seeing blank ad tiles. Unacceptable in gameplay.
 */
public record AggregatedMetrics(
        long totalImpressions,
        long totalClicks,
        double overallCtr,
        Map<String, Double> ctrByPublisher,
        double eventsPerSecond,
        double p95LatencyMs,
        long uptimeSeconds,
        long totalEventsProcessed
) {}
