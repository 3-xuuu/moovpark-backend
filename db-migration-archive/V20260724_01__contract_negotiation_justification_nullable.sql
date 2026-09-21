-- Justification la field tuy chon tren portal FE (khong co dau *), nhung cot DB
-- van con NOT NULL tu luc tao bang -> submit bi loi 500 khi user bo trong.
ALTER TABLE contract_negotiation_requests ALTER COLUMN justification DROP NOT NULL;

-- Backfill: truoc fix, signContract() chi set current_stage=5 khi ton tai InvestmentJourney.
-- Investment nao investor da e-sign hop dong (co ban ghi CONTRACT accepted + chu ky) nhung
-- thieu journey thi bi ket current_stage < 5 -> admin countersign 409. Nang len 5 cho khop.
UPDATE investments i
SET current_stage = 5
WHERE i.current_stage < 5
  AND EXISTS (
      SELECT 1 FROM investment_document_acceptances a
      WHERE a.investment_id = i.id
        AND UPPER(a.document_code) = 'CONTRACT'
        AND a.is_accepted = true
        AND a.signature_image IS NOT NULL
  );
