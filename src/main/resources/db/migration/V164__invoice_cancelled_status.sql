-- TC-E-03: tuition invoices need a terminal CANCELLED state. A confirmed invoice
-- still requires the refund/credit flow; this state is for the pre-payment window.
ALTER TABLE invoices DROP CONSTRAINT IF EXISTS invoices_status_check;
ALTER TABLE invoices ADD CONSTRAINT invoices_status_check
    CHECK (status IN ('PENDING', 'UPLOADED', 'CONFIRMED', 'REJECTED', 'CANCELLED'));
