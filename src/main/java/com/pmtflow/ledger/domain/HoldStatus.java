package com.pmtflow.ledger.domain;

/**
 * Lifecycle of a funds hold. Transitions are one-way:
 *
 *   HELD ──▶ CAPTURED
 *    └────▶ RELEASED
 *
 * A hold is never re-opened. This is the invariant that makes
 * compensation safe to replay.
 */
public enum HoldStatus {
    HELD,
    CAPTURED,
    RELEASED
}