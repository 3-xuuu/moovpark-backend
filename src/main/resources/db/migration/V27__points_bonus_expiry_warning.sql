-- Ví điểm W5: báo chủ ví trước khi lô điểm thưởng hết hạn (docs/WALLET_POINTS_PLAN.md §4.3, §7.9).
-- WHY một cột trên lô thay vì "cửa sổ đúng 7 ngày": job lỡ một đêm (deploy, sập) vẫn báo bù ở lần
-- chạy sau, và chạy hai lần trong ngày không báo trùng.
ALTER TABLE point_bonus_lots ADD COLUMN expiry_warned_at timestamp;

CREATE INDEX idx_point_bonus_lots_expiry_warning
    ON point_bonus_lots (expires_at)
    WHERE remaining_points > 0 AND expiry_warned_at IS NULL;
