-- =============================================================================
-- MoovPark — Migration: event_registrations table
-- Target DB: SQL Server
-- =============================================================================

IF NOT EXISTS (SELECT 1 FROM sys.tables WHERE name = 'event_registrations')
BEGIN
    CREATE TABLE event_registrations (
        id                  INT IDENTITY(1,1) PRIMARY KEY,
        event_id            INT             NOT NULL,
        partner_id          INT             NOT NULL,
        customer_name       NVARCHAR(255)   NOT NULL,
        customer_phone      VARCHAR(50)     NOT NULL,
        customer_email      VARCHAR(255)    NULL,
        number_of_people    INT             NOT NULL DEFAULT 1,
        notes               NVARCHAR(MAX)   NULL,
        status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
        rejection_reason    NVARCHAR(500)   NULL,
        created_at          DATETIME2       NULL,
        updated_at          DATETIME2       NULL,
        CONSTRAINT FK_event_reg_event FOREIGN KEY (event_id) REFERENCES events(id),
        CONSTRAINT FK_event_reg_partner FOREIGN KEY (partner_id) REFERENCES partners(id),
        CONSTRAINT CK_event_reg_status
            CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED')),
        CONSTRAINT CK_event_reg_people CHECK (number_of_people BETWEEN 1 AND 10)
    );

    -- Hot path: admin filter by partner + status (PENDING needs attention).
    CREATE INDEX IX_event_reg_partner_status_created
        ON event_registrations(partner_id, status, created_at DESC);

    -- Detail view: registrations cho 1 event.
    CREATE INDEX IX_event_reg_event
        ON event_registrations(event_id, created_at DESC);
END;
GO

-- ROLLBACK
-- DROP TABLE IF EXISTS event_registrations;
