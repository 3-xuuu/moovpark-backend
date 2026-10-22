-- C2: immutable monetary lots on the existing append-only session ledger.
-- NULL price explicitly means historic evidence is missing; never convert unknown into a free session.
ALTER TABLE session_ledger
    ADD COLUMN lot_amount NUMERIC(18,2),
    ADD COLUMN unit_price NUMERIC(24,8),
    ADD COLUMN lot_currency VARCHAR(3),
    ADD COLUMN source_lot_id INTEGER REFERENCES session_ledger(id);
ALTER TABLE session_ledger ADD CONSTRAINT ck_session_lot_amount CHECK (lot_amount IS NULL OR lot_amount >= 0);
CREATE INDEX idx_session_lot_origin ON session_ledger(source_lot_id) WHERE source_lot_id IS NOT NULL;

ALTER TABLE revenue_ledger ADD COLUMN reverses_entry_id INTEGER REFERENCES revenue_ledger(id);
CREATE INDEX idx_revenue_refund_original ON revenue_ledger(reverses_entry_id) WHERE reverses_entry_id IS NOT NULL;

-- Recover original-entry links on refunds produced by the previous implementation.
UPDATE revenue_ledger refund SET reverses_entry_id = original.id
FROM revenue_ledger original
WHERE refund.source_type = 'ENROLLMENT_REFUND'
  AND refund.note ~ 'returned part of ledger #[0-9]+\.'
  AND original.id = substring(refund.note FROM 'returned part of ledger #([0-9]+)\.')::INTEGER;

-- Currency snapshot for pre-C2 receipts. This follows CurrencyResolver.fromCountry at migration time.
CREATE TEMP TABLE session_lot_currencies ON COMMIT DROP AS
SELECT p.id AS partner_id, CASE UPPER(TRIM(COALESCE(NULLIF(p.country, ''), root.country)))
        WHEN 'VN' THEN 'VND'
        WHEN 'SG' THEN 'SGD'
        WHEN 'MY' THEN 'MYR'
        WHEN 'TH' THEN 'THB'
        WHEN 'ID' THEN 'IDR'
        WHEN 'PH' THEN 'PHP'
        WHEN 'US' THEN 'USD'
        WHEN 'GB' THEN 'GBP'
        WHEN 'AU' THEN 'AUD'
        WHEN 'NZ' THEN 'NZD'
        WHEN 'CA' THEN 'CAD'
        WHEN 'CN' THEN 'CNY'
        WHEN 'HK' THEN 'HKD'
        WHEN 'TW' THEN 'TWD'
        WHEN 'JP' THEN 'JPY'
        WHEN 'KR' THEN 'KRW'
        WHEN 'IN' THEN 'INR'
        WHEN 'CH' THEN 'CHF'
        WHEN 'SE' THEN 'SEK'
        WHEN 'NO' THEN 'NOK'
        WHEN 'DK' THEN 'DKK'
        WHEN 'RU' THEN 'RUB'
        WHEN 'BR' THEN 'BRL'
        WHEN 'MX' THEN 'MXN'
        WHEN 'AE' THEN 'AED'
        WHEN 'SA' THEN 'SAR'
        WHEN 'QA' THEN 'QAR'
        WHEN 'ZA' THEN 'ZAR'
        WHEN 'EG' THEN 'EGP'
        WHEN 'NG' THEN 'NGN'
        WHEN 'KE' THEN 'KES'
        WHEN 'PK' THEN 'PKR'
        WHEN 'BD' THEN 'BDT'
        WHEN 'LK' THEN 'LKR'
        WHEN 'NP' THEN 'NPR'
        WHEN 'PL' THEN 'PLN'
        WHEN 'CZ' THEN 'CZK'
        WHEN 'HU' THEN 'HUF'
        WHEN 'RO' THEN 'RON'
        WHEN 'BG' THEN 'BGN'
        WHEN 'TR' THEN 'TRY'
        WHEN 'IL' THEN 'ILS'
        WHEN 'UA' THEN 'UAH'
        WHEN 'IS' THEN 'ISK'
        WHEN 'HR' THEN 'EUR'
        WHEN 'AT' THEN 'EUR'
        WHEN 'BE' THEN 'EUR'
        WHEN 'CY' THEN 'EUR'
        WHEN 'EE' THEN 'EUR'
        WHEN 'FI' THEN 'EUR'
        WHEN 'FR' THEN 'EUR'
        WHEN 'DE' THEN 'EUR'
        WHEN 'GR' THEN 'EUR'
        WHEN 'IE' THEN 'EUR'
        WHEN 'IT' THEN 'EUR'
        WHEN 'LV' THEN 'EUR'
        WHEN 'LT' THEN 'EUR'
        WHEN 'LU' THEN 'EUR'
        WHEN 'MT' THEN 'EUR'
        WHEN 'NL' THEN 'EUR'
        WHEN 'PT' THEN 'EUR'
        WHEN 'SK' THEN 'EUR'
        WHEN 'SI' THEN 'EUR'
        WHEN 'ES' THEN 'EUR'
        WHEN 'MC' THEN 'EUR'
        WHEN 'AR' THEN 'ARS'
        WHEN 'BO' THEN 'BOB'
        WHEN 'CL' THEN 'CLP'
        WHEN 'CO' THEN 'COP'
        WHEN 'CR' THEN 'CRC'
        WHEN 'DO' THEN 'DOP'
        WHEN 'GT' THEN 'GTQ'
        WHEN 'HN' THEN 'HNL'
        WHEN 'NI' THEN 'NIO'
        WHEN 'PA' THEN 'PAB'
        WHEN 'PE' THEN 'PEN'
        WHEN 'PY' THEN 'PYG'
        WHEN 'UY' THEN 'UYU'
        WHEN 'EC' THEN 'USD'
        WHEN 'SV' THEN 'USD'
        WHEN 'PR' THEN 'USD'
        WHEN 'BF' THEN 'XOF'
        WHEN 'BJ' THEN 'XOF'
        WHEN 'CI' THEN 'XOF'
        WHEN 'ML' THEN 'XOF'
        WHEN 'NE' THEN 'XOF'
        WHEN 'SN' THEN 'XOF'
        WHEN 'TG' THEN 'XOF'
        WHEN 'CG' THEN 'XAF'
        WHEN 'CM' THEN 'XAF'
        WHEN 'GA' THEN 'XAF'
        WHEN 'TD' THEN 'XAF'
        WHEN 'GN' THEN 'GNF'
        WHEN 'MA' THEN 'MAD'
        WHEN 'MG' THEN 'MGA'
        ELSE 'SGD' END AS currency
FROM partners p LEFT JOIN partners root ON root.id = p.parent_id;

UPDATE session_ledger SET lot_amount = 0 WHERE entry_type = 'PURCHASE' AND ref_type = 'TOPUP_STAFF_FREE';

-- Registration invoice already exists before pass issuance. Preserve its actual total after discounts.
WITH paid AS (
    SELECT registration_request_id, SUM(amount) AS amount
    FROM invoices WHERE status = 'CONFIRMED' AND registration_request_id IS NOT NULL
    GROUP BY registration_request_id
), unique_lot AS (
    SELECT ref_id FROM session_ledger WHERE entry_type = 'PURCHASE' AND ref_type = 'REGISTRATION'
    GROUP BY ref_id HAVING COUNT(*) = 1
)
UPDATE session_ledger e SET lot_amount = paid.amount,
    lot_currency = COALESCE((SELECT c.currency_code FROM tuition_charges c
        WHERE c.registration_request_id = e.ref_id ORDER BY c.created_at DESC, c.id DESC LIMIT 1), currency.currency)
FROM paid, unique_lot, moov_pass_keys k, session_lot_currencies currency
WHERE e.entry_type = 'PURCHASE' AND e.ref_type = 'REGISTRATION' AND e.ref_id = paid.registration_request_id
  AND e.ref_id = unique_lot.ref_id AND k.id = e.moov_pass_key_id AND currency.partner_id = k.partner_id;

UPDATE session_ledger e SET lot_amount = r.total_amount, lot_currency = r.currency_code
FROM moov_pass_topup_requests r
WHERE e.entry_type = 'PURCHASE' AND e.ref_type IN ('TOPUP_ONLINE', 'TOPUP_MANUAL', 'TOPUP_POINTS')
  AND r.id = e.ref_id AND r.moov_pass_key_id = e.moov_pass_key_id AND r.status = 'PAID';

UPDATE session_ledger e SET lot_amount = k.issue_price, lot_currency = currency.currency
FROM moov_pass_keys k, session_lot_currencies currency
WHERE e.entry_type = 'PURCHASE' AND e.ref_type = 'STANDALONE' AND k.id = e.moov_pass_key_id
  AND k.issue_price IS NOT NULL AND currency.partner_id = k.partner_id;

-- Old staff-paid topups referenced the CARD, not the receipt. Do not match by approximate timestamps.
-- Only a card with exactly one paid topup and one confirmed topup invoice has an unambiguous pairing.
WITH only_paid_lot AS (
    SELECT moov_pass_key_id, MIN(id) AS lot_id
    FROM session_ledger
    WHERE entry_type = 'PURCHASE' AND ref_type IN ('TOPUP_STAFF_PAID', 'TOPUP_ONLINE', 'TOPUP_MANUAL', 'TOPUP_POINTS')
    GROUP BY moov_pass_key_id HAVING COUNT(*) = 1
), only_invoice AS (
    SELECT moov_pass_key_id, MIN(id) AS invoice_id
    FROM invoices WHERE status = 'CONFIRMED' AND moov_pass_key_id IS NOT NULL
    GROUP BY moov_pass_key_id HAVING COUNT(*) = 1
)
UPDATE session_ledger e SET lot_amount = i.amount, lot_currency = currency.currency
FROM only_paid_lot lot, only_invoice receipt, invoices i, moov_pass_keys k, session_lot_currencies currency
WHERE e.id = lot.lot_id AND e.ref_type = 'TOPUP_STAFF_PAID'
  AND receipt.moov_pass_key_id = lot.moov_pass_key_id AND i.id = receipt.invoice_id
  AND k.id = lot.moov_pass_key_id AND currency.partner_id = k.partner_id;

UPDATE session_ledger SET unit_price = lot_amount / quantity
WHERE lot_amount IS NOT NULL AND quantity > 0;

-- LEGACY_KEY merged historical purchases and old TRANSFER_IN rows lost source prices.
-- Keep them explicitly unpriced for review; do not fabricate FIFO history from a present-day average.
