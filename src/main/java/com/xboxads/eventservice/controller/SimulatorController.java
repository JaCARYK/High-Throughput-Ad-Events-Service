package com.xboxads.eventservice.controller;

import com.xboxads.eventservice.model.AdEvent;
import com.xboxads.eventservice.model.EventType;
import com.xboxads.eventservice.service.EventIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * ── Event Simulator Controller ───────────────────────────────────
 *
 * Generates fake ad events so you can see the dashboard in action
 * WITHOUT needing JMeter or curl commands.
 *
 * This is purely for DEMO purposes  - hit "Start Simulation" on the
 * dashboard and watch the metrics light up in real-time.
 *
 * The simulator creates realistic-looking events with:
 *   - Multiple publisher IDs (simulating different game studios)
 *   - ~85% impressions, ~15% clicks (realistic CTR around 15% for demo visibility)
 *   - Random ad unit IDs and session IDs
 */
@RestController
@RequestMapping("/api/v1/simulator")
@CrossOrigin(origins = "*")
public class SimulatorController {

    private static final Logger log = LoggerFactory.getLogger(SimulatorController.class);

    private static final String[] PUBLISHERS = {
            "pub-minecraft", "pub-halo", "pub-forza", "pub-starfield",
            "pub-seaofthieves", "pub-grounded", "pub-fable"
    };
    private static final String[] AD_UNITS = {
            "ad-banner-top", "ad-interstitial", "ad-rewarded-video",
            "ad-native-feed", "ad-overlay"
    };

    private final EventIngestionService ingestionService;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private ScheduledFuture<?> simulationTask;

    public SimulatorController(EventIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    /**
     * POST /api/v1/simulator/start?eventsPerSecond=100
     *
     * Starts generating simulated events at the given rate.
     */
    @PostMapping("/start")
    public ResponseEntity<Map<String, Object>> startSimulation(
            @RequestParam(defaultValue = "100") int eventsPerSecond) {

        if (running.get()) {
            return ResponseEntity.ok(Map.of(
                    "status", "already_running",
                    "message", "Simulation is already running. Stop it first."
            ));
        }

        running.set(true);
        long intervalMicros = 1_000_000L / Math.max(1, eventsPerSecond);

        simulationTask = scheduler.scheduleAtFixedRate(() -> {
            try {
                generateRandomEvent();
            } catch (Exception e) {
                log.error("Simulation error", e);
            }
        }, 0, intervalMicros, TimeUnit.MICROSECONDS);

        log.info("Simulation started at {} events/sec", eventsPerSecond);

        return ResponseEntity.ok(Map.of(
                "status", "started",
                "eventsPerSecond", eventsPerSecond,
                "message", "Simulation started. Watch the dashboard!"
        ));
    }

    /**
     * POST /api/v1/simulator/stop
     *
     * Stops the event simulation.
     */
    @PostMapping("/stop")
    public ResponseEntity<Map<String, Object>> stopSimulation() {
        if (!running.get()) {
            return ResponseEntity.ok(Map.of(
                    "status", "not_running",
                    "message", "No simulation is currently running."
            ));
        }

        running.set(false);
        if (simulationTask != null) {
            simulationTask.cancel(false);
        }

        log.info("Simulation stopped");

        return ResponseEntity.ok(Map.of(
                "status", "stopped",
                "message", "Simulation stopped."
        ));
    }

    /**
     * GET /api/v1/simulator/status
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(Map.of(
                "running", running.get()
        ));
    }

    private void generateRandomEvent() {
        String eventId = "evt-" + UUID.randomUUID().toString().substring(0, 8);
        String publisher = PUBLISHERS[(int) (Math.random() * PUBLISHERS.length)];
        String adUnit = AD_UNITS[(int) (Math.random() * AD_UNITS.length)];
        String sessionId = "session-" + UUID.randomUUID().toString().substring(0, 6);

        // ~85% impressions, ~15% clicks → CTR around 15% (visible on dashboard)
        EventType type = Math.random() < 0.85 ? EventType.IMPRESSION : EventType.CLICK;

        AdEvent event = AdEvent.withCurrentTime(eventId, type, publisher, adUnit, sessionId);
        ingestionService.ingest(event);
    }
}
