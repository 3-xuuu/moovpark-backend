# A5-04 — Quyết toán học phí khi chuyển lớp

Ngày 2026-10-22, nhánh `audit/sprint1-p0`, migration V93. Chưa triển khai. C2/C3 nền tảng đã commit ở `dc38d1be`.

## Luồng đã có ở backend

1. Nhân viên lấy `GET /api/partner/enrollments/transfer-preview?studentId=…&fromClassId=…&toClassId=…&tuitionPlanId=…`.
2. Backend đọc lô FIFO còn lại của lần ghi danh hiện tại, kiểm tra cùng trung tâm, cùng tiền tệ, đủ giá lịch sử, không nợ buổi. Chọn gói học phí đang gắn với lớp đích; lớp có nhiều gói thì phải chọn rõ.
3. Preview trả số buổi, số buổi trả tiền, giá trị cũ, giá/buổi mới, tổng theo bảng giá, giá trị chuyển đến, chênh lệch và `quoteHash`.
4. Gửi `POST /api/partner/enrollments/transfer` kèm `tuitionPlanId`, `quoteHash` và các thông tin thanh toán nếu thu thêm. Backend lấy khoá lớp theo thứ tự ID, khoá thẻ và ghi danh, rồi tính lại báo giá. Giá/buổi/chính sách/số dư thay đổi thì từ chối với `TRANSFER_QUOTE_CHANGED`.
5. Chứng từ, sổ doanh thu, tín dụng, sổ buổi và ghi danh cùng một transaction. Lặp lại đúng quote đã xử lý trả kết quả cũ, không thu/ghi có lần hai.

Ví dụ còn 8 buổi có giá trị thực thu 800.000đ:

| Lớp đích | Phải thu thêm | Tín dụng học phí | Giá trị buổi ở lớp đích |
|---|---:|---:|---:|
| 200.000đ/buổi | 800.000đ | 0 | 1.600.000đ |
| 100.000đ/buổi | 0 | 0 | 800.000đ |
| 50.000đ/buổi | 0 | 400.000đ | 400.000đ |

Buổi tặng được chuyển nguyên quyền học và giữ giá trị 0; không bắt đóng lại tiền cho buổi tặng. Chỉ số buổi trả tiền được định giá lại. Gói PER_SESSION dùng giá/buổi; gói trọn gói hoặc giá ghi đè chia theo số buổi của gói/lớp trước khi nhân số buổi cần chuyển.

Chênh lệch làm tròn theo đơn vị nhỏ nhất của tiền tệ. Phần lẻ giá trị lịch sử vẫn nằm trong lô ở lớp mới: `destinationValue = sourceValue + difference`. Vì vậy `catalogValue` có thể lệch nhỏ với giá trị ghi sổ khi lô lịch sử chứa phần lẻ của đồng VND; không tạo hoặc làm mất tiền do làm tròn.

## Thu thêm và tín dụng

- Thu thêm: phải xác nhận đã thu CASH hoặc BANK_TRANSFER. Dùng quyền xác nhận tiền hiện hành của `FinanceSettingsService`; học vụ không tự có quyền ghi đã thu. Receipt chỉ bằng chênh lệch, không thu lại toàn bộ giá trị chuyển đến.
- Thu ngân ở node của caller (root hoặc chi nhánh nguồn). Người bán là lớp đích; người giữ tiền xác định từ quầy/STK đã chọn của node thu tiền. BANK_TRANSFER cần STK active và mã tham chiếu; mã đã dùng cho một chuyển lớp tại cùng người giữ tiền không được dùng lại.
- Chuyển xuống giá thấp: tiền chênh lệch ghi vào `tuition_credit_ledger`, theo học viên, trung tâm, tiền tệ, nguồn thu và người đang giữ tiền. Không gọi ví điểm, không cần bật chương trình điểm, không quy đổi/làm tròn theo mệnh giá điểm.
- `GET /api/app/students/{id}/tuition-credits`: phụ huynh/người giám hộ có quyền PAY xem số dư, tách theo tiền tệ. Nhân viên xem qua `/api/partner/enrollments/students/{id}/tuition-credits` trong phạm vi học viên của mình.
- Đây là nền sổ tín dụng cho C8. **Chưa có thao tác dùng số dư để trừ học phí hoặc hoàn số dư ra tiền**, và chưa chuyển các khoản CREDIT cũ của ví điểm sang sổ này.

## Sổ buổi, doanh thu và hợp đồng

- Lô cũ ghi TRANSFER_OUT. Lô mới được định giá theo quyết toán, giữ thứ tự buổi tặng/đã trả tiền. `paid_lot` giữ đúng quyền buổi trả tiền cả khi một phần lẻ được chia thành 0,00.
- Khoản còn lại rời người bán cũ bằng `ENROLLMENT_TRANSFER_OUT`, liên kết `reverses_entry_id` để khoá trần tiền gốc qua mọi lần chuyển/hoàn. Người bán mới ghi `ENROLLMENT_TRANSFER_IN`; tiền cũ giữ custodian cũ, tiền thu thêm giữ custodian của chứng từ mới. Tổng OUT + IN bằng tiền thu thêm hoặc âm phần tín dụng phát sinh.
- Hai dòng chuyển là điều chuyển nội bộ, cùng tham gia tính thuần; không đánh dấu OUT là reversal để rồi cộng trùng IN trên toàn chuỗi. Báo cáo cần tách tiền thực thu/doanh thu/tín dụng vẫn thuộc C12; khoản tín dụng là nghĩa vụ phải trả riêng, không thể suy số tiền đang giữ chỉ từ tổng doanh thu.
- Khi rút lớp sau chuyển, nguồn hoàn là lô đã quyết toán và doanh thu của lớp đích, có trần số đã hoàn/đã chuyển. Quay lại lớp từng học không cộng lại lô của vòng ghi danh cũ dù tái sử dụng cùng thẻ.
- Lưu điều khoản đã ký của lớp nguồn vào ghi danh đích, không tái dùng ID đăng ký cũ để huỷ nhầm hợp đồng/tiền. Đăng ký mới sau đó xoá điều khoản chuyển cũ. Chặn huỷ toàn bộ đơn cũ khi giá trị đã được chuyển sang lớp khác.
- Thẻ đã hết buổi được khoá ở lớp nguồn; không đưa thẻ 0 buổi không có lô nhận sang lớp mới. Hàng chờ lớp cũ được mời và quyền học bù cũ được huỷ theo luồng trước đây.

## Giới hạn và kiểm tra

Chưa có UI xem/xác nhận báo giá, thu tiền chuyển lớp online hoặc công nợ chờ thanh toán. API cũ không kèm quote vẫn dùng được cho các trường hợp chỉ có buổi tặng đã được định giá 0; chuyển có buổi trả tiền phải nối bước preview/quoteHash ở FE. Lịch sử thiếu giá hoặc có bút toán mồ côi phải đối soát trước khi chuyển.

Các test: `ClassTransferPricingTest`, `EnrollmentTransferServiceTest`, `SessionLedgerTransferTest`, `SessionLotRefundTest`, `RegistrationTransferGuardTest`, `EnrollmentTransferIT`, `EnrollmentTransferMigrationIT`; các IT cũ được cập nhật fixture/bước xác nhận quote.

Kiểm tra offline bằng PostgreSQL 16.15: 94 migration từ V0 tới V93 qua (chỉ mục CONCURRENTLY cũ được dựng như chỉ mục thường trong DB tạm), cùng fixture kiểm tra ràng buộc bảo toàn giá trị, mã giao dịch ngân hàng và tín dụng không trùng. Toàn bộ mã Java main/test biên dịch được bằng `javac`; 127 unit test liên quan qua bằng JUnit Launcher, gồm cả cấp thẻ/nạp buổi/xác nhận học phí cũ. 39 integration test được chọn không khởi động được context vì môi trường chặn socket PostgreSQL (`Operation not permitted`); cần chạy lại Spring/Flyway/API trong môi trường cho phép socket trước khi merge.

```bash
bash gradlew test --tests '*EnrollmentTransfer*' --tests '*ClassTransferPricingTest' \
  --tests '*SessionLedgerTransferTest' --tests '*RegistrationTransferGuardTest' \
  --tests '*SessionLot*' --tests '*EnrollmentChangeIT' --tests '*EnrollmentExitIT' --tests '*LeftoverRuleIT'
```

Cập nhật C8/V94 ngày 2026-10-22: tín dụng chuyển lớp có thể trả đủ một phiếu học phí DUE, xem [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md). Các giới hạn lịch sử/FE/online còn như trên.

## Tiếp tục C8/V103 — tín dụng trả chênh lệch dương

Endpoint transfer hiện có nhận `paymentMethod=TUITION_CREDIT`, không nhận ngân
hàng/tham chiếu. Trả đủ chênh lệch từ tín dụng cùng học viên/root/tiền tệ, theo
quyền xác nhận tiền hiện hành; không thu tiền mới. Nguồn cấp và người giữ tiền
được giữ, lô đích vẫn theo giá quyết toán và điều khoản đã ký. Khoá account
trước lớp/thẻ; gửi lặp không trừ lại, đổi tín dụng/manual trả
`TRANSFER_PAYMENT_MISMATCH`. Giữ giá trị lịch sử có phần lẻ trong lô mới.

Chưa commit/deploy. Chi tiết schema/rollback, API và bằng chứng 268 unit test,
103 migration SQL/fixture offline, 24 integration test chưa khởi động context:
[TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#tiếp-tục-c8--trả-chênh-lệch-chuyển-lớp-bằng-tín-dụng-v103).
