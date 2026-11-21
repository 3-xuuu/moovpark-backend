-- V186: ảnh đại diện gia sư (docs/TALENT_PLAN.md Phase 2a "còn lại"). Chỉ hiện công khai khi hồ sơ công khai (cùng luật với tên).
ALTER TABLE talent_profiles ADD COLUMN avatar_url text;
