CREATE TABLE distributor_balance (
    id             BIGSERIAL PRIMARY KEY,
    distributor_id VARCHAR(64)   NOT NULL,
    currency       VARCHAR(3)    NOT NULL,
    available      NUMERIC(19,4) NOT NULL CHECK (available >= 0),
    held           NUMERIC(19,4) NOT NULL DEFAULT 0 CHECK (held >= 0),
    version        BIGINT        NOT NULL DEFAULT 0,
    UNIQUE (distributor_id, currency)
);

CREATE TABLE funds_hold (
    id             BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64)   NOT NULL UNIQUE,
    job_key        BIGINT        NOT NULL UNIQUE,        -- idempotency
    order_reference VARCHAR(64)  NOT NULL,
    distributor_id VARCHAR(64)   NOT NULL,
    currency       VARCHAR(3)    NOT NULL,
    amount         NUMERIC(19,4) NOT NULL,
    status         VARCHAR(16)   NOT NULL,               -- HELD, CAPTURED, RELEASED
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE ledger_entry (
    id             BIGSERIAL PRIMARY KEY,
    distributor_id VARCHAR(64)   NOT NULL,
    currency       VARCHAR(3)    NOT NULL,
    amount         NUMERIC(19,4) NOT NULL,
    entry_type     VARCHAR(16)   NOT NULL,               -- HOLD, CAPTURE, RELEASE
    order_reference VARCHAR(64)  NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE stock_reservation (
    id             BIGSERIAL PRIMARY KEY,
    job_key        BIGINT        NOT NULL UNIQUE,
    order_reference VARCHAR(64)  NOT NULL,
    depot_code     VARCHAR(16)   NOT NULL,
    sku            VARCHAR(32)   NOT NULL,
    batch_no       VARCHAR(32)   NOT NULL,
    quantity       INT           NOT NULL,
    status         VARCHAR(16)   NOT NULL,               -- RESERVED, RELEASED, CONSUMED
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE outbox_event (
    id             BIGSERIAL PRIMARY KEY,
    aggregate_id   VARCHAR(64)   NOT NULL,
    event_type     VARCHAR(64)   NOT NULL,
    payload        JSONB         NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON outbox_event (created_at) WHERE published_at IS NULL;