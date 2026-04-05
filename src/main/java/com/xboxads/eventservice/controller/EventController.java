package com.xboxads.eventservice.controller;

import com.xboxads.eventservice.model.AdEvent;
import com.xboxads.eventservice.service.EventIngestionService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ── Event Ingestion Controller ───────────────────────────────────
 *
 * REST API for receiving ad impression and click events.
 *
 * ENDPOINTS:
 *   POST /api/v1/events          → Ingest a single event
 *   POST /api/v1/events/batch    → Ingest a batch of events
 *   GET  /api/v1/events/health   → Health check
 *
 * WHY 202 ACCEPTED (not 200 OK)?
 *   HTTP 202 means "I received your request and will process it."
 *   This is the correct status for async processing  - we're not
 *   guaranteeing the event is aggregated by the time we respond.
 *   The client doesn't need to wait for aggregation to complete.
 *
 * RATE LIMITING NOTE:
 *   In production, you'd add rate limiting here (e.g., via a
 *   Spring filter or API gateway like Kong/Apigee). For this demo,
 *   backpressure is handled by the thread pool's CallerRunsPolicy.
 */
@RestController
@RequestMapping("/api/v1/events")
@CrossOrigin(origins = "*")  // Allow dashboard to call from any origin
public class EventController {

    private static final Logger log = LoggerFactory.getLogger(EventController.class);

    private final EventIngestionService ingestionService;

    public EventController(EventIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    /**
     * POST /api/v1/events
     *
     * Ingest a single ad event (impression or click).
     *
     * Example request body:
     * {
     *   "eventId": "evt-001",
     *   "eventType": "IMPRESSION",
     *   "publisherId": "pub-minecraft",
     *   "adUnitId": "ad-banner-top",
     *   "sessionId": "session-abc123",
     *   "timestamp": 1704067200000
     * }
     */
    @PostMapping
    public ResponseEntity<Map<String, String>> ingestEvent(@Valid @RequestBody AdEvent event) {
        log.debug("Received event: {} type={} publisher={}",
                event.eventId(), event.eventType(), event.publisherId());

        ingestionService.ingest(event);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)  // ← 202: accepted for processing
                .body(Map.of(
                        "status", "accepted",
                        "eventId", event.eventId(),
                        "message", "Event queued for processing"
                ));
    }

    /**
     * POST /api/v1/events/batch
     *
     * Ingest multiple events in one request.
     * WHY: Reduces HTTP overhead by 1000x for bulk ingestion.
     * JMeter uses this endpoint for load testing.
     */
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> ingestBatch(@Valid @RequestBody List<AdEvent> events) {
        log.debug("Received batch of {} events", events.size());

        ingestionService.ingestBatch(events);

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(Map.of(
                        "status", "accepted",
                        "count", events.size(),
                        "message", "Batch queued for processing"
                ));
    }

    /**
     * GET /api/v1/events/health
     *
     * Simple health check  - used by Kubernetes liveness/readiness probes.
     * If this returns non-200, K8s will restart the pod.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "healthy",
                "service", "ad-events-service",
                "totalProcessed", ingestionService.getTotalEventsProcessed(),
                "impressions", ingestionService.getTotalImpressions(),
                "clicks", ingestionService.getTotalClicks()
        ));
    }
}
