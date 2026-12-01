package com.pmtflow.ledger.domain;

/**
 * The type of ledger entry produced by a ledger operation.
 * Every change to a distributor's balance produces exactly one entry of one type.
 */
public enum EntryType {
    /** Funds moved from available to held. Reversible. */
    HOLD,
    /** Held funds moved out of the ledger — the goods are dispatched. Terminal. */
    CAPTURE,
    /** Held funds moved back from held to available. Terminal. */
    RELEASE
}
