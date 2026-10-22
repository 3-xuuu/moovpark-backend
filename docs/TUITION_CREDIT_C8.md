# C8 — Tín dụng học phí riêng

Bản lõi backend ngày 2026-10-22, commit `d1642426`, nhánh `audit/sprint1-p0`, migration V94 nối nền V93. V96/V97 đã commit `9b16082a`: đối soát CREDIT lịch sử và chuyển phần còn lại có nguồn xác định. Bản tiếp V98 thêm chứng cứ phân bổ cho giao dịch tiêu điểm trộn nguồn. Trạng thái: **đang làm**, chưa triển khai. Thứ tự làm tiếp được theo dõi tại [kế hoạch audit, mục 7](BUSINESS_AUDIT_2026-10-19.md#kế-hoạch-tiếp-theo-sau-c8v94).

## Đã nối

- Rút lớp chọn `TUITION_CREDIT` ghi tiền vào `tuition_credit_ledger` của học viên, đúng tiền tệ và đơn vị nhỏ nhất. Request cũ `WALLET_CREDIT` được chuẩn hoá thành `TUITION_CREDIT`; response và bản ghi mới dùng tên mới. Không tạo ví, điểm, `POINT_TOPUP` hay hoá đơn thu tiền mới. Không cần phụ huynh chính, chương trình điểm hoặc gói có ví.
- Huỷ lớp tự ghi tín dụng 100% giá trị lô chưa học vào sổ này. Lịch sử lô thiếu chứng từ vẫn phải đối soát trước khi trả giá trị. Luồng huỷ lớp hiện vẫn xử lý từng học viên và trả `failures`.
- Bút toán `ENROLLMENT_REFUND` đảo đúng phần doanh thu gốc và cung cấp nguồn cho từng khoản tín dụng. Tín dụng giữ `source_revenue_id` và `custodian_node_id`; tổng tín dụng phải bằng số tiền được đảo.
- Phiếu học phí `DUE` có thể trả **toàn bộ** bằng tín dụng cùng học viên, cùng cây tenant và tiền tệ. FIFO theo lần cấp, trừ phần đã áp trước đó. Thiếu số dư thì rollback, không trừ một phần.
- Có khoá phiếu và tài khoản tín dụng ổn định trước khi đọc lại sổ để ngăn hai phiếu cùng tiêu một số dư. Unique `(charge_id, credit_entry_id)` chặn trùng nguồn. Trigger PostgreSQL kiểm tra nguồn, học viên, tenant, tiền tệ, người giữ tiền và trần số dư của từng lần cấp.
- Cấp buổi/ghi danh dùng lõi xác nhận thanh toán hiện có; invoice có `payment_method=TUITION_CREDIT`, `tuition_credit_charge_id`, giá đầy đủ của phiếu, không có ngân hàng/merchant thu mới. Doanh thu học phí mới tách theo người giữ tiền gốc. Cấp tín dụng là giảm doanh thu; dùng tín dụng là ghi doanh thu học phí mới, không thu tiền mới.
- Gửi lặp phiếu đã `PAID` trả invoice hiện có sau kiểm quyền. Xác nhận và cấp buổi lỗi sẽ rollback cả khoản trừ tín dụng. Đường huỷ đơn đảo toàn bộ bị chặn cho invoice trả bằng tín dụng; phải rút lớp qua luồng tín dụng/hoàn để không mất khoản đã trả.
- Thông báo rút/huỷ lớp ở tám ngôn ngữ nói tín dụng học phí. Bảng CSV nạp điểm/VAT bỏ các lần nạp kênh `CREDIT` lịch sử. Đã bỏ hàm tạo điểm từ rút lớp.

## API

`POST /api/app/tuition-charges/{chargeId}/pay-with-credit`: phụ huynh có quyền `PAY` trên học viên.

`POST /api/partner/tuition-charges/{chargeId}/pay-with-credit`: chủ trường/chi nhánh hoặc lễ tân/sales/kế toán, đúng phạm vi học viên và nơi bán của phiếu, có quyền xác nhận thanh toán trong cấu hình tài chính.

Hai API không nhận số tiền/root/student do client tự chọn. Response `{chargeId, invoiceId, status}`. Số tiền lấy từ phiếu đã khoá.

API xem số dư từ V93 tiếp tục cộng cả dòng cấp dương và áp học phí âm, tách theo tiền tệ; không lộ chi tiết nguồn tiền cho gia đình.

## Còn phải làm trước khi chốt C8/A5-02

1. Đối soát và chuyển `PointTopup.channel=CREDIT` lịch sử. **V96–V98 có công cụ đối soát, chuyển phần còn lại và ghi nhận phân bổ có chứng cứ cho REDEEM/REFUND trộn nguồn**, xem bên dưới. Điều chỉnh điểm nạp ADJUST, bút toán mồ côi và lịch sử thiếu chứng từ vẫn cần xử lý riêng; chưa tự chuyển các trường hợp đó. Copy nguyên amount sẽ cấp lại phần đã tiêu và vẫn để điểm cũ dùng được.
2. Thanh toán kết hợp tín dụng + tiền mới, áp một phần, học phí nạp thêm buổi và chênh lệch chuyển lớp chưa hỗ trợ. Bản này chỉ dùng tín dụng trả đủ một `TuitionCharge`.
3. Q13: cho phụ huynh chọn chuyển lớp hoặc hoàn ngoài hệ thống khi trung tâm huỷ lớp; chưa có luồng lựa chọn này. Hiện hành vẫn tự cấp tín dụng. V99 đã tách trạng thái đang huỷ và chỉ đóng khi hết ghi danh/đơn cần xử lý; lỗi giữ trạng thái để chạy lại, không cấp lại phần đã thành công. Xem [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md); chưa coi Q13 đã hoàn tất.
4. FE cần nút thanh toán bằng tín dụng và tên kết quả mới; dữ liệu lịch sử vẫn giữ `WALLET_CREDIT`. Báo cáo thu tiền phải phân biệt invoice `TUITION_CREDIT` với tiền thu mới; các báo cáo tổng invoice cũ cần được nối trong A2-07/C12.
5. Chạy Flyway/JPA/HTTP và tranh chấp thanh toán trên môi trường cho phép socket trước khi merge/deploy.

## Tiếp tục ngày 2026-10-22 — CREDIT lịch sử, V96

Đã thêm `LegacyTuitionCreditService` và API vận hành, chỉ dành cho `SYSTEM_ADMIN`. V95 thuộc nhánh Talent Wallet riêng, không có trên `audit/sprint1-p0`; V96–V98 không phụ thuộc V95. Không chạy chuyển số dư lúc khởi động hoặc tự copy dữ liệu trong migration.

- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits?page=0&size=50`: báo cáo phân trang, tối đa 100 dòng/trang, lọc `CREDIT` đúng root. Trạng thái `READY`, `REVIEW_REQUIRED` (kèm lý do), `MIGRATED`.
- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}`: xem từng khoản và lấy `quoteHash` khi đủ điều kiện.
- `POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/migrate`, body `{"quoteHash":"<hash từ preview>"}`: kiểm tra lại sau khi khoá lần nạp và đọc mới ví có khoá. Không nhận số tiền, học viên hay mệnh giá từ client. Quote cũ bị từ chối nếu lịch sử/số dư đã đổi; khoản đã chuyển trả kết quả cũ.

Điều kiện chuyển: lần nạp CREDIT/PAID không có thưởng; đúng một dòng TOPUP khớp số điểm; sổ khớp số dư qua từng dòng; đúng một exit WALLET_CREDIT cùng học viên/root và số tiền. Phải có POINT_TOPUP đúng tiền/người giữ tiền và ENROLLMENT_REFUND gốc đủ số tiền, chưa có tín dụng hoặc xử lý nguồn trùng. Tiền tệ lấy bản chụp lần nạp, giữ đủ đơn vị nhỏ nhất, không đọc mệnh giá điểm hiện tại.

**Giới hạn tại V96, trước bản V97 bên dưới:** sổ cũ chỉ lưu lô điểm thưởng, không lưu điểm nạp đã tiêu từ lần nạp nào. Do đó bất kỳ hoạt động trừ điểm nạp sau lúc cấp CREDIT đều vào `PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE`, kể cả tiêu rồi huỷ đơn, hoàn hết, huỷ nạp hoặc số dư được nạp bù. Không suy FIFO lịch sử hay lấy `min(số dư ví, số điểm CREDIT)`. Trừ thưởng riêng không ảnh hưởng; chuyển khoản CREDIT khác đã đối soát cũng không tiêu nguồn này. Các trường hợp thiếu chứng từ, sai tài khoản, sai tiền tệ hoặc sai nguồn có lý do riêng. Chưa có API nhập chứng cứ hay chuyển phần còn lại của lô đã tiêu; mục CREDIT lịch sử vẫn **đang làm**.

Một transaction ghi ba sổ: trừ đúng điểm nạp bằng `CREDIT_MIGRATION`, đảo POINT_TOPUP bằng `POINT_CREDIT_MIGRATION` và cấp `EXIT_CREDIT` theo học viên. Không đảo ENROLLMENT_REFUND lần nữa, không tạo invoice/thu tiền mới, không thay exit hoặc topup lịch sử. Ví đang khoá/chương trình điểm đã tắt vẫn xử lý được. Biên nhận `legacy_tuition_credit_migrations` nối ba bút toán; PK/unique và trigger kiểm tra nguồn, số điểm, số tiền, tiền tệ, học viên, người giữ tiền và actor. Lỗi ghi sổ làm rollback toàn bộ; gửi đồng thời khoá cùng topup/ví. Đây là chuyển doanh thu điểm thành nghĩa vụ tín dụng; tách tiền thu/thực hiện doanh thu trên báo cáo vẫn thuộc C12.

Kiểm chứng bản V96: main/test Java biên dịch bằng dependency cache, **180 unit test qua** (27 ca mới về policy/service/ví, 153 ca hồi quy). **97 migration V0–V96** và fixture V96 qua PostgreSQL 16.15 single-user trong database mới; chỉ mục CONCURRENTLY cũ được dựng thường trong DB scratch. Fixture chặn sai tài khoản/tiền tệ/số tiền/custodian/actor, điểm trừ sai, nguồn đảo sai, topup đã huỷ và biên nhận trùng. SQL offline không thay thế Flyway/JPA/API.

Đã thêm 5 integration test cho HTTP/quyền admin, gửi lặp, rollback, hai yêu cầu đồng thời và fixture SQL. Cả 5 chưa chạy assertion vì Spring context không tạo được EmbeddedPostgres: `java.net.SocketException: Operation not permitted`. Gradle wrapper còn không ghi được lock trong cache read-only. Cần chạy lại ở môi trường cho phép socket/cache ghi trước khi merge:

```bash
bash gradlew test --tests '*LegacyTuitionCredit*' --tests '*TuitionCredit*' \
  --tests '*PointWalletServiceIntegrationTest' --tests '*EnrollmentExitIT'
```

## Tiếp tục ngày 2026-10-22 — phần còn lại có nguồn xác định, V97

`LegacyPaidPointAccounting` dựng lại điểm nạp từ sổ bất biến, kiểm tra từng số dư và giữ nguồn TOPUP. Chỉ phân bổ tự động khi có đúng một nguồn điểm khả dụng tại thời điểm trừ, hoặc thao tác trừ lấy hết mọi nguồn. Không áp FIFO ngược cho dữ liệu cũ.

- REDEEM/REFUND trừ đúng nguồn khi chứng minh được; trừ điểm thưởng riêng không đổi điểm nạp.
- REDEEM_VOID khôi phục đúng nguồn của đơn gốc và đúng số điểm đã trừ. Thiếu đơn gốc, sai số điểm hoặc trả cùng đơn hai lần thì dừng đối soát.
- TOPUP_VOID và CREDIT_MIGRATION chỉ trừ nguồn được chỉ định, không lấy bù từ nguồn khác. Bút toán CREDIT_MIGRATION phải có biên nhận V96/V97 khớp; bút toán mồ côi không được dùng làm chứng cứ.
- Tại V97, nhiều nguồn và chỉ tiêu một phần trả `POINT_LOT_ALLOCATION_REQUIRED`; V98 bên dưới bổ sung API chứng cứ cho trường hợp này. Điều chỉnh điểm nạp vẫn trả `PAID_ADJUSTMENT_REQUIRES_EVIDENCE` và chưa tự phân bổ.

API preview/migrate hiện có giữ đường dẫn và request. `READY.points`/`READY.amount` là phần có thể chuyển lần này. Không còn điểm được xác minh thì `NO_REMAINING`, amount/points bằng 0. Đã có biên nhận và hiện không còn phần để chuyển thì trả `MIGRATED` theo biên nhận gần nhất; đây không phải tổng số dư tín dụng. Số dư theo học viên vẫn đọc từ sổ tín dụng.

Thêm `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/point-history`, chỉ SYSTEM_ADMIN. Response có `walletId` và `accounting`: số điểm còn lại theo topup nếu đủ chứng cứ, hoặc `reason`, `entryId` gây mơ hồ và `availableAtEntry` để đối chiếu chứng từ. Không trả bản phân bổ giả khi dựng lại chưa hoàn tất; kiểm root của cả topup và ví trước khi trả lịch sử.

V97 thêm `legacy_tuition_credit_conversions` với biên nhận theo từng dòng trừ điểm và quoteHash; lần chuyển tiếp giữ nguyên exit/topup lịch sử. Cấp `LEGACY_POINT_CREDIT` dương, liên kết `point_migration_ledger_id`; dùng tín dụng trả học phí vẫn qua bộ phân bổ V94. Trừ điểm, đảo phần POINT_TOPUP tương ứng và cấp tín dụng cùng transaction. Biên nhận V96 tiếp tục dùng nguyên trạng cho khoản chuyển đủ chưa từng tiêu.

Ví dụ: CREDIT 100 điểm có giá trị 10,01 USD, đã tiêu 40 điểm từ nguồn duy nhất. Chuyển 60 điểm còn lại thành 6,00 USD. Sau đó đơn cũ bị huỷ, 40 điểm trả về nguồn cũ; preview mới chuyển tiếp 4,01 USD. Gửi lại quote đầu chỉ trả biên nhận 6,00 USD, không trừ 40 điểm mới về. Tổng tiền qua mọi lần bằng 10,01 USD, tổng điểm không vượt 100. Tiền từng lần bằng phần nguyên theo đơn vị nhỏ nhất của giá trị **tổng điểm đã chuyển**, trừ tổng tiền đã cấp; không làm tròn riêng từng lần rồi mất phần lẻ. Phần dương nhỏ hơn đơn vị tiền tệ trả `POINT_VALUE_BELOW_MINOR_UNIT`, không tự trừ điểm với số tiền 0.

### Tương thích và rollback V97

- Readers: số dư gia đình và bộ phân bổ tín dụng V94 đọc mọi dòng cấp dương, kể cả LEGACY_POINT_CREDIT. Writers: service V97 ghi biên nhận từng phần; lõi ví giữ quyền đổi số dư; luồng V96 giữ biên nhận chuyển đủ.
- Schema chỉ mở rộng cột/bảng/kind. Không sửa hoặc xoá bút toán, exit, topup và biên nhận V96. Unique cho EXIT_CREDIT vẫn giữ; loại cấp từng phần có khoá riêng theo dòng trừ điểm.
- Rollout: dựng V96 rồi V97, kiểm schema/JPA/API và đối soát trước khi gọi migrate trên dữ liệu thật. Đây chưa phải triển khai đã chạy.
- Nếu cần lùi ứng dụng về V96, giữ schema V97 cùng các dòng tín dụng/biên nhận đã ghi. Reader/bộ phân bổ V96 vẫn đọc tiền đã cấp; writer cũ dừng khoản có lịch sử tiêu/chuyển thay vì cấp trùng. Không drop V97 hoặc cộng điểm ngược tự động: tín dụng có thể đã được dùng trả học phí. Sửa giao dịch tiền cần quy trình đối soát riêng.

### Kiểm chứng V97

Main/test Java đã biên dịch bằng dependency cache; **202 unit test qua**, gồm 22 ca mới so với V96. **98 migration V0–V97** qua PostgreSQL 16.15 single-user trong database mới; CONCURRENTLY cũ dựng thành index thường trong DB scratch. Fixture V96/V97 qua: giữ biên nhận V96, chặn chuyển lại khoản V96, giữ cent cuối qua hai lần chuyển, chặn sai tài khoản/nguồn/điểm/tiền và vượt trần gốc. Kiểm SQL này không thay thế Flyway/JPA/API.

Có 10 integration test về API/quyền, gửi lặp, hoàn điểm sau chuyển từng phần, rollback, hai yêu cầu đồng thời và schema V96/V97. Cả 10 không chạy được assertion vì Spring context thất bại khi EmbeddedPostgres mở socket: `java.net.SocketException: Operation not permitted`. Cần chạy lại trong môi trường cho phép socket PostgreSQL trước khi merge/deploy.

```bash
bash gradlew test --tests '*LegacyTuitionCredit*' --tests '*LegacyPaidPointAccountingTest' \
  --tests '*TuitionCredit*' --tests '*PointWalletCreditMigrationTest' \
  --tests '*PointWalletServiceIntegrationTest' --tests '*EnrollmentExitIT'
```

## Tiếp tục ngày 2026-10-22 — chứng cứ phân bổ điểm trộn nguồn, V98

Nhánh thực hiện: `audit/sprint1-p0`. V96/V97 được đưa sang nhánh này tại `9b16082a`; các thay đổi Talent Wallet nằm ở nhánh riêng. V98 chỉ thêm chứng cứ vận hành, không sửa lịch sử tài chính và không tự chuyển số dư lúc khởi động.

`point-history` trả thêm `reviewHash` và danh sách `reviews` có dòng trừ điểm, nguồn topup, số điểm, mã chứng từ, người xác nhận và thời điểm. Khi `accounting.reason=POINT_LOT_ALLOCATION_REQUIRED`, người vận hành đối chiếu chứng từ thật rồi xác nhận phân bổ của **giao dịch mơ hồ đầu tiên**. Phần mềm kiểm tra bảo toàn số điểm và phạm vi tài khoản; người xác nhận chịu trách nhiệm nội dung chứng từ. API lưu tham chiếu `evidenceRef`, không tải hay xác thực nội dung tài liệu bên ngoài.

`POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/allocation-reviews`, chỉ SYSTEM_ADMIN:

```json
{
  "reviewHash": "<64 ký tự hex từ point-history mới nhất>",
  "evidenceRef": "archive/receipt-12345",
  "debitLedgerId": 300,
  "portions": [
    { "topupId": 10, "points": 30 },
    { "topupId": 11, "points": 50 }
  ]
}
```

Trong ví dụ, giao dịch 300 thực trừ 80 điểm nạp; chứng từ xác nhận lấy 30 điểm từ CREDIT 10 và 50 điểm từ lần nạp 11. Tổng phải đúng 80, mỗi phần dương, không trùng nguồn và không vượt số điểm nguồn còn có tại thời điểm trừ. Nguồn phải đã tồn tại trước dòng trừ, thuộc cùng ví/root và khớp TOPUP gốc. Snapshot thay đổi thì mở lại `point-history`; không gửi số tiền hoặc phần tín dụng muốn được cấp.

Một request nhận tối đa 100 nguồn. Nhiều giao dịch mơ hồ được xác nhận lần lượt; response có thể chỉ ra giao dịch tiếp theo còn thiếu chứng cứ. Cần xác nhận hết các giao dịch mơ hồ liên quan trước khi preview có thể cấp quote chuyển. Sổ điểm được kiểm tra toàn bộ chuỗi số dư, kể cả các dòng sau chỗ chưa phân bổ.

Request chỉ ghi `legacy_point_allocation_reviews`, **không đổi số dư điểm, tín dụng hoặc doanh thu**. Gửi lại đúng phân bổ và mã chứng từ trả dữ liệu hiện có, giữ người xác nhận đầu tiên. Thay phân bổ/mã chứng từ đã ghi bị từ chối. Trigger PostgreSQL chặn UPDATE/DELETE, kiểm cùng nguồn/tenant/người xác nhận và kiểm tổng các phần đúng số điểm trừ khi commit; khoá dòng trừ bảo vệ cả người ghi ngoài service. Ghi một phần rồi lỗi sẽ rollback cả nhóm.

Sau khi đối soát, gọi preview/migrate cũ để chuyển tiền qua transaction tài chính V97. Dựng lại sổ dùng phân bổ đã xác nhận thay cho việc đoán FIFO. REDEEM_VOID khôi phục đúng các nguồn trong chứng cứ, không dùng số dư mới để suy ngược. Ví có CREDIT 100 điểm giá 10,01 USD và 100 điểm nạp khác; đơn tiêu 80 điểm được xác nhận lấy 30/50. Lần chuyển đầu chỉ lấy 70 điểm CREDIT, cấp 7,00 USD và còn 50 điểm nạp khác. Khi đơn bị huỷ, 30 điểm CREDIT và 50 điểm nạp khác được trả đúng nguồn; lần chuyển tiếp lấy 30 điểm, cấp 3,01 USD, giữ nguyên 100 điểm của nguồn nạp khác.

### Phạm vi còn lại và rollback V98

- Chỉ nhận chứng cứ cho REDEEM/REFUND trộn nguồn. ADJUST điểm nạp, trả đơn sai số điểm, khoản trừ mồ côi, lịch sử thiếu giá hoặc sai số dư vẫn dừng để đối soát riêng. Chứng cứ không dùng để bỏ qua các kiểm tra tiền tệ/exit/nguồn doanh thu của V96/V97.
- Chưa có thao tác sửa hoặc thu hồi chứng cứ. Phát hiện chứng cứ sai thì dừng chuyển khoản liên quan và đối soát riêng; không sửa sổ cũ hoặc tự cộng lại điểm, vì tín dụng có thể đã được dùng.
- Có thể lùi ứng dụng về V97 trong khi giữ schema/chứng cứ V98. Reader tín dụng vẫn đọc tiền đã cấp; writer V97 không hiểu chứng cứ mới sẽ dừng ở giao dịch trộn nguồn thay vì tự cấp lại. Không drop bảng hoặc xoá biên nhận/tín dụng đã tạo khi rollback.
- C8 vẫn chưa chốt: còn xử lý dữ liệu thật, các trường hợp nêu trên, Q13, thanh toán kết hợp, FE/báo cáo và xác minh integration.

### Kiểm chứng trên nhánh audit

Toàn bộ Java main/test biên dịch bằng dependency cache. **221 unit test qua** (19 ca thêm so với V97). **98 migration hiện có trên `audit/sprint1-p0`, từ V0 đến V98 và không có V95**, cùng fixture V96/V97/V98 qua PostgreSQL 16.15 single-user trong database mới. Các số 97/98 migration ở phần kiểm chứng V96/V97 trước đó bao gồm V95 của cây Talent lúc kiểm tra; lần này kiểm lại đúng nhánh audit. Chỉ mục CONCURRENTLY cũ được dựng thường trong DB scratch; V98 chạy nguyên văn.

Fixture V98 kiểm phân bổ đủ/thiếu/thừa, sai root/ví/nguồn, nguồn chưa tồn tại lúc tiêu, metadata nhóm không khớp, trùng nguồn và cấm sửa/xoá chứng cứ. Unit test kiểm snapshot cũ, gửi lặp, thứ tự đối soát, không đổi sổ tài chính và trả đơn về nguồn đã xác nhận. Bộ chọn **15 integration test** cho HTTP/phân quyền, chứng cứ đồng thời/rollback, chuyển tín dụng và schema không khởi động được context vì `java.net.SocketException: Operation not permitted`; chưa có assertion Spring/API nào chạy. Cần môi trường cho phép socket trước khi merge/deploy.

```bash
bash gradlew test --tests '*LegacyPointAllocation*' --tests '*LegacyTuitionCredit*' \
  --tests '*LegacyPaidPointAccountingTest' --tests '*TuitionCredit*' \
  --tests '*PointWalletCreditMigrationTest' --tests '*PointWalletServiceIntegrationTest'
```

## Kiểm chứng bản lõi V94

Main/test Java biên dịch bằng dependency cache; 153 unit test liên quan qua khi chạy JUnit trực tiếp. 30 Spring/Flyway/API integration test không khởi động được context vì EmbeddedPostgres gặp `java.net.SocketException: Operation not permitted`; chưa có assertion API nào được thực thi. SQL V0–V94 (95 migration) chạy trên PostgreSQL 16.15 single-user trong database mới; index `CONCURRENTLY` của migration cũ được dựng thường trong DB scratch offline. Fixture V94 kiểm tiền lẻ, trần số dư, sai tenant/học viên/tiền tệ/người giữ tiền và chống trùng nguồn. Đây là kiểm SQL/schema/constraint, không thay thế Flyway/JPA/API.

Test tập trung: `TuitionCreditServiceTest`, `TuitionCreditPaymentServiceTest`, `TuitionCreditRevenueTest`, `EnrollmentExitCreditTest`, `SessionLotRefundTest`; API/SQL fixtures: `EnrollmentExitIT`, `EnrollmentTransferIT`, `TuitionCreditMigrationIT`, `PointTopupFlowIT`.
