-- Gantt timeline 2026-2030 cho nhánh MoovPark Center Licensing (mục 8, kế hoạch portal).
-- Mốc: Khảo sát mặt bằng → Thiết kế 3D → Thi công → Lắp đặt hệ thống → Khai trương.
-- Ngày mặc định do BE auto-seed khi investor lần đầu xem trang timeline (không hardcode ở FE);
-- quản trị viên chỉnh tay sau qua bảng này — chưa có UI admin, cần bổ sung ở đợt sau.
CREATE TABLE investment_timeline_milestones (
  id BIGSERIAL PRIMARY KEY,
  investment_id INT NOT NULL REFERENCES investments(id) ON DELETE CASCADE,
  milestone_key VARCHAR(32) NOT NULL,
  sort_order INT NOT NULL,
  planned_start DATE,
  planned_end DATE,
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  created_at TIMESTAMP NOT NULL DEFAULT now(),
  updated_at TIMESTAMP,
  CONSTRAINT uq_investment_milestone UNIQUE (investment_id, milestone_key)
);

CREATE INDEX idx_timeline_milestones_investment ON investment_timeline_milestones(investment_id);
