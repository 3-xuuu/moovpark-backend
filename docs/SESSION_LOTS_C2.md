# C2 — Giá trị buổi học theo lô mua

Trạng thái 2026-10-22: đã code trên `audit/sprint1-p0`, migration V92. Chưa triển khai lên môi trường chạy.

## Hành vi

Mỗi PURCHASE giữ số tiền thực thu sau giảm giá (`lot_amount`), tiền tệ (`lot_currency`) và đơn giá tham khảo (`unit_price`). Buổi tặng có giá trị 0; giá chưa rõ là NULL. Không dùng học phí hiện hành để suy ngược giá lịch sử.

Ví dụ 10 buổi mua 1.000.000đ, nạp 10 buổi giá 3.000.000đ, đã học 6 buổi:

- FIFO đã dùng 600.000đ của lô đầu.
- Phần chưa học = 4 × 100.000 + 10 × 300.000 = **3.400.000đ**.
- Cách bình quân trước đây ra 14 × 200.000 = 2.800.000đ.

`SessionLotAccounting` replay sổ hiện có, không sửa bút toán cũ. FIFO áp theo thứ tự ghi lô, gồm cả lô tặng. Hoàn điểm danh khôi phục chính buổi đã trừ, đúng giá và vị trí FIFO. Buổi nợ lấy từ lô được cấp tiếp theo; huỷ khoản nợ trước khi mua không trừ nhầm lô mua sau. Tổng các phần của lô luôn khớp chứng từ tới 0,01 đơn vị tiền; khoản hoàn thực tế làm tròn theo đơn vị nhỏ nhất của tiền tệ.

Tái tục ghi TRANSFER_IN theo từng phần lô còn lại và giữ nguồn lô gốc. Từ V93, chuyển lớp dùng quyết toán A5-04: lô mới mang giá đã quyết toán, nguồn tiền được theo dõi qua sổ doanh thu điều chuyển; xem [CLASS_TRANSFER_A5_04.md](CLASS_TRANSFER_A5_04.md). Số buổi của lớp đích tính từ lô nhận, không tính lại cả số buổi đã học ở lớp cũ. Học viên còn nợ buổi cần xử lý nợ trước khi chuyển lớp (`SESSION_DEBT_TRANSFER`).

## Rút / huỷ lớp

`withdraw-preview` trả thêm:

- `remainingValue`: giá trị buổi chưa dùng theo lô.
- `currencyCode`: tiền tệ của các lô trả tiền.
- `lotPricingComplete`: đủ giá và số dư sổ khớp thẻ hay chưa.

`valuePerSession` là bình quân phần trả tiền còn lại, chỉ để hiển thị. Khoản gợi ý dùng `remainingValue` và điều kiện trong hợp đồng đã ký. `PRICING_REVIEW_REQUIRED` nghĩa là cần đối soát, không phải khách không có tiền để nhận lại. Giá chưa đủ, trộn tiền tệ hoặc sổ lệch thẻ sẽ chặn hoàn tiền với `SESSION_LOTS_UNPRICED`; vẫn cho nhân viên chọn NO_REFUND theo luồng hiện hành. Trung tâm huỷ lớp thì ghi lỗi để xử lý lại, không tự coi khoản chưa định giá là 0đ.

Hoàn tiền lần theo PURCHASE gốc: học phí đăng ký, nạp buổi hoặc vé buổi bán rời. Vì vậy thẻ nhận chuyển vẫn hoàn được dù không có đơn đăng ký riêng ở lớp đích. Các nguồn được chia theo giá trị lô còn lại; từng dòng đảo lưu `reverses_entry_id`, giữ chi nhánh, người giữ tiền và tỉ lệ chia gốc. Khoá nguồn thu theo thứ tự ID và trừ các khoản đã hoàn để không hoàn vượt tổng đã thu. Các lần nạp cùng thẻ có chung `MOOVPASS_TOPUP` nên nguồn doanh thu trong nhóm này được lấy lần lượt theo dòng gốc, chưa gắn riêng từng receipt nạp với từng dòng doanh thu.

Người chủ vẫn được ghi nhận hoàn vượt gợi ý trong trần tiền đã thu như trước. Nguồn hoàn trong trường hợp đó dùng toàn bộ lô đã cấp. Ví điểm vẫn theo cơ chế hiện hành, có kiểm tra cùng tiền tệ; việc tách sổ tín dụng và giữ trọn phần lẻ là C8.

## Dữ liệu cũ và V92

Migration lấy giá từ chứng từ có thể xác định:

- REGISTRATION: tổng invoice CONFIRMED gắn đơn, chỉ khi có một lô mua của đơn.
- TOPUP_ONLINE / MANUAL / POINTS: request PAID gắn đúng thẻ.
- STANDALONE: giá chụp khi cấp thẻ.
- TOPUP_STAFF_FREE: 0.
- TOPUP_STAFF_PAID cũ: chỉ khi thẻ có đúng một lần nạp có tiền và một invoice nạp CONFIRMED. Không ghép theo thời gian gần nhau.

Tiền tệ ưu tiên bản chụp trên phiếu thu/yêu cầu nạp. Khi chứng từ cũ không có tiền tệ, migration dùng quốc gia hiện tại của cơ sở, kế thừa root nếu thiếu, theo quy ước cũ của `CurrencyResolver`; cần đối chiếu riêng cơ sở từng đổi quốc gia. Đây không thay thế C11 (tiền tệ trên chứng từ).

LEGACY_KEY gộp nhiều lần mua, TRANSFER_IN cũ không có nguồn giá và staff topup không có ghép chứng từ chắc chắn giữ NULL. Cần đối soát các lô này trước khi triển khai thao tác hoàn tiền. Không tự chia bình quân để che phần thiếu lịch sử. Chưa có màn hình/API bổ sung chứng cứ cho giá lịch sử; cần phương án chuyển dữ liệu được duyệt khi rollout.

Truy vấn rà soát lô của thẻ hiện hành:

```sql
SELECT e.id, e.student_id, e.class_id, e.moov_pass_key_id,
       e.ref_type, e.ref_id, e.quantity, e.lot_amount, e.lot_currency
FROM session_ledger e
JOIN moov_pass_keys k ON k.id = e.moov_pass_key_id AND k.class_id = e.class_id
WHERE e.quantity > 0 AND e.entry_type <> 'CONSUME_REVERSAL'
  AND (e.lot_amount IS NULL OR (e.lot_amount > 0 AND e.lot_currency IS NULL))
  AND (k.revoked_at IS NULL OR k.revoked_reason = 'FROZEN')
ORDER BY e.student_id, e.class_id, e.created_at, e.id;
```

## Kiểm tra và phần tiếp theo

Các test mới: `SessionLotAccountingTest`, `SessionPurchasePricingTest`, `SessionLotRefundTest`, `SessionLotsIT`, `SessionLotMigrationIT` (fixture backfill có trường hợp thiếu giá/ghép chứng từ không chắc chắn). Fixture `EnrollmentChangeIT` / `EnrollmentExitIT` đã dùng lô có chứng từ và bút toán tiêu khớp thẻ thay vì chỉ sửa số dư trực tiếp.

Đã xác minh local: toàn bộ Java main/test biên dịch bằng `javac`; 87 unit test liên quan qua bằng JUnit Launcher. PostgreSQL 16.15 ở chế độ single-user, không mở socket, đã chạy qua 93 file migration từ V0 tới V92 và bộ SQL fixture/assert backfill. Khi kiểm tra schema offline, các chỉ mục CONCURRENTLY của migration cũ được tạo như chỉ mục thường trong DB tạm; V92 chạy nguyên văn. Kiểm tra này xác minh SQL/schema/backfill, chưa thay thế Flyway/JPA/API integration.

Gradle bị chặn lúc lấy địa chỉ mạng; 33 integration test được chọn không khởi động context vì PostgreSQL nhúng không mở được socket (`Operation not permitted`). Cần chạy lại trên môi trường cho phép socket PostgreSQL:

```bash
bash gradlew test --tests '*SessionLot*' --tests '*SessionPurchasePricingTest' \
  --tests '*SessionLedgerIT' --tests '*EnrollmentChangeIT' --tests '*EnrollmentExitIT' \
  --tests '*LeftoverRuleIT' --tests '*EnrollmentTermsIT'
```

A5-04 được nối tiếp ở V93. Chưa làm: dùng tín dụng trừ học phí/rút huỷ lớp (C8), đưa `consumedValue` theo lô vào báo cáo doanh thu đã thực hiện (A2-07/C12), FE hiện giá lô và trạng thái đối soát. Chưa chốt C2 để merge khi Flyway/JPA/API integration chưa chạy được; SQL/schema/backfill đã được kiểm tra bằng PostgreSQL single-user.
