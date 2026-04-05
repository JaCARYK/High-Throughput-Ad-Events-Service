package com.xboxads.eventservice.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * ── Core Event Model ──────────────────────────────────────────────
 *
 * Every ad interaction generates one of these events.
 * Think of it as: "User X saw ad Y from publisher Z at time T."
 *
 * DESIGN DECISIONS:
 *
 *   1. Why a record (not a class)?
 *      → Records are immutable by default. Ad events should never be
 *        mutated after creation  - they're append-only facts. Immutability
 *        also makes this safe for concurrent access without locks.
 *
 *   2. Why String IDs (not long/UUID)?
 *      → Real ad systems use opaque string IDs from upstream services
 *        (e.g., "pub-minecraft-12345"). We mirror that pattern here.
 *
 *   3. Why publisherId is a field?
 *      → In BigQuery, we CLUSTER on publisher_id for fast per-publisher
 *        aggregations (CTR by publisher). Having it as a top-level field
 *        makes that partitioning natural.
 *
 *   4. Why timestamp is a long (epoch millis)?
 *      → Avoids timezone ambiguity, sorts naturally, and maps directly
 *        to BigQuery's TIMESTAMP type via PARTITION on event_timestamp.
 */
public record AdEvent(

        @NotBlank(message = "eventId is required")
        String eventId,

        @NotNull(message = "eventType is required (IMPRESSION or CLICK)")
        EventType eventType,

        @NotBlank(message = "publisherId is required")
        String publisherId,

        @NotBlank(message = "adUnitId is required")
        String adUnitId,

        @NotBlank(message = "sessionId is required  - ties event to a player session")
        String sessionId,

        long timestamp
) {
    /**
     * Factory method that auto-generates the timestamp.
     * In production, the client would send the timestamp; this is a convenience
     * for testing and simulation.
     */
    public static AdEvent withCurrentTime(String eventId, EventType eventType,
                                          String publisherId, String adUnitId,
                                          String sessionId) {
        return new AdEvent(eventId, eventType, publisherId, adUnitId,
                sessionId, System.currentTimeMillis());
    }
}
