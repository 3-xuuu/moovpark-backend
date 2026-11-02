# Thu học phí nhiều đợt — contract frontend

**Trạng thái:** `READY`, 2026-11-02.

Phạm vi: nhân viên trung tâm ghi nhận từng khoản thu tiền mặt hoặc chuyển khoản
cho một `TuitionCharge`. Không gồm cổng thanh toán, hoàn tiền hoặc lịch trả góp
cố định.

## Quyền và phạm vi

- Role được gọi: `CENTER`, `COMPLEX`, `PARTNER`, `RECEPTION`, `SALES`,
  `ACCOUNTANT`.
- Người gọi phải là staff tenant, có quyền xác nhận thanh toán, và nằm trong
  phạm vi node của khoản thu.
- Phụ huynh và tenant khác nhận `403`.

## Ghi nhận một khoản thu

`POST /api/partner/tuition-charges/{chargeId}/installment-collections`

Request:

```json
{
  "amount": 30000,
  "paymentMethod": "CASH",
  "bankAccountIndex": 0,
  "paymentReference": "BANK-001",
  "idempotencyKey": "installment-<uuid>"
}
```

- `amount`: dương, không vượt dư nợ, đúng độ chính xác tiền tệ của khoản thu.
- `paymentMethod`: `CASH` hoặc `BANK_TRANSFER`.
- `BANK_TRANSFER` bắt buộc `bankAccountIndex` và `paymentReference`; tiền mặt
  không được gửi `bankAccountIndex`.
- `idempotencyKey`: bắt buộc, tối đa 100 ký tự. Cùng key + cùng request trả lại
  biên nhận cũ; khác request trả `TUITION_INSTALLMENT_REQUEST_CHANGED`.
- `paymentReference` của chuyển khoản không được dùng lại cho cùng node thu và
  phương thức.

Response `200`:

```json
{
  "chargeId": 12,
  "invoiceId": 345,
  "totalAmount": 100000,
  "collectedAmount": 30000,
  "paidAmount": 30000,
  "outstandingAmount": 70000,
  "currencyCode": "VND",
  "status": "DUE"
}
```

Khoản thu đủ tiền chuyển `status` sang `PAID`, `outstandingAmount` bằng `0`.

## Đọc dư nợ

Hai route cùng response shape:

- `GET /api/partner/tuition-charges/{chargeId}/installment-balance`
- `GET /api/partner/registrations/{registrationId}/installment-balance`

Route theo registration lấy khoản thu mới nhất của registration. Response của
hai route đọc dư nợ có `invoiceId: null` và `collectedAmount: 0`; dùng
`totalAmount`, `paidAmount`, `outstandingAmount`, `currencyCode`, `status`.

Registration chưa có khoản thu trả `400 TUITION_INSTALLMENT_CHARGE_NOT_FOUND`.

## Mã lỗi

| Mã | Nghĩa |
| --- | --- |
| `TUITION_INSTALLMENT_CHARGE_NOT_FOUND` | Không có khoản thu. |
| `TUITION_INSTALLMENT_CHARGE_NOT_DUE` | Khoản thu không còn ở trạng thái `DUE`. |
| `TUITION_INSTALLMENT_AMOUNT_INVALID` | Số tiền sai hoặc vượt dư nợ. |
| `TUITION_INSTALLMENT_REQUEST_CHANGED` | Gửi lại cùng idempotency key với request khác. |
| `TUITION_INSTALLMENT_RECEIPT_INVALID` | Hoá đơn không khớp khoản thu. |
| `TUITION_MANUAL_PAYMENT_REQUIRED` | Không phải tiền mặt hoặc chuyển khoản. |
| `TUITION_BANK_EVIDENCE_REQUIRED` | Thiếu tài khoản nhận hoặc mã chuyển khoản. |
| `TUITION_PAYMENT_EVIDENCE_INVALID` | Tiền mặt có gửi tài khoản ngân hàng. |
| `TUITION_BANK_INVALID` | Tài khoản nhận không còn hiệu lực. |
| `TUITION_PAYMENT_REFERENCE_USED` | Mã chuyển khoản đã dùng. |
| `TUITION_COLLECTOR_MISSING` | Chưa xác định node giữ tiền. |

Frontend không tự gửi lại request khi gặp `TUITION_INSTALLMENT_AMOUNT_INVALID`
hoặc `TUITION_INSTALLMENT_CHARGE_NOT_DUE`; tải lại dư nợ rồi để người dùng chọn
lại. Không tự đổi tiền tệ hoặc quy đổi tỷ giá.
