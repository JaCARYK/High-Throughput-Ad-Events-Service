package com.xboxads.eventservice.model;

/**
 * The two core event types in any ad-serving system.
 *
 * IMPRESSION → An ad was shown to a player (the ad tile rendered on screen).
 * CLICK      → The player interacted with the ad (selected it, opened it).
 *
 * WHY ONLY TWO?
 *   In real ad platforms you'd also track VIEWABLE_IMPRESSION, VIDEO_START,
 *   VIDEO_COMPLETE, CONVERSION, etc. We keep it to two here to focus on the
 *   core ingest → aggregate → analyze pipeline without over-complicating the model.
 *   The CTR (Click-Through Rate) = clicks / impressions  - the fundamental
 *   health metric for any ad monetization platform.
 */
public enum EventType {
    IMPRESSION,
    CLICK
}
