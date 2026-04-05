package com.xboxads.eventservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.xboxads.eventservice.model.AdEvent;
import com.xboxads.eventservice.model.EventType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the Event Controller.
 *
 * These tests verify the full request → ingestion → response flow
 * using Spring's MockMvc (no actual HTTP server needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class EventControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("POST /api/v1/events → should accept a valid impression event (202)")
    void shouldAcceptImpressionEvent() throws Exception {
        AdEvent event = new AdEvent(
                "evt-test-001", EventType.IMPRESSION,
                "pub-halo", "ad-banner-top",
                "session-test-001", System.currentTimeMillis()
        );

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("accepted"))
                .andExpect(jsonPath("$.eventId").value("evt-test-001"));
    }

    @Test
    @DisplayName("POST /api/v1/events → should accept a valid click event (202)")
    void shouldAcceptClickEvent() throws Exception {
        AdEvent event = new AdEvent(
                "evt-test-002", EventType.CLICK,
                "pub-minecraft", "ad-rewarded-video",
                "session-test-002", System.currentTimeMillis()
        );

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(event)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("accepted"));
    }

    @Test
    @DisplayName("POST /api/v1/events/batch → should accept a batch of events (202)")
    void shouldAcceptBatchEvents() throws Exception {
        List<AdEvent> events = List.of(
                new AdEvent("evt-batch-001", EventType.IMPRESSION, "pub-forza", "ad-banner-top", "session-b1", System.currentTimeMillis()),
                new AdEvent("evt-batch-002", EventType.CLICK, "pub-forza", "ad-banner-top", "session-b1", System.currentTimeMillis()),
                new AdEvent("evt-batch-003", EventType.IMPRESSION, "pub-halo", "ad-interstitial", "session-b2", System.currentTimeMillis())
        );

        mockMvc.perform(post("/api/v1/events/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(events)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    @DisplayName("GET /api/v1/events/health → should return healthy status (200)")
    void shouldReturnHealthy() throws Exception {
        mockMvc.perform(get("/api/v1/events/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("healthy"))
                .andExpect(jsonPath("$.service").value("ad-events-service"));
    }

    @Test
    @DisplayName("GET /api/v1/metrics → should return metrics snapshot (200)")
    void shouldReturnMetrics() throws Exception {
        // First, send some events so metrics have data
        AdEvent impression = new AdEvent(
                "evt-metric-001", EventType.IMPRESSION,
                "pub-starfield", "ad-native-feed",
                "session-m1", System.currentTimeMillis()
        );
        mockMvc.perform(post("/api/v1/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(impression)));

        // Then check metrics
        mockMvc.perform(get("/api/v1/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalImpressions").exists())
                .andExpect(jsonPath("$.totalClicks").exists())
                .andExpect(jsonPath("$.overallCtr").exists())
                .andExpect(jsonPath("$.eventsPerSecond").exists());
    }

    @Test
    @DisplayName("POST /api/v1/events → should reject event with missing fields (400)")
    void shouldRejectInvalidEvent() throws Exception {
        // Missing required fields
        String invalidJson = "{\"eventId\": \"evt-bad\"}";

        mockMvc.perform(post("/api/v1/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
    }
}
