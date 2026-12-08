-- Phase G2 (M4b): thi truong CRM do admin khai bao ngay tren man hinh, khong can sua yml va deploy lai.
-- Moi dong THAY HAN muc yml `app.crm.markets.<CC>` cua nuoc do (khong tron tung truong). Xoa dong thi nuoc ve muc yml
-- (hoac ve mac dinh neu yml khong khai). Nuoc MAC DINH (app.crm.default-country) khong luu o day: lich cua no duoc giu
-- trong nhieu bean luc khoi dong.
-- So V207 lay sau V206; kiem flyway_schema_history tren prod truoc khi merge.

CREATE TABLE crm_markets (
    country            CHAR(2)      PRIMARY KEY,
    zone               VARCHAR(60)  NOT NULL,
    workday_start      VARCHAR(5)   NOT NULL,
    workday_end        VARCHAR(5)   NOT NULL,
    -- Cac thu lam viec, ISO: MON..SUN, cach nhau dau phay. Mac dinh thu 2 den thu 6.
    workdays           VARCHAR(40)  NOT NULL DEFAULT 'MON,TUE,WED,THU,FRI',
    -- Ngay nghi yyyy-MM-dd, cach nhau dau phay. Toi da vai tram ngay, nen mot cot TEXT la du.
    holidays           TEXT         NOT NULL DEFAULT '',
    sla_hours          INT          NOT NULL DEFAULT 6 CHECK (sla_hours BETWEEN 1 AND 72),
    locale             VARCHAR(5),
    sender_name        VARCHAR(100),
    sender_email       VARCHAR(255),
    quote_entity_name    VARCHAR(255),
    quote_entity_address VARCHAR(500),
    quote_entity_tax_id  VARCHAR(60),
    gdpr               BOOLEAN,
    updated_by         INT,
    updated_at         TIMESTAMP    NOT NULL DEFAULT now()
);

-- Rollback (chay TAY truoc khi ha code): DROP TABLE crm_markets;
-- Nuoc dang dung dong DB se quay ve yml/mac dinh (lich VN) sau khi go bang.
