-- =============================================================================
-- Moov AI — hạn mức credit theo gói (entitlement). Target DB: PostgreSQL
--
-- Chốt §14 câu 6 của docs/AI_SERVICE_PLAN.md: "AI chat cho gói nào?". Từ Phase 1
-- tới nay AiContextServiceImpl.getProfile() hardcode `aiEnabled=true,
-- aiMonthlyTurns=-1` → MỌI tenant dùng Moov AI không giới hạn, không tính tiền.
--
-- PHÂN CÔNG DỮ LIỆU (lệch có chủ đích so với AI_ADDON_PRICING_PLAN §3.2):
--   BE (bảng này)        = ENTITLEMENT — được cấp bao nhiêu credit/tháng.
--   ai-service (ai_credit_events) = CONSUMPTION — đã tiêu bao nhiêu.
--
--   Plan gốc định đặt cả sổ dư ở BE. Bỏ vì reserve/commit nằm trên ĐƯỜNG NÓNG của
--   mỗi lượt chat: đặt ở BE là thêm 2 round-trip mạng mỗi lượt, và commit hỏng sau
--   khi reserve thành công thì thành giao dịch phân tán treo. Để consumption cùng
--   DB với ai-service thì reserve/commit atomic trong 1 transaction, và khớp đúng
--   cách `aiMonthlyTurns` đang chạy (BE cấp số, ai-service tự đếm).
--
-- HAI TẦNG CẤP:
--   1. plan_limits.ai_monthly_credits  — mặc định theo GÓI, áp cho mọi tenant.
--   2. ai_addon_subscriptions          — GHI ĐÈ theo từng root: khách mua thêm
--      tier, hoặc sales thoả thuận riêng trong hợp đồng (SCALE-UP/COMPLEX).
-- =============================================================================

-- ---------------------------------------------------------------------------
-- 1. Hạn mức gồm sẵn theo gói
--
-- DEFAULT 0 = mặc định TẮT. Gói nào chưa khai báo thì không có AI, thay vì im
-- lặng phát credit cho một gói chưa ai cân nhắc. Bật là hành vi tường minh.
-- ---------------------------------------------------------------------------
ALTER TABLE plan_limits
    ADD COLUMN IF NOT EXISTS ai_monthly_credits integer NOT NULL DEFAULT 0;

COMMENT ON COLUMN plan_limits.ai_monthly_credits IS
    'Credit Moov AI cấp cho ví ROOT mỗi tháng. 0 = tắt AI. -1 = không giới hạn '
    '(chỉ dùng cho nội bộ/test, KHÔNG dùng cho gói bán). Cấp PHẲNG theo root, '
    'không nhân theo số chi nhánh — xem AI_ADDON_PRICING_PLAN §4.1.';

-- Seed theo bảng §4.1 (đã chốt 2026-09-16):
--   TRIAL           200    — one-time nếm thử (~180 lượt chat)
--   PROFESSIONAL  1.000    — phẳng, mọi quy mô. Giá vốn ~$0,16/tháng trên Qwen.
--   HYPER_LICENSING 20.000 — mặc định hợp đồng, sales ghi đè qua ai_addon_subscriptions.
UPDATE plan_limits pl SET ai_monthly_credits = 200, updated_at = NOW()
FROM subscription_plans sp WHERE sp.id = pl.plan_id AND sp.code = 'TRIAL';

UPDATE plan_limits pl SET ai_monthly_credits = 1000, updated_at = NOW()
FROM subscription_plans sp WHERE sp.id = pl.plan_id AND sp.code = 'PROFESSIONAL';

UPDATE plan_limits pl SET ai_monthly_credits = 20000, updated_at = NOW()
FROM subscription_plans sp WHERE sp.id = pl.plan_id AND sp.code = 'HYPER_LICENSING';

-- ---------------------------------------------------------------------------
-- 2. Ghi đè theo từng root (add-on đã mua, hoặc hợp đồng riêng)
--
-- WHY khoá theo root_partner_id mà KHÔNG phải subscription_id:
--   COMPLEX được CẤP PHÁT chứ không mua gói (role-config.ts:391) → không hề có
--   row subscription nào. Móc vào subscription_id thì mọi COMPLEX có 0 credit,
--   tức Moov AI chết với đúng nhóm khách đang dùng nó nhiều nhất hôm nay.
--
-- WHY UNIQUE(root_partner_id): mỗi root đúng 1 ví. Nhiều row đang hiệu lực cho
--   cùng root là câu hỏi "cái nào thắng" không có đáp án đúng — chặn ở schema
--   thay vì xử lý ở service.
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ai_addon_subscriptions (
    id                 SERIAL PRIMARY KEY,
    root_partner_id    INTEGER     NOT NULL UNIQUE REFERENCES partners (id) ON DELETE CASCADE,

    -- 'ADDON_TIER' = khách tự mua qua checkout · 'CONTRACT' = sales set tay
    -- (SCALE-UP/COMPLEX). Tách ra để báo cáo doanh thu không gộp nhầm hai loại.
    source             VARCHAR(16) NOT NULL,
    -- AI_STARTER | AI_GROWTH | AI_SCALE. NULL khi source='CONTRACT'.
    tier               VARCHAR(32),

    -- CỘNG THÊM vào plan_limits.ai_monthly_credits, không thay thế — khách mua
    -- add-on vẫn giữ phần gồm sẵn trong gói (§4.2).
    monthly_credits    INTEGER     NOT NULL CHECK (monthly_credits >= 0),

    status             VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    -- NULL = không hết hạn (hợp đồng). Quá hạn thì ngừng cộng, không xoá row:
    -- còn giữ được dấu vết khách từng mua gì.
    current_period_end DATE,

    note               VARCHAR(255),
    created_at         TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMP,

    CONSTRAINT ai_addon_subscriptions_source_check
        CHECK (source IN ('ADDON_TIER', 'CONTRACT')),
    CONSTRAINT ai_addon_subscriptions_status_check
        CHECK (status IN ('ACTIVE', 'CANCELLED', 'EXPIRED')),
    -- tier bắt buộc đi cùng ADDON_TIER và phải vắng mặt với CONTRACT: một row
    -- 'CONTRACT' mà mang tier sẽ làm báo cáo doanh thu đếm nhầm là đơn bán.
    CONSTRAINT ai_addon_subscriptions_tier_check
        CHECK ((source = 'ADDON_TIER' AND tier IS NOT NULL)
            OR (source = 'CONTRACT'   AND tier IS NULL))
);

-- Đường nóng: resolve entitlement mỗi lần ai-service gọi /profile.
CREATE INDEX IF NOT EXISTS ai_addon_subscriptions_active_idx
    ON ai_addon_subscriptions (root_partner_id, status);

-- ---------------------------------------------------------------------------
-- ROLLBACK
-- ---------------------------------------------------------------------------
-- DROP TABLE IF EXISTS ai_addon_subscriptions;
-- ALTER TABLE plan_limits DROP COLUMN IF EXISTS ai_monthly_credits;
