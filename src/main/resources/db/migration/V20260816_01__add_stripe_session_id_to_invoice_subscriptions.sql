-- ============================================================================
-- V20260816_01: stripe_session_id vao invoice_subscriptions — can cho reconcile
--   chu dong (StripeGateway implements TransactionQueryable).
--
-- WHY can cot nay?
--   Stripe Checkout KHONG co API tra cuu session theo client_reference_id (da
--   xac minh truc tiep SDK stripe-java 28.2.0: SessionListParams.Builder chi ho
--   tro filter customer/paymentIntent/subscription/status/created — KHONG co
--   clientReferenceId; Session cung khong co static search()). Duong DUY NHAT
--   tra cuu lai 1 session la Session.retrieve(sessionId) — nen phai tu luu lai
--   sessionId luc tao checkout de dung lai khi can doi soat (reconcile job /
--   admin bam nut doi soat) ma khong co webhook/IPN tra ve.
--
-- WHY nullable, khong backfill?
--   Cac invoice VNPAY khong bao gio co gia tri nay (dung tmn-code + orderId,
--   khong can). Cac invoice Stripe TAO TRUOC migration nay se khong reconcile
--   duoc qua duong nay (dung nguyen hien trang: truoc gio Stripe hoan toan
--   khong reconcile duoc) — khong regression, chi khong hoi cuu.
-- ============================================================================

ALTER TABLE invoice_subscriptions
    ADD COLUMN IF NOT EXISTS stripe_session_id VARCHAR(255) NULL;
