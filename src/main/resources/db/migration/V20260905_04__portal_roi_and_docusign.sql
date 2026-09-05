-- Versioned ROI assumptions and immutable investor scenarios.
CREATE TABLE portal_roi_assumption_sets (
    id BIGSERIAL PRIMARY KEY,
    product_line VARCHAR(32) NOT NULL,
    model_key VARCHAR(20) NOT NULL,
    country VARCHAR(2) NOT NULL DEFAULT '*',
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    version INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    config_json TEXT NOT NULL,
    approved_by VARCHAR(150),
    approved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_portal_roi_assumption UNIQUE (product_line, model_key, country, version)
);

CREATE INDEX idx_portal_roi_assumption_lookup
    ON portal_roi_assumption_sets(product_line, model_key, country, active, version DESC);

CREATE TABLE portal_roi_scenarios (
    id BIGSERIAL PRIMARY KEY,
    investment_id INTEGER NOT NULL REFERENCES investments(id) ON DELETE CASCADE,
    assumption_set_id BIGINT NOT NULL REFERENCES portal_roi_assumption_sets(id),
    name VARCHAR(150) NOT NULL,
    outlook VARCHAR(16) NOT NULL,
    input_json TEXT NOT NULL,
    result_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_portal_roi_scenario_investment
    ON portal_roi_scenarios(investment_id, created_at DESC);

-- Defaults reproduce the calculators that were previously hardcoded in the frontend.
-- approved_* deliberately remains NULL until Finance formally signs off the numbers.
INSERT INTO portal_roi_assumption_sets(product_line, model_key, country, currency, version, config_json)
VALUES
('MOOVPARK_LICENSING', 'STANDARD', '*', 'USD', 1,
 '{"exchangeRate":1.35,"licensingFee":10000,"setupFee":1000,"depositMonths":3,"fitoutPerSqm":235,"utilitiesPerSqm":3,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.03,"cogsFnbRate":0.35,"defaultArea":300,"defaultRent":35,"defaultAvgTicket":12,"defaultDailyVisitors":100,"defaultFnbConversionPct":50,"defaultAvgFnbSpend":5,"defaultPayroll":3500,"defaultWorkingCapital":12000,"defaultClassesRevenue":2500}'),
('MOOVPARK_LICENSING', 'FLAGSHIP', '*', 'USD', 1,
 '{"exchangeRate":1.35,"licensingFee":10000,"setupFee":1000,"depositMonths":3,"fitoutPerSqm":235,"utilitiesPerSqm":3,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.03,"cogsFnbRate":0.35,"defaultArea":900,"defaultRent":35,"defaultAvgTicket":14,"defaultDailyVisitors":175,"defaultFnbConversionPct":55,"defaultAvgFnbSpend":6,"defaultPayroll":8000,"defaultWorkingCapital":30000,"defaultClassesRevenue":6000}'),
('MOOVPARK_LICENSING', 'RESORT', '*', 'USD', 1,
 '{"exchangeRate":1.35,"licensingFee":10000,"setupFee":1000,"depositMonths":3,"fitoutPerSqm":235,"utilitiesPerSqm":3,"royaltyRate":0.05,"saasFeeAnnual":1200,"marketingRate":0.03,"cogsFnbRate":0.35,"defaultArea":600,"defaultRent":35,"defaultAvgTicket":14,"defaultDailyVisitors":140,"defaultFnbConversionPct":60,"defaultAvgFnbSpend":7,"defaultPayroll":5500,"defaultWorkingCapital":20000,"defaultClassesRevenue":3500}'),
('MOOVOS_FRANCHISE', 'SOFTWARE', '*', 'USD', 1,
 '{"staffReducedPerCenter":1.5,"avgStaffSalary":500,"affiliateReferralRate":0.08,"platformBaseFeePerCenter":150,"platformFeePerStudent":1.5,"licensingFeePerCenter":2000,"defaultExistingCenters":3,"defaultStudentsPerCenter":150,"defaultAvgTuition":60}');

ALTER TABLE investments
    ADD COLUMN docusign_envelope_id VARCHAR(64),
    ADD COLUMN docusign_status VARCHAR(32),
    ADD COLUMN docusign_sent_at TIMESTAMP,
    ADD COLUMN docusign_completed_at TIMESTAMP,
    ADD COLUMN docusign_document_url VARCHAR(500),
    ADD COLUMN docusign_certificate_url VARCHAR(500);

CREATE UNIQUE INDEX uq_investments_docusign_envelope
    ON investments(docusign_envelope_id) WHERE docusign_envelope_id IS NOT NULL;
