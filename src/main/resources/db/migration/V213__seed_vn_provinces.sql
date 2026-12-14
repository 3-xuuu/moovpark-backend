-- Bảo đảm 34 tỉnh/thành mới có mặt trong crm_subdivisions kèm slug cho landing /viec-lam-tai-{slug}.
-- Production đã áp V104.13 nhưng bảng rỗng (catalog trả provinces = []), nên V212 chỉ gán slug cho 0 dòng.
-- Idempotent: dòng đã có thì chỉ bổ sung slug còn thiếu, không đổi tên/alias/active đang dùng.
INSERT INTO crm_subdivisions (country, code, name, aliases, slug) VALUES
('VN', 'HA-NOI', 'Hà Nội', '{Hanoi,"Thủ đô Hà Nội"}', 'ha-noi'),
('VN', 'HUE', 'Huế', '{"Thừa Thiên Huế","Thua Thien Hue","TP Huế"}', 'hue'),
('VN', 'LAI-CHAU', 'Lai Châu', '{}', 'lai-chau'),
('VN', 'DIEN-BIEN', 'Điện Biên', '{}', 'dien-bien'),
('VN', 'SON-LA', 'Sơn La', '{}', 'son-la'),
('VN', 'LANG-SON', 'Lạng Sơn', '{}', 'lang-son'),
('VN', 'QUANG-NINH', 'Quảng Ninh', '{}', 'quang-ninh'),
('VN', 'THANH-HOA', 'Thanh Hóa', '{"Thanh Hoá"}', 'thanh-hoa'),
('VN', 'NGHE-AN', 'Nghệ An', '{}', 'nghe-an'),
('VN', 'HA-TINH', 'Hà Tĩnh', '{}', 'ha-tinh'),
('VN', 'CAO-BANG', 'Cao Bằng', '{}', 'cao-bang'),
('VN', 'TUYEN-QUANG', 'Tuyên Quang', '{"Hà Giang"}', 'tuyen-quang'),
('VN', 'LAO-CAI', 'Lào Cai', '{"Yên Bái"}', 'lao-cai'),
('VN', 'THAI-NGUYEN', 'Thái Nguyên', '{"Bắc Kạn","Bắc Cạn"}', 'thai-nguyen'),
('VN', 'PHU-THO', 'Phú Thọ', '{"Vĩnh Phúc","Hòa Bình","Hoà Bình"}', 'phu-tho'),
('VN', 'BAC-NINH', 'Bắc Ninh', '{"Bắc Giang"}', 'bac-ninh'),
('VN', 'HUNG-YEN', 'Hưng Yên', '{"Thái Bình"}', 'hung-yen'),
('VN', 'HAI-PHONG', 'Hải Phòng', '{"Hải Dương","TP Hải Phòng"}', 'hai-phong'),
('VN', 'NINH-BINH', 'Ninh Bình', '{"Hà Nam","Nam Định"}', 'ninh-binh'),
('VN', 'QUANG-TRI', 'Quảng Trị', '{"Quảng Bình"}', 'quang-tri'),
('VN', 'DA-NANG', 'Đà Nẵng', '{"Quảng Nam","TP Đà Nẵng"}', 'da-nang'),
('VN', 'QUANG-NGAI', 'Quảng Ngãi', '{"Kon Tum","Kontum"}', 'quang-ngai'),
('VN', 'GIA-LAI', 'Gia Lai', '{"Bình Định","Quy Nhơn"}', 'gia-lai'),
('VN', 'KHANH-HOA', 'Khánh Hòa', '{"Khánh Hoà","Ninh Thuận","Nha Trang"}', 'khanh-hoa'),
('VN', 'LAM-DONG', 'Lâm Đồng', '{"Đắk Nông","Đăk Nông","Bình Thuận","Đà Lạt"}', 'lam-dong'),
('VN', 'DAK-LAK', 'Đắk Lắk', '{"Đăk Lăk","Phú Yên","Buôn Ma Thuột"}', 'dak-lak'),
('VN', 'HO-CHI-MINH', 'Hồ Chí Minh', '{"TP Hồ Chí Minh","TP HCM","TPHCM","HCM","HCMC","Ho Chi Minh City","Sài Gòn","Saigon","Bình Dương","Bà Rịa - Vũng Tàu","Bà Rịa Vũng Tàu","Vũng Tàu"}', 'ho-chi-minh'),
('VN', 'DONG-NAI', 'Đồng Nai', '{"Bình Phước"}', 'dong-nai'),
('VN', 'TAY-NINH', 'Tây Ninh', '{"Long An"}', 'tay-ninh'),
('VN', 'CAN-THO', 'Cần Thơ', '{"Sóc Trăng","Hậu Giang","TP Cần Thơ"}', 'can-tho'),
('VN', 'VINH-LONG', 'Vĩnh Long', '{"Bến Tre","Trà Vinh"}', 'vinh-long'),
('VN', 'DONG-THAP', 'Đồng Tháp', '{"Tiền Giang"}', 'dong-thap'),
('VN', 'CA-MAU', 'Cà Mau', '{"Bạc Liêu"}', 'ca-mau'),
('VN', 'AN-GIANG', 'An Giang', '{"Kiên Giang","Phú Quốc"}', 'an-giang')
ON CONFLICT (country, code) DO UPDATE
    SET slug = COALESCE(crm_subdivisions.slug, EXCLUDED.slug);

-- Tin đã backfill khi bảng tỉnh còn rỗng nên province_code = NULL. search_text là dữ liệu suy ra: xoá để
-- TalentJobBackfillRunner (chạy lúc khởi động, chỉ chọn tin search_text IS NULL) gán lại tỉnh cho các tin đó.
UPDATE job_posts SET search_text = NULL WHERE province_code IS NULL AND country = 'VN' AND province IS NOT NULL;
