package com.xboxads.eventservice.service;

import com.xboxads.eventservice.model.AdEvent;
import com.xboxads.eventservice.model.AggregatedMetrics;
import com.xboxads.eventservice.model.EventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * ── Event Aggregation Service ────────────────────────────────────
 *
 * Maintains real-time aggregated metrics across all incoming events.
 * This is the "brain" that turns raw events into actionable insights.
 *
 * DESIGN DECISIONS:
 *
 *   1. ConcurrentHashMap (not synchronized HashMap)
 *      → Multiple worker threads call aggregate() simultaneously.
 *        ConcurrentHashMap uses stripe-locking internally  - different
 *        publisher_ids can be updated in parallel without contention.
 *
 *   2. LongAdder (not AtomicLong) for per-publisher counters
 *      → LongAdder is optimized for high-contention write-heavy workloads.
 *        It maintains per-thread cells and only merges on read.
 *        Under 32 concurrent writers, LongAdder is ~4x faster than AtomicLong.
 *        We use AtomicLong for global counters (lower contention) and
 *        LongAdder for per-publisher counters (higher contention).
 *
 *   3. In-memory aggregation (not database)
 *      → For real-time dashboards, reading from a database adds 5-50ms latency.
 *        In-memory aggregation returns in <1ms. The raw events still go to
 *        BigQuery for historical analysis  - this is just the hot cache.
 *
 * CTR CALCULATION:
 *   CTR = clicks / impressions
 *   Industry standard for display ads: 0.5% - 2%
 *   If CTR > 10%, investigate click fraud.
 *   If CTR = 0%, the ad isn't rendering properly.
 */
@Service
public class EventAggregationService {

    private static final Logger log = LoggerFactory.getLogger(EventAggregationService.class);

    // ── Global counters ──
    private final AtomicLong totalImpressions = new AtomicLong(0);
    private final AtomicLong totalClicks = new AtomicLong(0);

    // ── Per-publisher counters (high contention → LongAdder) ──
    private final ConcurrentHashMap<String, LongAdder> impressionsByPublisher = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LongAdder> clicksByPublisher = new ConcurrentHashMap<>();

    // ── Throughput tracking ──
    private final AtomicLong eventsInCurrentWindow = new AtomicLong(0);
    private volatile double currentEventsPerSecond = 0.0;
    private volatile double currentP95Latency = 0.0;
    private final long startTime = System.currentTimeMillis();

    /**
     * Called by EventIngestionService for every single event.
     * Must be extremely fast  - this is on the hot path.
     */
    public void aggregate(AdEvent event) {
        String publisherId = event.publisherId();

        if (event.eventType() == EventType.IMPRESSION) {
            totalImpressions.incrementAndGet();
            impressionsByPublisher
                    .computeIfAbsent(publisherId, k -> new LongAdder())
                    .increment();
        } else if (event.eventType() == EventType.CLICK) {
            totalClicks.incrementAndGet();
            clicksByPublisher
                    .computeIfAbsent(publisherId, k -> new LongAdder())
                    .increment();
        }

        eventsInCurrentWindow.incrementAndGet();
    }

    /**
     * Builds a snapshot of all current metrics.
     * Called by the MetricsController and the dashboard.
     */
    public AggregatedMetrics getMetricsSnapshot() {
        long impressions = totalImpressions.get();
        long clicks = totalClicks.get();
        double ctr = impressions > 0 ? (double) clicks / impressions * 100.0 : 0.0;

        // Build per-publisher CTR map
        Map<String, Double> ctrByPublisher = new HashMap<>();
        for (String publisherId : impressionsByPublisher.keySet()) {
            long pubImpressions = impressionsByPublisher.get(publisherId).sum();
            long pubClicks = clicksByPublisher.getOrDefault(publisherId, new LongAdder()).sum();
            double pubCtr = pubImpressions > 0 ? (double) pubClicks / pubImpressions * 100.0 : 0.0;
            ctrByPublisher.put(publisherId, Math.round(pubCtr * 100.0) / 100.0);
        }

        long uptimeSeconds = (System.currentTimeMillis() - startTime) / 1000;

        return new AggregatedMetrics(
                impressions,
                clicks,
                Math.round(ctr * 100.0) / 100.0,
                ctrByPublisher,
                Math.round(currentEventsPerSecond * 100.0) / 100.0,
                Math.round(currentP95Latency * 100.0) / 100.0,
                uptimeSeconds,
                impressions + clicks
        );
    }

    /**
     * Called on a schedule to update throughput calculations.
     * We sample the event count over a window and compute events/sec.
     */
    public void updateThroughputMetrics(double eventsPerSecond, double p95Latency) {
        this.currentEventsPerSecond = eventsPerSecond;
        this.currentP95Latency = p95Latency;
        this.eventsInCurrentWindow.set(0);
    }

    public long getEventsInCurrentWindow() {
        return eventsInCurrentWindow.get();
    }
}
