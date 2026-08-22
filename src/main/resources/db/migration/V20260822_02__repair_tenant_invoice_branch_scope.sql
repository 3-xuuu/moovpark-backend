-- Repair historical invoice ownership so the global zone selector can filter
-- both manual-transfer and online-payment invoices by their actual branch.

UPDATE invoices AS i
SET partner_id = r.partner_id
FROM registration_requests AS r
WHERE i.registration_request_id = r.id
  AND i.partner_id IS DISTINCT FROM r.partner_id;

UPDATE invoices AS i
SET partner_id = k.partner_id
FROM moov_pass_keys AS k
WHERE i.moov_pass_key_id = k.id
  AND i.partner_id IS DISTINCT FROM k.partner_id;
