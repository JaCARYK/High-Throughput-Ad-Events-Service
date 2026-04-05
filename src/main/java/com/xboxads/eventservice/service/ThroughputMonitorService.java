package com.xboxads.eventservice.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * ── Throughput Monitor ───────────────────────────────────────────
 *
 * Runs every 5 seconds to compute events/sec and p95 latency.
 *
 * WHY A SEPARATE MONITOR (not inline in the ingestion path)?
 *   Computing percentiles on every single event would add overhead
 *   to the hot path. Instead, we sample the Micrometer timer every
 *   5 seconds  - the histogram is maintained by Micrometer efficiently,
 *   and we just read the snapshot.
 *
 * THESE ARE THE METRICS AN ON-CALL ENGINEER WATCHES:
 *   - events/sec → capacity utilization
 *   - p95 latency → player experience quality
 *   If p95 > 50ms, page the on-call. Players are seeing blank ads.
 */
@Service
public class ThroughputMonitorService {

    private static final Logger log = LoggerFactory.getLogger(ThroughputMonitorService.class);
    private static final double MONITOR_INTERVAL_SECONDS = 5.0;

    private final EventAggregationService aggregationService;
    private final MeterRegistry meterRegistry;

    public ThroughputMonitorService(EventAggregationService aggregationService,
                                    MeterRegistry meterRegistry) {
        this.aggregationService = aggregationService;
        this.meterRegistry = meterRegistry;
    }

    @Scheduled(fixedRate = 5000)
    public void computeThroughput() {
        long eventsInWindow = aggregationService.getEventsInCurrentWindow();
        double eventsPerSecond = eventsInWindow / MONITOR_INTERVAL_SECONDS;

        // Read p95 from Micrometer's timer histogram
        double p95Latency = 0.0;
        Timer timer = meterRegistry.find("ad.events.ingestion.latency").timer();
        if (timer != null && timer.count() > 0) {
            // Read p95 directly in milliseconds
            p95Latency = timer.percentile(0.95, TimeUnit.MILLISECONDS);
        }

        aggregationService.updateThroughputMetrics(eventsPerSecond, p95Latency);

        if (eventsPerSecond > 0) {
            log.info("Throughput: {}/sec | p95 latency: {}ms | window events: {}",
                    String.format("%.1f", eventsPerSecond),
                    String.format("%.2f", p95Latency),
                    eventsInWindow);
        }
    }
}
