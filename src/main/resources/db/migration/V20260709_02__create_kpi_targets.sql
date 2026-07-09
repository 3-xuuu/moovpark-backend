-- Sales KPI targets (school-web Phase 3). Chỉ tiêu tháng cho từng SALES (hoặc
-- cả phòng khi staff_id NULL), so với actual roll-up từ leads + lead_stage_events.
-- PostgreSQL.

CREATE TABLE IF NOT EXISTS kpi_targets (
    id         SERIAL PRIMARY KEY,
    partner_id INTEGER       NOT NULL,
    -- SALES cụ thể; NULL = mục tiêu cả phòng.
    staff_id   INTEGER,
    -- Mốc tháng, luôn lưu ngày mùng 1 (yyyy-mm-01).
    period     DATE          NOT NULL,
    -- KpiMetric enum: WON_COUNT | REVENUE | CONVERT_RATE.
    metric     VARCHAR(20)   NOT NULL,
    target     NUMERIC(14,2) NOT NULL,
    created_at TIMESTAMP,
    updated_at TIMESTAMP
);

-- Một chỉ tiêu / (tenant, staff, tháng, metric). staff_id NULL (dept) để phân
-- biệt bằng partial index vì Postgres coi NULL là distinct trong UNIQUE thường.
CREATE UNIQUE INDEX IF NOT EXISTS ux_kpi_target_staff
    ON kpi_targets (partner_id, staff_id, period, metric)
    WHERE staff_id IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS ux_kpi_target_dept
    ON kpi_targets (partner_id, period, metric)
    WHERE staff_id IS NULL;
