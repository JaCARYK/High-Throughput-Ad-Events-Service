package com.xboxads.eventservice.controller;

import com.xboxads.eventservice.model.AggregatedMetrics;
import com.xboxads.eventservice.service.BigQueryExportService;
import com.xboxads.eventservice.service.EventAggregationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * ── Metrics Controller ───────────────────────────────────────────
 *
 * Exposes aggregated ad metrics for the dashboard and external systems.
 *
 * ENDPOINTS:
 *   GET /api/v1/metrics           → Full metrics snapshot (dashboard uses this)
 *   GET /api/v1/metrics/ctr       → Just CTR data (quick check)
 *   GET /api/v1/metrics/export    → BigQuery export stats
 *
 * WHY A SEPARATE CONTROLLER (not part of EventController)?
 *   Single Responsibility Principle. Ingestion is write-path (hot, latency-critical).
 *   Metrics is read-path (warm, can tolerate slightly higher latency).
 *   In production, you might even deploy these as separate services
 *   so a surge of dashboard requests can't starve event ingestion.
 */
@RestController
@RequestMapping("/api/v1/metrics")
@CrossOrigin(origins = "*")
public class MetricsController {

    private final EventAggregationService aggregationService;
    private final BigQueryExportService exportService;

    public MetricsController(EventAggregationService aggregationService,
                             BigQueryExportService exportService) {
        this.aggregationService = aggregationService;
        this.exportService = exportService;
    }

    /**
     * GET /api/v1/metrics
     *
     * Returns the full metrics snapshot. The dashboard polls this every 2 seconds.
     *
     * Response includes:
     *   - totalImpressions, totalClicks
     *   - overallCtr (Click-Through Rate as percentage)
     *   - ctrByPublisher (per-publisher breakdown)
     *   - eventsPerSecond (current throughput)
     *   - p95LatencyMs (95th percentile ingest latency)
     *   - uptimeSeconds
     */
    @GetMapping
    public ResponseEntity<AggregatedMetrics> getMetrics() {
        return ResponseEntity.ok(aggregationService.getMetricsSnapshot());
    }

    /**
     * GET /api/v1/metrics/ctr
     *
     * Quick CTR summary  - useful for alerting systems.
     * If overallCtr drops to 0, the ad rendering pipeline is broken.
     * If overallCtr spikes above 10%, investigate click fraud.
     */
    @GetMapping("/ctr")
    public ResponseEntity<Map<String, Object>> getCtrMetrics() {
        AggregatedMetrics metrics = aggregationService.getMetricsSnapshot();
        return ResponseEntity.ok(Map.of(
                "overallCtr", metrics.overallCtr(),
                "ctrByPublisher", metrics.ctrByPublisher(),
                "totalImpressions", metrics.totalImpressions(),
                "totalClicks", metrics.totalClicks()
        ));
    }

    /**
     * GET /api/v1/metrics/export
     *
     * BigQuery export statistics  - how many rows have been shipped.
     */
    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> getExportMetrics() {
        return ResponseEntity.ok(Map.of(
                "totalExportedRows", exportService.getTotalExportedRows(),
                "totalExportBatches", exportService.getTotalExportBatches(),
                "status", "active"
        ));
    }
}
