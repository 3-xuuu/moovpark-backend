-- Phase A (nền): thị trường, vùng và phân quyền dữ liệu CRM. Chỉ thêm cột nullable/có default và bảng mới để rollback an toàn.
-- Số V104_13 là tạm: kiểm flyway_schema_history trên prod trước khi merge.

-- Giám đốc nước/khu vực: một người phụ trách nhiều nước, thấy mọi khách của các nước đó.
ALTER TABLE staff_territories ADD COLUMN is_manager BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE crm_contacts ADD COLUMN subdivision_code VARCHAR(40);
-- Lúc khách được giao cho người phụ trách: gốc của hạn nhận lead và SLA ở các phase sau.
ALTER TABLE crm_contacts ADD COLUMN owner_assigned_at TIMESTAMP;

-- Backfill 1/4: tên nước (tiếng Anh và tiếng Việt, sinh từ tên hiển thị của JDK, khớp CrmCountries) và vài cách gọi quen thuộc
-- → ISO-2. So không phân biệt hoa thường, đã cắt khoảng trắng. Thiếu một nước thì khách nước đó bị đưa về VN (backfill 4/4).
UPDATE crm_contacts c SET country = m.cc
FROM (VALUES
    ('afghanistan', 'AF'), ('ai cập', 'EG'), ('albania', 'AL'), ('algeria', 'DZ'),
    ('america', 'US'), ('american samoa', 'AS'), ('andorra', 'AD'), ('angola', 'AO'),
    ('anguilla', 'AI'), ('antarctica', 'AQ'), ('antigua & barbuda', 'AG'), ('antigua và barbuda', 'AG'),
    ('argentina', 'AR'), ('armenia', 'AM'), ('aruba', 'AW'), ('australia', 'AU'),
    ('austria', 'AT'), ('azerbaijan', 'AZ'), ('ba lan', 'PL'), ('bahamas', 'BS'),
    ('bahrain', 'BH'), ('bangladesh', 'BD'), ('barbados', 'BB'), ('belarus', 'BY'),
    ('belgium', 'BE'), ('belize', 'BZ'), ('benin', 'BJ'), ('bermuda', 'BM'),
    ('bhutan', 'BT'), ('bolivia', 'BO'), ('bosnia & herzegovina', 'BA'), ('bosnia và herzegovina', 'BA'),
    ('botswana', 'BW'), ('bouvet island', 'BV'), ('brazil', 'BR'), ('british indian ocean territory', 'IO'),
    ('british virgin islands', 'VG'), ('brunei', 'BN'), ('bulgaria', 'BG'), ('burkina faso', 'BF'),
    ('burma', 'MM'), ('burundi', 'BI'), ('bắc macedonia', 'MK'), ('bỉ', 'BE'),
    ('bồ đào nha', 'PT'), ('ca-ri-bê hà lan', 'BQ'), ('cambodia', 'KH'), ('cameroon', 'CM'),
    ('campuchia', 'KH'), ('canada', 'CA'), ('cape verde', 'CV'), ('caribbean netherlands', 'BQ'),
    ('cayman islands', 'KY'), ('central african republic', 'CF'), ('chad', 'TD'), ('chile', 'CL'),
    ('china', 'CN'), ('christmas island', 'CX'), ('cocos (keeling) islands', 'CC'), ('colombia', 'CO'),
    ('comoros', 'KM'), ('congo - brazzaville', 'CG'), ('congo - kinshasa', 'CD'), ('cook islands', 'CK'),
    ('costa rica', 'CR'), ('croatia', 'HR'), ('cuba', 'CU'), ('curaçao', 'CW'),
    ('cyprus', 'CY'), ('czech republic', 'CZ'), ('czechia', 'CZ'), ('các tiểu vương quốc ả rập thống nhất', 'AE'),
    ('các tiểu đảo xa của hoa kỳ', 'UM'), ('côte d’ivoire', 'CI'), ('cộng hòa dominica', 'DO'), ('cộng hòa trung phi', 'CF'),
    ('denmark', 'DK'), ('djibouti', 'DJ'), ('dominica', 'DM'), ('dominican republic', 'DO'),
    ('ecuador', 'EC'), ('egypt', 'EG'), ('el salvador', 'SV'), ('england', 'GB'),
    ('equatorial guinea', 'GQ'), ('eritrea', 'ER'), ('estonia', 'EE'), ('eswatini', 'SZ'),
    ('ethiopia', 'ET'), ('falkland islands', 'FK'), ('faroe islands', 'FO'), ('fiji', 'FJ'),
    ('finland', 'FI'), ('france', 'FR'), ('french guiana', 'GF'), ('french polynesia', 'PF'),
    ('french southern territories', 'TF'), ('gabon', 'GA'), ('gambia', 'GM'), ('georgia', 'GE'),
    ('germany', 'DE'), ('ghana', 'GH'), ('gibraltar', 'GI'), ('great britain', 'GB'),
    ('greece', 'GR'), ('greenland', 'GL'), ('grenada', 'GD'), ('guadeloupe', 'GP'),
    ('guam', 'GU'), ('guatemala', 'GT'), ('guernsey', 'GG'), ('guiana thuộc pháp', 'GF'),
    ('guinea', 'GN'), ('guinea xích đạo', 'GQ'), ('guinea-bissau', 'GW'), ('guyana', 'GY'),
    ('haiti', 'HT'), ('heard & mcdonald islands', 'HM'), ('hoa kỳ', 'US'), ('holland', 'NL'),
    ('honduras', 'HN'), ('hong kong sar china', 'HK'), ('hungary', 'HU'), ('hy lạp', 'GR'),
    ('hà lan', 'NL'), ('hàn quốc', 'KR'), ('iceland', 'IS'), ('india', 'IN'),
    ('indonesia', 'ID'), ('iran', 'IR'), ('iraq', 'IQ'), ('ireland', 'IE'),
    ('isle of man', 'IM'), ('israel', 'IL'), ('italy', 'IT'), ('jamaica', 'JM'),
    ('japan', 'JP'), ('jersey', 'JE'), ('jordan', 'JO'), ('kazakhstan', 'KZ'),
    ('kenya', 'KE'), ('kiribati', 'KI'), ('korea', 'KR'), ('kuwait', 'KW'),
    ('kyrgyzstan', 'KG'), ('laos', 'LA'), ('latvia', 'LV'), ('lebanon', 'LB'),
    ('lesotho', 'LS'), ('li-băng', 'LB'), ('liberia', 'LR'), ('libya', 'LY'),
    ('liechtenstein', 'LI'), ('lithuania', 'LT'), ('litva', 'LT'), ('luxembourg', 'LU'),
    ('lào', 'LA'), ('lãnh thổ palestine', 'PS'), ('lãnh thổ phía nam thuộc pháp', 'TF'), ('lãnh thổ ấn độ dương thuộc anh', 'IO'),
    ('ma-rốc', 'MA'), ('macao sar china', 'MO'), ('madagascar', 'MG'), ('malawi', 'MW'),
    ('malaysia', 'MY'), ('maldives', 'MV'), ('mali', 'ML'), ('malta', 'MT'),
    ('marshall islands', 'MH'), ('martinique', 'MQ'), ('mauritania', 'MR'), ('mauritius', 'MU'),
    ('mayotte', 'YT'), ('mexico', 'MX'), ('micronesia', 'FM'), ('moldova', 'MD'),
    ('monaco', 'MC'), ('mongolia', 'MN'), ('montenegro', 'ME'), ('montserrat', 'MS'),
    ('morocco', 'MA'), ('mozambique', 'MZ'), ('myanmar (burma)', 'MM'), ('myanmar (miến điện)', 'MM'),
    ('mông cổ', 'MN'), ('na uy', 'NO'), ('nam cực', 'AQ'), ('nam georgia & quần đảo nam sandwich', 'GS'),
    ('nam phi', 'ZA'), ('nam sudan', 'SS'), ('namibia', 'NA'), ('nauru', 'NR'),
    ('nepal', 'NP'), ('netherlands', 'NL'), ('new caledonia', 'NC'), ('new zealand', 'NZ'),
    ('nga', 'RU'), ('nhật bản', 'JP'), ('nicaragua', 'NI'), ('niger', 'NE'),
    ('nigeria', 'NG'), ('niue', 'NU'), ('norfolk island', 'NF'), ('north korea', 'KP'),
    ('north macedonia', 'MK'), ('northern mariana islands', 'MP'), ('norway', 'NO'), ('oman', 'OM'),
    ('pakistan', 'PK'), ('palau', 'PW'), ('palestinian territories', 'PS'), ('panama', 'PA'),
    ('papua new guinea', 'PG'), ('paraguay', 'PY'), ('peru', 'PE'), ('philippines', 'PH'),
    ('pháp', 'FR'), ('phần lan', 'FI'), ('pitcairn islands', 'PN'), ('poland', 'PL'),
    ('polynesia thuộc pháp', 'PF'), ('portugal', 'PT'), ('puerto rico', 'PR'), ('qatar', 'QA'),
    ('quần đảo bắc mariana', 'MP'), ('quần đảo cayman', 'KY'), ('quần đảo cocos (keeling)', 'CC'), ('quần đảo cook', 'CK'),
    ('quần đảo falkland', 'FK'), ('quần đảo faroe', 'FO'), ('quần đảo heard và mcdonald', 'HM'), ('quần đảo marshall', 'MH'),
    ('quần đảo pitcairn', 'PN'), ('quần đảo solomon', 'SB'), ('quần đảo turks và caicos', 'TC'), ('quần đảo virgin thuộc anh', 'VG'),
    ('quần đảo virgin thuộc hoa kỳ', 'VI'), ('quần đảo åland', 'AX'), ('romania', 'RO'), ('russia', 'RU'),
    ('rwanda', 'RW'), ('réunion', 'RE'), ('saint pierre và miquelon', 'PM'), ('samoa', 'WS'),
    ('samoa thuộc mỹ', 'AS'), ('san marino', 'SM'), ('saudi arabia', 'SA'), ('senegal', 'SN'),
    ('serbia', 'RS'), ('seychelles', 'SC'), ('sierra leone', 'SL'), ('singapore', 'SG'),
    ('sint maarten', 'SX'), ('slovakia', 'SK'), ('slovenia', 'SI'), ('solomon islands', 'SB'),
    ('somalia', 'SO'), ('south africa', 'ZA'), ('south georgia & south sandwich islands', 'GS'), ('south korea', 'KR'),
    ('south sudan', 'SS'), ('spain', 'ES'), ('sri lanka', 'LK'), ('st. barthélemy', 'BL'),
    ('st. helena', 'SH'), ('st. kitts & nevis', 'KN'), ('st. kitts và nevis', 'KN'), ('st. lucia', 'LC'),
    ('st. martin', 'MF'), ('st. pierre & miquelon', 'PM'), ('st. vincent & grenadines', 'VC'), ('st. vincent và grenadines', 'VC'),
    ('sudan', 'SD'), ('suriname', 'SR'), ('svalbard & jan mayen', 'SJ'), ('svalbard và jan mayen', 'SJ'),
    ('sweden', 'SE'), ('switzerland', 'CH'), ('syria', 'SY'), ('são tomé & príncipe', 'ST'),
    ('são tomé và príncipe', 'ST'), ('séc', 'CZ'), ('síp', 'CY'), ('taiwan', 'TW'),
    ('tajikistan', 'TJ'), ('tanzania', 'TZ'), ('thailand', 'TH'), ('thành vatican', 'VA'),
    ('thái lan', 'TH'), ('thổ nhĩ kỳ', 'TR'), ('thụy sĩ', 'CH'), ('thụy điển', 'SE'),
    ('timor-leste', 'TL'), ('togo', 'TG'), ('tokelau', 'TK'), ('tonga', 'TO'),
    ('trinidad & tobago', 'TT'), ('trinidad và tobago', 'TT'), ('triều tiên', 'KP'), ('trung quốc', 'CN'),
    ('tunisia', 'TN'), ('turkmenistan', 'TM'), ('turks & caicos islands', 'TC'), ('tuvalu', 'TV'),
    ('tây ban nha', 'ES'), ('tây sahara', 'EH'), ('türkiye', 'TR'), ('u.s. outlying islands', 'UM'),
    ('u.s. virgin islands', 'VI'), ('uae', 'AE'), ('uganda', 'UG'), ('uk', 'GB'),
    ('ukraina', 'UA'), ('ukraine', 'UA'), ('united arab emirates', 'AE'), ('united kingdom', 'GB'),
    ('united states', 'US'), ('uruguay', 'UY'), ('usa', 'US'), ('uzbekistan', 'UZ'),
    ('vanuatu', 'VU'), ('vatican city', 'VA'), ('venezuela', 'VE'), ('viet nam', 'VN'),
    ('vietnam', 'VN'), ('việt nam', 'VN'), ('vương quốc anh', 'GB'), ('wallis & futuna', 'WF'),
    ('wallis và futuna', 'WF'), ('western sahara', 'EH'), ('yemen', 'YE'), ('zambia', 'ZM'),
    ('zimbabwe', 'ZW'), ('áo', 'AT'), ('åland islands', 'AX'), ('đan mạch', 'DK'),
    ('đài loan', 'TW'), ('đảo bouvet', 'BV'), ('đảo giáng sinh', 'CX'), ('đảo man', 'IM'),
    ('đảo norfolk', 'NF'), ('đặc khu hành chính hồng kông, trung quốc', 'HK'), ('đặc khu hành chính macao, trung quốc', 'MO'), ('đức', 'DE'),
    ('ả rập xê-út', 'SA'), ('ấn độ', 'IN')
) AS m(name, cc)
WHERE lower(btrim(c.country)) = m.name;

-- Backfill 2/4: đã là mã 2 chữ thì viết hoa.
UPDATE crm_contacts SET country = upper(btrim(country)) WHERE country ~ '^\s*[A-Za-z]{2}\s*$';

-- Backfill 3/4: khách chưa ghi nước mà đến từ trung tâm thì lấy nước của trung tâm.
UPDATE crm_contacts c SET country = upper(btrim(p.country))
FROM partners p
WHERE c.partner_id = p.id AND (c.country IS NULL OR btrim(c.country) = '') AND p.country ~ '^\s*[A-Za-z]{2}\s*$';

-- Backfill 4/4: còn lại (trống hoặc không nhận ra) về VN theo quyết định của kế hoạch.
UPDATE crm_contacts SET country = 'VN' WHERE country IS NULL OR country !~ '^[A-Z]{2}$';

UPDATE crm_contacts SET owner_assigned_at = updated_at WHERE owner_user_id IS NOT NULL AND owner_assigned_at IS NULL;

CREATE INDEX idx_crm_contacts_country_owner ON crm_contacts (country, owner_user_id);
CREATE INDEX idx_crm_contacts_subdivision ON crm_contacts (country, subdivision_code) WHERE subdivision_code IS NOT NULL;

-- Danh mục tỉnh/thành. aliases = tên khác dẫn tới cùng mã (63 tỉnh cũ đã sáp nhập, viết tắt); so khớp không phân biệt
-- dấu và hoa thường ở phía ứng dụng (CrmText.fold) nên không cần lưu thêm bản không dấu.
CREATE TABLE crm_subdivisions (
    country VARCHAR(2)   NOT NULL,
    code    VARCHAR(40)  NOT NULL,
    name    VARCHAR(120) NOT NULL,
    aliases TEXT[]       NOT NULL DEFAULT '{}',
    active  BOOLEAN      NOT NULL DEFAULT TRUE,
    PRIMARY KEY (country, code)
);

-- Việt Nam: 34 tỉnh/thành sau Nghị quyết 12/6/2025. Mã ở đây là mã ổn định của MoovPark (tên không dấu, nối gạch),
-- chưa phải mã hành chính trong Quyết định 19/2025/QĐ-TTg.
INSERT INTO crm_subdivisions (country, code, name, aliases) VALUES
('VN', 'HA-NOI', 'Hà Nội', '{Hanoi,"Thủ đô Hà Nội"}'),
('VN', 'HUE', 'Huế', '{"Thừa Thiên Huế","Thua Thien Hue","TP Huế"}'),
('VN', 'LAI-CHAU', 'Lai Châu', '{}'),
('VN', 'DIEN-BIEN', 'Điện Biên', '{}'),
('VN', 'SON-LA', 'Sơn La', '{}'),
('VN', 'LANG-SON', 'Lạng Sơn', '{}'),
('VN', 'QUANG-NINH', 'Quảng Ninh', '{}'),
('VN', 'THANH-HOA', 'Thanh Hóa', '{"Thanh Hoá"}'),
('VN', 'NGHE-AN', 'Nghệ An', '{}'),
('VN', 'HA-TINH', 'Hà Tĩnh', '{}'),
('VN', 'CAO-BANG', 'Cao Bằng', '{}'),
('VN', 'TUYEN-QUANG', 'Tuyên Quang', '{"Hà Giang"}'),
('VN', 'LAO-CAI', 'Lào Cai', '{"Yên Bái"}'),
('VN', 'THAI-NGUYEN', 'Thái Nguyên', '{"Bắc Kạn","Bắc Cạn"}'),
('VN', 'PHU-THO', 'Phú Thọ', '{"Vĩnh Phúc","Hòa Bình","Hoà Bình"}'),
('VN', 'BAC-NINH', 'Bắc Ninh', '{"Bắc Giang"}'),
('VN', 'HUNG-YEN', 'Hưng Yên', '{"Thái Bình"}'),
('VN', 'HAI-PHONG', 'Hải Phòng', '{"Hải Dương","TP Hải Phòng"}'),
('VN', 'NINH-BINH', 'Ninh Bình', '{"Hà Nam","Nam Định"}'),
('VN', 'QUANG-TRI', 'Quảng Trị', '{"Quảng Bình"}'),
('VN', 'DA-NANG', 'Đà Nẵng', '{"Quảng Nam","TP Đà Nẵng"}'),
('VN', 'QUANG-NGAI', 'Quảng Ngãi', '{"Kon Tum","Kontum"}'),
('VN', 'GIA-LAI', 'Gia Lai', '{"Bình Định","Quy Nhơn"}'),
('VN', 'KHANH-HOA', 'Khánh Hòa', '{"Khánh Hoà","Ninh Thuận","Nha Trang"}'),
('VN', 'LAM-DONG', 'Lâm Đồng', '{"Đắk Nông","Đăk Nông","Bình Thuận","Đà Lạt"}'),
('VN', 'DAK-LAK', 'Đắk Lắk', '{"Đăk Lăk","Phú Yên","Buôn Ma Thuột"}'),
('VN', 'HO-CHI-MINH', 'Hồ Chí Minh', '{"TP Hồ Chí Minh","TP HCM","TPHCM","HCM","HCMC","Ho Chi Minh City","Sài Gòn","Saigon","Bình Dương","Bà Rịa - Vũng Tàu","Bà Rịa Vũng Tàu","Vũng Tàu"}'),
('VN', 'DONG-NAI', 'Đồng Nai', '{"Bình Phước"}'),
('VN', 'TAY-NINH', 'Tây Ninh', '{"Long An"}'),
('VN', 'CAN-THO', 'Cần Thơ', '{"Sóc Trăng","Hậu Giang","TP Cần Thơ"}'),
('VN', 'VINH-LONG', 'Vĩnh Long', '{"Bến Tre","Trà Vinh"}'),
('VN', 'DONG-THAP', 'Đồng Tháp', '{"Tiền Giang"}'),
('VN', 'CA-MAU', 'Cà Mau', '{"Bạc Liêu"}'),
('VN', 'AN-GIANG', 'An Giang', '{"Kiên Giang","Phú Quốc"}');

-- Quy tắc chia vùng cho sales: (nước, tỉnh) → người. subdivision_code NULL = cả nước; postal_prefix NULL = mọi mã bưu chính.
CREATE TABLE crm_territory_rules (
    id                 SERIAL PRIMARY KEY,
    country            VARCHAR(2)  NOT NULL,
    subdivision_code   VARCHAR(40),
    postal_prefix      VARCHAR(10),
    user_id            INTEGER     NOT NULL REFERENCES users(id),
    created_by_user_id INTEGER     REFERENCES users(id),
    created_at         TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- NULL không bằng nhau trong UNIQUE thường, nên dùng COALESCE để "cả nước" cũng không trùng được.
CREATE UNIQUE INDEX uq_crm_territory_rules
    ON crm_territory_rules (country, COALESCE(subdivision_code, ''), COALESCE(postal_prefix, ''), user_id);
CREATE INDEX idx_crm_territory_rules_user ON crm_territory_rules (user_id);

-- GDPR (nước EU/EEA và GB): xoá dữ liệu theo yêu cầu và không bao giờ coi "có sẵn" là đồng ý.
-- erased_at đánh dấu dòng đã ẩn danh: email_hash GIỮ NGUYÊN để import lại hay thư đến từ địa chỉ đó bị chặn.
ALTER TABLE crm_contacts ADD COLUMN erased_at TIMESTAMP;

-- Danh sách nước GDPR mặc định (khớp CrmMarkets.DEFAULT_GDPR_COUNTRIES). Cấu hình app.crm.markets.<CC>.gdpr chỉ ghi đè
-- phía ứng dụng; migration dùng danh sách mặc định.
-- Khách ở nước GDPR đang GRANTED mà chưa từng có ai ghi nhận đồng ý (consent_by_user_id trống: đồng ý do backfill hoặc do
-- nguồn nhập) quay về NOT_GIVEN. Khách có người ghi nhận căn cứ đồng ý giữ nguyên.
UPDATE crm_contacts SET marketing_consent = 'NOT_GIVEN', consent_basis = NULL, consent_at = NULL
WHERE marketing_consent = 'GRANTED' AND consent_by_user_id IS NULL
  AND country IN ('AT','BE','BG','HR','CY','CZ','DK','EE','FI','FR','DE','GR','HU','IE','IT','LV','LT','LU','MT','NL','PL',
                  'PT','RO','SK','SI','ES','SE','IS','LI','NO','GB');

INSERT INTO crm_contact_tags (contact_id, tag)
SELECT id, 'chua-dong-y-ban-tin' FROM crm_contacts
WHERE marketing_consent = 'NOT_GIVEN'
  AND country IN ('AT','BE','BG','HR','CY','CZ','DK','EE','FI','FR','DE','GR','HU','IE','IT','LV','LT','LU','MT','NL','PL',
                  'PT','RO','SK','SI','ES','SE','IS','LI','NO','GB')
ON CONFLICT DO NOTHING;
