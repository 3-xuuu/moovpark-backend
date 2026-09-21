-- =============================================================================
-- MoovPark — Migration: event_registrations table
-- Target DB: PostgreSQL
-- =============================================================================

CREATE TABLE IF NOT EXISTS event_registrations (
    id                  SERIAL PRIMARY KEY,
    event_id            INT             NOT NULL,
    partner_id          INT             NOT NULL,
    customer_name       VARCHAR(255)    NOT NULL,
    customer_phone      VARCHAR(50)     NOT NULL,
    customer_email      VARCHAR(255)    NULL,
    number_of_people    INT             NOT NULL DEFAULT 1,
    notes               TEXT            NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    rejection_reason    VARCHAR(500)    NULL,
    created_at          TIMESTAMP       NULL,
    updated_at          TIMESTAMP       NULL,
    CONSTRAINT fk_event_reg_event FOREIGN KEY (event_id) REFERENCES events(id),
    CONSTRAINT fk_event_reg_partner FOREIGN KEY (partner_id) REFERENCES partners(id),
    CONSTRAINT ck_event_reg_status
        CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_event_reg_people CHECK (number_of_people BETWEEN 1 AND 10)
);

-- Hot path: admin filter by partner + status (PENDING needs attention).
CREATE INDEX IF NOT EXISTS ix_event_reg_partner_status_created
    ON event_registrations(partner_id, status, created_at DESC);

-- Detail view: registrations cho 1 event.
CREATE INDEX IF NOT EXISTS ix_event_reg_event
    ON event_registrations(event_id, created_at DESC);

-- ROLLBACK
-- DROP TABLE IF EXISTS event_registrations;
