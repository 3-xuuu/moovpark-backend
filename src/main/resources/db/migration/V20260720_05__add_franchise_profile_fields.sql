-- Hồ sơ doanh nghiệp nhánh MoovOS Franchise (mục 4.1/Trang 4, kế hoạch portal).
-- Nullable — nhánh Licensing không dùng các cột này.
ALTER TABLE investments
  ADD COLUMN business_license_no VARCHAR(64),
  ADD COLUMN bank_account_info   TEXT,
  ADD COLUMN active_branch_count INT,
  ADD COLUMN training_programs   TEXT,  -- JSON: string[]
  ADD COLUMN expansion_roadmap   TEXT;  -- JSON: [{year, targetBranches, market}]
