package com.xboxads.eventservice.service;

import com.xboxads.eventservice.model.AdEvent;
import com.xboxads.eventservice.model.EventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the Event Ingestion Service.
 *
 * Verifies:
 *   - Single event ingestion updates counters correctly
 *   - Batch ingestion processes all events
 *   - Concurrent ingestion is thread-safe (the critical test)
 */
@SpringBootTest
class EventIngestionServiceTest {

    @Autowired
    private EventIngestionService ingestionService;

    @Autowired
    private EventAggregationService aggregationService;

    @Test
    @DisplayName("Should correctly count impressions and clicks")
    void shouldCountEvents() {
        long initialImpressions = ingestionService.getTotalImpressions();
        long initialClicks = ingestionService.getTotalClicks();

        ingestionService.ingest(createEvent("evt-1", EventType.IMPRESSION));
        ingestionService.ingest(createEvent("evt-2", EventType.IMPRESSION));
        ingestionService.ingest(createEvent("evt-3", EventType.CLICK));

        assertEquals(initialImpressions + 2, ingestionService.getTotalImpressions());
        assertEquals(initialClicks + 1, ingestionService.getTotalClicks());
    }

    @Test
    @DisplayName("Should process batch of events")
    void shouldProcessBatch() {
        long initialTotal = ingestionService.getTotalEventsProcessed();

        List<AdEvent> batch = List.of(
                createEvent("evt-b1", EventType.IMPRESSION),
                createEvent("evt-b2", EventType.CLICK),
                createEvent("evt-b3", EventType.IMPRESSION),
                createEvent("evt-b4", EventType.IMPRESSION),
                createEvent("evt-b5", EventType.CLICK)
        );

        ingestionService.ingestBatch(batch);

        assertEquals(initialTotal + 5, ingestionService.getTotalEventsProcessed());
    }

    @Test
    @DisplayName("Should be thread-safe under concurrent writes")
    void shouldBeThreadSafeUnderConcurrency() throws InterruptedException {
        /**
         * This is the MOST IMPORTANT test in the project.
         *
         * We spawn 10 threads, each sending 1000 events simultaneously.
         * If our atomic counters and concurrent collections work correctly,
         * the final count should be exactly 10,000  - no lost events.
         *
         * If we used synchronized HashMap or regular long counters,
         * this test would fail intermittently (race condition).
         */
        long initialTotal = ingestionService.getTotalEventsProcessed();
        int threadCount = 10;
        int eventsPerThread = 1000;
        int expectedTotal = threadCount * eventsPerThread;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int threadNum = t;
            executor.submit(() -> {
                try {
                    for (int i = 0; i < eventsPerThread; i++) {
                        EventType type = i % 5 == 0 ? EventType.CLICK : EventType.IMPRESSION;
                        ingestionService.ingest(createEvent(
                                "evt-concurrent-" + threadNum + "-" + i, type));
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        assertEquals(initialTotal + expectedTotal, ingestionService.getTotalEventsProcessed(),
                "All " + expectedTotal + " events should be counted  - no events lost to race conditions");
    }

    @Test
    @DisplayName("Aggregation service should compute correct CTR")
    void shouldComputeCorrectCtr() {
        // Send known ratio: 80 impressions, 20 clicks = 25% CTR
        // Using a unique publisher to isolate from other tests
        String publisher = "pub-test-ctr-" + System.currentTimeMillis();

        IntStream.range(0, 80).forEach(i ->
                ingestionService.ingest(new AdEvent(
                        "evt-ctr-imp-" + i, EventType.IMPRESSION,
                        publisher, "ad-test", "session-ctr", System.currentTimeMillis()
                ))
        );
        IntStream.range(0, 20).forEach(i ->
                ingestionService.ingest(new AdEvent(
                        "evt-ctr-clk-" + i, EventType.CLICK,
                        publisher, "ad-test", "session-ctr", System.currentTimeMillis()
                ))
        );

        var metrics = aggregationService.getMetricsSnapshot();
        Double publisherCtr = metrics.ctrByPublisher().get(publisher);

        assertNotNull(publisherCtr, "Publisher should have CTR data");
        assertEquals(25.0, publisherCtr, 0.1,
                "CTR should be ~25% (20 clicks / 80 impressions)");
    }

    private AdEvent createEvent(String eventId, EventType type) {
        return AdEvent.withCurrentTime(eventId, type, "pub-test", "ad-test", "session-test");
    }
}
