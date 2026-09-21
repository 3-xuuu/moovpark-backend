-- Bo cot legal_pages_draft (them o V20260903_01, chua tung co du lieu that).
--
-- WHY bo: man soan legal chuyen sang trang "Noi dung website" (tenant-content),
-- noi KHONG co <DraftStatusBar>. Ma publishDraft() xuat ban MOI field draft cung
-- luc, nen neu legal cung di qua draft thi hoac tenant luu xong khong thay gi doi
-- (nut Xuat ban nam o man khac), hoac bam publish o day se xuat ban luon layout/
-- nav dang sua do ben tenant-page. Legal gio ghi LIVE ngay qua
-- PUT /api/partner/legal-pages, khong con duong draft nao doc/ghi cot nay.
--
-- WHY migration RIENG thay vi sua V20260903_01: V20260903_01 DA CHAY tren prod
-- (Flyway da ghi checksum vao flyway_schema_history). Sua file da chay = checksum
-- lech = Flyway validate FAIL = app khong khoi dong duoc. Migration da chay la
-- BAT BIEN, moi thay doi ve sau phai la file moi.
--
-- An toan: cot chi ton tai vai gio va khong co endpoint nao tung ghi vao no
-- (saveDraft ban da push nhan legalPages nhung FE chua bao gio goi voi field do).
-- IF EXISTS de migration khong vo tren DB dev/local nao chua chay V20260903_01.

ALTER TABLE tenant_settings DROP COLUMN IF EXISTS legal_pages_draft;
