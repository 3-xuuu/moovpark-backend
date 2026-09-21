-- "Da xem" cho ho so ung tuyen — kanban dong nhieu tin khong con cach nao biet
-- da luot qua card nao hay chua, dong tab mo lai la quen mat xem toi dau.
-- NULL = chua tung mo card nay lan nao.
ALTER TABLE job_applications ADD COLUMN viewed_at TIMESTAMP;
