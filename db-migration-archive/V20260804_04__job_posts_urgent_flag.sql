-- Tag "Hot / Việc làm gấp" (spec Phần 4.1: card "Việc làm gấp / Việc làm mới
-- nhất" gắn nhãn "Hot"). Trung tâm tự đánh dấu lúc đăng/sửa tin — không suy
-- luận tự động (vd theo view_count) vì đó là quyết định marketing của trung
-- tâm, không phải chỉ số hệ thống đo được.
ALTER TABLE job_posts ADD COLUMN is_urgent BOOLEAN NOT NULL DEFAULT FALSE;
