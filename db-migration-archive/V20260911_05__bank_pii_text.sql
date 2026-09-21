-- Ma hoa STK ca nhan (affiliate_accounts.bank_*, affiliate_payouts.bank_info_snapshot,
-- investments.bank_account_info). Khong co query tra cuu -> chi noi cot cho ciphertext.
-- Backfill "do plaintext" boi PiiIndexBackfill (cot khong co hash marker: row nao
-- khong phai Base64 ciphertext thi ma hoa). GOTCHA ddl-auto=update: xem V20260911_03.
ALTER TABLE affiliate_accounts
    ALTER COLUMN bank_name TYPE TEXT,
    ALTER COLUMN bank_account_no TYPE TEXT,
    ALTER COLUMN bank_account_holder TYPE TEXT,
    ALTER COLUMN bank_branch TYPE TEXT;
