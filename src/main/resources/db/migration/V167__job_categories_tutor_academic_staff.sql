-- TALENT_PLAN B17: thêm "Gia sư" và "Giáo vụ" — hai nhóm người dùng chính của talent nhưng thiếu trong seed V20260804_01.
-- Cùng khối ACADEMIC_TRAINING. Gia sư đi pool giáo viên (track TEACHER, như Giáo viên/Trợ giảng). Giáo vụ là nhân viên học vụ
-- (track STAFF, quyền ACADEMIC như "Chuyên gia R&D chương trình").
-- ON CONFLICT DO NOTHING: DB mới dựng từ baseline không có dữ liệu seed cũ; DB đã có dòng trùng code/slug thì bỏ qua.
INSERT INTO job_categories (group_code, code, slug, name, name_i18n, track, default_staff_role, needs_system_account, sort_order) VALUES
('ACADEMIC_TRAINING', 'TUTOR', 'gia-su', 'Gia sư',
 '{"vi":"Gia sư","en":"Tutor","zh":"家教","th":"ครูสอนพิเศษ","id":"Guru Les Privat","ms":"Tutor","es":"Tutor","fr":"Professeur particulier"}',
 'TEACHER', NULL, TRUE, 15),
('ACADEMIC_TRAINING', 'ACADEMIC_COORDINATOR', 'giao-vu', 'Giáo vụ',
 '{"vi":"Giáo vụ","en":"Academic Coordinator","zh":"教务专员","th":"เจ้าหน้าที่ฝ่ายวิชาการ","id":"Staf Administrasi Akademik","ms":"Penyelaras Akademik","es":"Coordinador académico","fr":"Coordinateur pédagogique"}',
 'STAFF', 'ACADEMIC', TRUE, 45)
ON CONFLICT DO NOTHING;
