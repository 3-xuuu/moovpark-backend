-- ============================================================================
-- V20260604_03: Bo sung MOOVPASS_TOPUP vao CHECK constraint cua revenue_ledger.
-- Target DB: PostgreSQL
--
-- WHY: Bang tao luc enum RevenueSourceType chi co 3 gia tri
--   (REGISTRATION_FEE, MOOVPASS_STANDALONE, REGISTRATION_REVERSAL). Sau do them
--   MOOVPASS_TOPUP (nap them buoi cho Session Pass) vao enum NHUNG khong update
--   CHECK constraint -> moi insert top-up bi Postgres reject:
--     "new row ... violates check constraint revenue_ledger_source_type_check".
--
-- WHY drop CA HAI ten constraint:
--   - ck_revenue_ledger_source_type : do Flyway V20260516_04 dat ten tuong minh.
--   - revenue_ledger_source_type_check : do Hibernate ddl-auto:update tu sinh cho
--     cot @Enumerated(STRING) (ten mac dinh <table>_<column>_check). Hibernate
--     update KHONG bao gio sua lai CHECK da ton tai -> phai drop tay.
--   Drop IF EXISTS ca hai roi add lai 1 constraint ten tuong minh, dam bao
--   idempotent va khong phu thuoc moi truong nao da tao constraint.
-- ============================================================================

ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS revenue_ledger_source_type_check;
ALTER TABLE revenue_ledger DROP CONSTRAINT IF EXISTS ck_revenue_ledger_source_type;

ALTER TABLE revenue_ledger ADD CONSTRAINT ck_revenue_ledger_source_type
    CHECK (source_type IN (
        'REGISTRATION_FEE',
        'MOOVPASS_STANDALONE',
        'MOOVPASS_TOPUP',
        'REGISTRATION_REVERSAL'
    ));
