-- V83.5: Phí Talent đi theo gia sư, không theo lớp. Mỗi lần Hired gia sư Talent (khi ví bật) mở một placement kể cả khi chưa
-- giao lớp; mọi buổi gia sư đó dạy ở trung tâm trong thời hạn tính phí đều bị tính 5% lương mỗi buổi. class_id chỉ còn là lớp
-- được giao lúc Hired (có thể không có).
ALTER TABLE talent_placements ALTER COLUMN class_id DROP NOT NULL;
