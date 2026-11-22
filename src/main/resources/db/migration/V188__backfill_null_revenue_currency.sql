-- TC-E-13/E-14/E-15/H-01: ledger rows written before the writer fix (zero-amount REGISTRATION_FEE enrolments, legacy
-- top-up/point signatures) have currency_code NULL, which makes every root summary, settlement and dashboard answer
-- 400 REVENUE_CURRENCY_REVIEW_REQUIRED. Backfill them from the owning tenant's currency: the selling node's country
-- (zone first, then the root, same rule as RevenueLedgerServiceImpl.currencyCountryOf) mapped with the table in
-- CurrencyResolver. A reversal that points at an original takes the original's currency, so V104's pair rule holds.
-- Rows whose tenant has no country, or an unmapped one, stay NULL (reported in a NOTICE) and need the legacy review.
-- Only the two currency guards are paused, in this transaction; the append-only trigger (V154) stays active.
ALTER TABLE revenue_ledger DISABLE TRIGGER revenue_currency_immutable;
ALTER TABLE revenue_ledger DISABLE TRIGGER revenue_adjustment_currency;

WITH currency_map(country, currency_code) AS (VALUES
        ('VN','VND'), ('SG','SGD'), ('MY','MYR'), ('TH','THB'), ('ID','IDR'), ('PH','PHP'),
        ('US','USD'), ('GB','GBP'), ('AU','AUD'), ('NZ','NZD'), ('CA','CAD'), ('CN','CNY'),
        ('HK','HKD'), ('TW','TWD'), ('JP','JPY'), ('KR','KRW'), ('IN','INR'), ('CH','CHF'),
        ('SE','SEK'), ('NO','NOK'), ('DK','DKK'), ('RU','RUB'), ('BR','BRL'), ('MX','MXN'),
        ('AE','AED'), ('SA','SAR'), ('QA','QAR'), ('ZA','ZAR'), ('EG','EGP'), ('NG','NGN'),
        ('KE','KES'), ('PK','PKR'), ('BD','BDT'), ('LK','LKR'), ('NP','NPR'), ('PL','PLN'),
        ('CZ','CZK'), ('HU','HUF'), ('RO','RON'), ('BG','BGN'), ('TR','TRY'), ('IL','ILS'),
        ('UA','UAH'), ('IS','ISK'), ('HR','EUR'), ('AT','EUR'), ('BE','EUR'), ('CY','EUR'),
        ('EE','EUR'), ('FI','EUR'), ('FR','EUR'), ('DE','EUR'), ('GR','EUR'), ('IE','EUR'),
        ('IT','EUR'), ('LV','EUR'), ('LT','EUR'), ('LU','EUR'), ('MT','EUR'), ('NL','EUR'),
        ('PT','EUR'), ('SK','EUR'), ('SI','EUR'), ('ES','EUR'), ('MC','EUR'), ('AR','ARS'),
        ('BO','BOB'), ('CL','CLP'), ('CO','COP'), ('CR','CRC'), ('DO','DOP'), ('GT','GTQ'),
        ('HN','HNL'), ('NI','NIO'), ('PA','PAB'), ('PE','PEN'), ('PY','PYG'), ('UY','UYU'),
        ('EC','USD'), ('SV','USD'), ('PR','USD'), ('BF','XOF'), ('BJ','XOF'), ('CI','XOF'),
        ('ML','XOF'), ('NE','XOF'), ('SN','XOF'), ('TG','XOF'), ('CG','XAF'), ('CM','XAF'),
        ('GA','XAF'), ('TD','XAF'), ('GN','GNF'), ('MA','MAD'), ('MG','MGA')
)
UPDATE revenue_ledger l
   SET currency_code = (
        SELECT m.currency_code FROM currency_map m
         WHERE m.country = upper(trim(COALESCE(
                 NULLIF(trim((SELECT p.country FROM partners p WHERE p.id = l.zone_id)), ''),
                 NULLIF(trim((SELECT p.country FROM partners p WHERE p.id = l.complex_id)), '')))))
 WHERE l.currency_code IS NULL AND l.reverses_entry_id IS NULL;

UPDATE revenue_ledger r
   SET currency_code = o.currency_code
  FROM revenue_ledger o
 WHERE r.currency_code IS NULL AND r.reverses_entry_id = o.id AND o.currency_code IS NOT NULL;

ALTER TABLE revenue_ledger ENABLE TRIGGER revenue_currency_immutable;
ALTER TABLE revenue_ledger ENABLE TRIGGER revenue_adjustment_currency;

DO $$
DECLARE left_over INTEGER;
BEGIN
    SELECT COUNT(*) INTO left_over FROM revenue_ledger WHERE currency_code IS NULL;
    IF left_over > 0 THEN
        RAISE NOTICE 'V188: % revenue_ledger rows keep an unknown currency (tenant without a mapped country): %', left_over,
            (SELECT string_agg(DISTINCT complex_id::text, ',') FROM revenue_ledger WHERE currency_code IS NULL);
    END IF;
END $$;
