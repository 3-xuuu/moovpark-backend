-- V83.3: check-out của giáo viên. check_ins đã có giờ check-in; thêm giờ check-out để biết giờ dạy thực tế (giáo viên trả theo giờ,
-- đối chiếu với phí Talent và lương theo buổi). Giờ do máy chủ ghi theo múi giờ trung tâm, nullable vì buổi cũ chưa có check-out.
ALTER TABLE check_ins ADD COLUMN IF NOT EXISTS check_out_time timestamp without time zone;

COMMENT ON COLUMN check_ins.check_out_time IS
    'Giờ giáo viên check-out (giờ máy chủ ghi, múi giờ trung tâm). NULL = chưa check-out hoặc buổi trước V99.';
