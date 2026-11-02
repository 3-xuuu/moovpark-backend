# Tuition installment debt — validation

**Ngày:** 2026-11-02
**Phạm vi:** backend `audit/installment-debt` + modal `moovpark-web`
**Môi trường:** PostgreSQL 16.15 nhúng, backend Spring Boot cổng 18080, Next.js
dev cổng 13000. Dữ liệu seed tạm, không phải production.

## Kết quả browser

| Ca | Thao tác | Kết quả |
| --- | --- | --- |
| Tiền mặt | Thu 30.000 VND trên khoản 100.000 VND | Modal đóng, mở lại thấy đã thu 30.000, còn 70.000, trạng thái `DUE` |
| Chuyển khoản | Thu 20.000 VND qua tài khoản `Live Bank`, mã `LIVE-BANK-001` | Invoice lưu đúng snapshot ngân hàng và mã tham chiếu; còn 50.000 |
| Replay | Cắt phản hồi HTTP sau khi backend đã commit, bấm gửi lại cùng số tiền | Lần hai trả biên nhận cũ, không tạo allocation/invoice thứ hai; còn 40.000 |
| Dư nợ cũ | Modal đang thấy 40.000, thu trực tiếp 30.000 ở request khác, rồi gửi 20.000 từ modal cũ | Backend trả `TUITION_INSTALLMENT_AMOUNT_INVALID`; modal tải lại còn 10.000 và không tạo biên nhận |
| Thu đủ | Thu nốt 10.000 | Khoản thu chuyển `PAID`, modal hiện đã thu đủ |
| Mobile viewport | iPhone 13 390×664, mở modal và thu 50.000 | Không tràn ngang (`scrollWidth - clientWidth = 0`), modal rộng đúng viewport, thu đủ và chuyển `PAID` |

## Bằng chứng dữ liệu

- 5 allocation, tổng `100000.00`.
- 5 invoice `CONFIRMED`, không có invoice lặp cho lần replay.
- `tuition_charges.status = PAID`, `paid_at` có giá trị.
- Invoice chuyển khoản có `payment_reference = LIVE-BANK-001`, custodian là root
  giữ tài khoản nhận, `bank_info_snapshot` đúng tài khoản đã chọn.

Ảnh chụp: `/tmp/pw-cash-result.png`, `/tmp/pw-bank-result.png`,
`/tmp/pw-replay-result.png`, `/tmp/pw-stale-result.png`.

## Gate tự động

- `TuitionInstallmentCollectionIT` 7/7.
- `TuitionInstallmentServiceTest` 7/7.
- `SecurityConfigCoverageTest` 1/1.
- `TuitionCreditMigrationIT` 6/6.
- Full suite 2357 test: 1 lỗi `PointRewardsW6bFlowIT` flaky có sẵn, qua khi chạy
  riêng; 1 skipped.
- `npx tsc --noEmit` qua.

## Chưa kiểm

- Thiết bị thật hoặc trình duyệt mobile.
- Hoàn tiền, reversal và gateway thanh toán từng phần (ngoài spec).
- Dữ liệu production.
