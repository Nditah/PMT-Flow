-- V2: Close the gaps left by V1 and seed the demo distributor.

-- ─────────────────────────────────────────────────────────────
-- Stock batches: authoritative depot inventory, needed by Phase 3
-- ─────────────────────────────────────────────────────────────
CREATE TABLE stock_batch (
    id         BIGSERIAL PRIMARY KEY,
    depot_code VARCHAR(16) NOT NULL,
    sku        VARCHAR(32) NOT NULL,
    batch_no   VARCHAR(32) NOT NULL,
    quantity   INT         NOT NULL CHECK (quantity >= 0),
    UNIQUE (depot_code, sku, batch_no)
);

-- ─────────────────────────────────────────────────────────────
-- Idempotency records: API-level deduplication, needed by Phase 4
-- ─────────────────────────────────────────────────────────────
CREATE TABLE idempotency_record (
    idempotency_key      VARCHAR(64) PRIMARY KEY,
    process_instance_key BIGINT      NOT NULL,
    order_reference      VARCHAR(64) NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ─────────────────────────────────────────────────────────────
-- Seed: a distributor with 100,000 NGN of available balance
-- ─────────────────────────────────────────────────────────────
INSERT INTO distributor_balance (distributor_id, currency, available, held, version)
VALUES ('dist-001', 'NGN', 100000.0000, 0, 0);

-- ─────────────────────────────────────────────────────────────
-- Seed: a starting stock batch so Phase 3 tests have something to reserve
-- ─────────────────────────────────────────────────────────────
INSERT INTO stock_batch (depot_code, sku, batch_no, quantity)
VALUES ('APAPA', 'SAE-15W40', 'BATCH-2026-001', 1000),
       ('APAPA', 'GREASE-LI', 'BATCH-2026-002', 500);