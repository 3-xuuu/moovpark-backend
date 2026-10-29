-- V120: a mixed tuition receipt can also be settled online (credit + gateway remainder).
-- V101 only allowed CASH/BANK_TRANSFER because that slice was the counter flow; the
-- gateway flow reuses the same receipt row and must stay auditable by provider.
ALTER TABLE invoices DROP CONSTRAINT ck_invoice_mixed_tuition_credit;
ALTER TABLE invoices ADD CONSTRAINT ck_invoice_mixed_tuition_credit CHECK (
 (tuition_credit_amount IS NULL AND tuition_credit_payment_hash IS NULL)
 OR (tuition_credit_amount IS NOT NULL AND tuition_credit_payment_hash IS NOT NULL
     AND tuition_credit_payment_hash ~ '^[0-9a-f]{64}$'
     AND tuition_credit_charge_id IS NOT NULL AND registration_request_id IS NOT NULL
     AND amount IS NOT NULL AND tuition_credit_amount>0 AND tuition_credit_amount<amount
     AND status IS NOT NULL AND status='CONFIRMED'
     AND custodian_node_id IS NOT NULL AND confirmed_by IS NOT NULL
     AND payment_method IS NOT NULL
     AND (
       (payment_method IN ('CASH','BANK_TRANSFER') AND payment_provider IS NULL
        AND (payment_method='CASH' AND bank_info_snapshot IS NULL
             OR payment_method='BANK_TRANSFER' AND bank_info_snapshot IS NOT NULL
                AND payment_reference IS NOT NULL AND payment_reference=btrim(payment_reference)
                AND length(payment_reference) BETWEEN 1 AND 200))
       OR (payment_method IN ('PAYOS','VNPAY','STRIPE') AND payment_provider IS NOT NULL
           AND bank_info_snapshot IS NULL
           AND payment_reference IS NOT NULL AND payment_reference=btrim(payment_reference)
           AND length(payment_reference) BETWEEN 1 AND 200)
     )));

-- One gateway transaction may settle at most one mixed receipt.
CREATE UNIQUE INDEX uq_mixed_tuition_gateway_transaction ON invoices(payment_provider,payment_reference)
 WHERE tuition_credit_payment_hash IS NOT NULL AND payment_method IN ('PAYOS','VNPAY','STRIPE');
