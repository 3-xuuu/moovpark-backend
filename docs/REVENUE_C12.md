# C12 — Các chỉ số doanh thu

C12 đang làm trên `audit/sprint1-p0`; chưa commit/triển khai. Phần 1 đã thống
nhất tổng doanh thu có dấu; phần 2 có báo cáo giá trị buổi theo ngày ghi sổ
của một lớp. Phần 3 trừ hoàn ngoài đã xác minh khỏi custody. Còn tiền thu
thuần đầy đủ, tín dụng dùng lại trong custody, C11 và báo cáo theo ngày dạy.

## Phần 1 — Doanh thu thuần theo sổ

Doanh thu thuần ở đây là tổng **mọi dòng có dấu** `revenue_ledger.gross_amount`
trong cùng phạm vi và thời gian, trước chia hoa hồng. Tên response cũ như
`grossTotal`, metric `REVENUE` và method `aggregateGrossByBranch` giữ nguyên để
tương thích. Đây không phải tiền mới thu hoặc doanh thu đã dạy.

Đã sửa ba truy vấn: dashboard matrix, dashboard trend và breakdown đóng góp
partner. Cả ba tính dòng đảo đăng ký/sự kiện, hoàn học phí và điều chuyển. Tổng
đóng góp partner nay khớp tổng theo source. Churn vẫn đếm riêng, không bị thay
bằng số tiền. Phạm vi root/chi nhánh được phép, kỳ hiện tại/kỳ trước và cách
nhóm ngày/tháng giữ nguyên. Có hoạt động bị đảo hết vẫn hiện 0; không có giao
dịch vẫn vắng khỏi map.

Ví dụ thu 2.000.000 và đảo 1: kết quả 1.999.999, thay vì giữ 2.000.000. Ví dụ
fixture đủ nguồn gồm sự kiện/đảo triệt tiêu, hoàn học phí -200.000, chuyển lớp
OUT/IN triệt tiêu, nạp điểm 100.000, tiêu điểm/bù triệt tiêu và học phí trả tín
dụng 50.000 cho tổng 1.949.999. Học phí trả tín dụng vẫn là doanh thu được ghi
nhận; không đồng nghĩa có tiền mới vào két.

Tỷ lệ payroll chỉ tính khi mẫu số doanh thu thuần dương. Mẫu số hiện tại bằng
0/âm thì không hiện tỷ lệ; kỳ trước bằng 0/âm thì không tính tỷ lệ kỳ trước
hoặc xu hướng. Payroll 250 trên doanh thu 1.000 là 25%.

### Giới hạn còn lại

- Phần 1 giữ bộ lọc custody/settlement. Phần 3 bên dưới trừ hoàn ngoài đã
  xác minh; việc cấp và dùng lại tín dụng trong báo cáo tiền vẫn còn mở. Không
  lấy tổng invoice hoặc net revenue làm tiền thu mới.
- C11 chưa có snapshot tiền tệ đầy đủ cho mọi chứng từ/sổ doanh thu lịch sử.
  Các màn hình cũ vẫn có giới hạn suy tiền tệ từ partner; phần 1 không chứng
  minh an toàn khi một phạm vi chứa nhiều tiền tệ.
- A2-07 cần báo cáo theo lô đã tiêu, tách với net revenue theo thanh toán. Chưa
  nối UI, export hoặc chuẩn hoá tên trên mọi màn hình.
- Thay đổi làm số doanh thu và mẫu số payroll trên dashboard giảm đúng phần
  đã đảo. Không sửa lịch sử tài chính, kỳ đối soát đã chốt hoặc chính sách phí.

### Kiểm chứng phần 1

Toàn bộ Java main/test biên dịch được; **285 unit test qua**. Fixture lấy chính
query annotation hiện có, chạy trên PostgreSQL 16.15 single-user với bảng tạm.
Trước vá thất bại ở tổng có dòng đảo; sau vá cả sáu query đối chiếu qua, gồm
matrix/trend/breakdown/source/churn/custody. Hai JPQL breakdown được đổi tên
property sang cột để kiểm SQL; đây không chứng minh Hibernate binding.

Rà soát độc lập: 6/6 tiêu chí có assertion, phát hiện **15/15 lỗi thử nghiệm**
(10 SQL, 5 Java). Không phát hiện lỗi production. **30 integration test** được
chọn nhưng context thất bại vì EmbeddedPostgres bị chặn socket; chưa có bằng
chứng JPA/HTTP/performance runtime. Không thay migration nên không chạy lại
migration chỉ vì phần báo cáo này.

Spec: [net-revenue-reporting/spec.md](../.specs/features/net-revenue-reporting/spec.md).
Rà soát: [validation.md](../.specs/features/net-revenue-reporting/validation.md).

## Phần 2 — Giá trị buổi đã tiêu theo ngày ghi sổ

API chỉ đọc dành cho CENTER/COMPLEX/PARTNER/ACCOUNTANT, đúng phạm vi nơi bán
của lớp:

`GET /api/partner/revenue/classes/{classId}/earned?from=2026-09-01&to=2026-09-30`

```json
{
  "classId": 10,
  "from": "2026-09-01",
  "to": "2026-09-30",
  "basis": "POSTED_SESSION_VALUE",
  "amounts": [{"currencyCode": "VND", "amount": 600000}],
  "chargedSessionChange": 6,
  "freeSessionChange": 0,
  "unresolvedSessionsAtStart": 0,
  "unresolvedSessionsAtEnd": 0,
  "complete": true
}
```

Tính từ FIFO hiện có của C2, không viết lại thuật toán giá. Lô 10 buổi
1.000.000 VND rồi nạp 10 buổi 3.000.000 VND: tiêu 6 buổi đầu ghi 600.000,
không lấy giá bình quân. Sửa điểm danh trả về đúng giá lô gốc và giảm doanh
thu trong kỳ ghi bút toán sửa. CONSUME và ABSENCE_CHARGED tham gia; buổi tặng
có giá trị 0 và đếm riêng. FORFEIT/chuyển đi/nhận chuyển tự nó không ghi doanh
thu đã tiêu; sau khi tiêu lô chuyển đến mới tính giá quyết toán của lô đó.

Mỗi tiền tệ có một dòng, sắp theo mã; không cộng USD/VND và không suy tiền tệ
từ quốc gia hiện tại. Dòng có thay đổi tiền bằng 0 được bỏ. Lô 3 buổi 100 USD
được chia 33,33 / 33,34 / 33,33 theo làm tròn luỹ kế, tổng đúng 100 USD.

Ngày báo cáo là `session_ledger.created_at`, không phải ngày lịch dạy. API đọc
mọi lịch sử trước hết ngày `to`, so giá trị luỹ kế trước đầu `from` với cuối
`to`. Kỳ cũ không tự được dựng lại theo lịch buổi. Thẻ thu hồi/chuyển, lớp đã
đóng và học viên rút vẫn nằm trong lịch sử. Mỗi học viên được replay riêng,
không ghép bút toán mồ côi của nhiều trẻ vào cùng thẻ NULL.

Buổi nợ chưa có giá vẫn hiện chưa định giá. Ví dụ nợ 1 buổi từ tháng 8, tháng
9 nạp 2 buổi giá 600.000 VND: tháng 9 ghi nhận 300.000 VND khi có giá xác định,
không thêm một buổi đã tiêu lần nữa. `complete=false` nếu đầu hoặc cuối kỳ còn
phần chưa định giá. Số unresolved còn tính bút toán sửa không có lần tiêu gốc;
không được hiểu là số dư buổi hoặc tự lấy bằng số buổi tiêu ròng. Thiếu thẻ
hoặc giá không bị đổi thành giá 0. Báo cáo theo ngày lịch dạy là phạm vi khác, cần quy tắc ghi nhận riêng.

Lớp không có hoạt động trả amounts rỗng, số thay đổi bằng 0, complete=true.
API không đổi thẻ, buổi, tiền hoặc ghi danh. Phụ huynh/giáo viên/lễ tân/sales/
học vụ không được đọc báo cáo tài chính này; chủ chi nhánh không đọc lớp của
chi nhánh khác. Khoảng ngày đảo ngược/thiếu/ngày cuối không biểu diễn được trả
lỗi, mã nghiệp vụ `REVENUE_DATE_RANGE_INVALID` với khoảng ngày không hợp lệ.

### Kiểm chứng phần 2

Main/test Java biên dịch được; **297 unit test qua**, gồm 12 ca mới kiểm toàn
bộ payload, FIFO, sửa điểm danh, buổi tặng/vắng tính buổi, chia phần lẻ, tiền
tệ, chuyển/huỷ quyền, nợ, bút toán mồ côi, biên ngày và quyền đọc. Rà soát độc
lập map 8/8 tiêu chí, phát hiện **10/10 lỗi thử nghiệm** trong bản sao tạm.

**33 integration test** được chọn, gồm 3 ca HTTP mới, chưa chạy assertion do
EmbeddedPostgres bị chặn socket. Chưa xác minh HTTP/JPA hoặc tốc độ với lớp có
lịch sử lớn. API replay toàn bộ lịch sử của một lớp đến cuối kỳ; chưa có
snapshot/cache hoặc báo cáo cả chuỗi. Không sửa schema nên không chạy lại
migration cho phần này.

Spec: [session-earned-revenue/spec.md](../.specs/features/session-earned-revenue/spec.md).
Rà soát: [validation.md](../.specs/features/session-earned-revenue/validation.md).

## Phần 3 — A11-04, hoàn ngoài làm giảm tiền đang giữ

Hai query `custodyByBranchComplex` và `custodyZone` giờ tính cả dòng âm
ENROLLMENT_REFUND nếu `source_ref_id` nối tới exit có outcome
REFUNDED_OUTSIDE. Đây là bằng chứng vận hành đã ghi của khoản hoàn ngoài,
không phải tự kiểm sao kê ngân hàng hoặc thực hiện hoàn tiền mới.

Thu 1.000 rồi hoàn ngoài 400: bucket người giữ tiền còn 600, ở cả view root
và chi nhánh. Cấp TUITION_CREDIT/WALLET_CREDIT, khoản thiếu exit/outcome và đảo
đơn logic giữ cách loại hiện có. Chỉ loại nguồn ENROLLMENT_REFUND được nhận
lại; một registration/event reversal trùng số ID exit không thành hoàn ngoài.
Bucket chưa biết người giữ tiền vẫn giữ NULL; không gán về root bằng phỏng
đoán. Nếu kỳ chỉ có khoản hoàn 400, bucket hiện -400 trong kỳ đó.

Root/branch/date scope giữ nguyên, kể cả khi nhận lại dòng hoàn ngoài qua OR.
Cả trang Doanh thu và số sống của đối soát dùng hai query chung này. Kỳ đối
soát đã chốt vẫn trả snapshot; không tự tính lại hoặc đổi lịch sử. Không có
migration, ghi bút toán, thay chính sách phí hoặc gọi ngân hàng.

Phần này sửa khoản hoàn ngoài có đủ exit evidence. Custody vẫn chưa là sổ
cash movement đầy đủ: tín dụng dùng lại có thể bị tính như thu mới từ dòng
doanh thu dương. Phần đó và C11 còn phải làm, không đánh dấu toàn bộ C12 xong.

### Kiểm chứng phần 3

Trước vá, fixture lấy query annotation thật thất bại ở số tiền còn giữ 600.
Sau vá, query root/branch và kỳ chỉ có hoàn tiền qua PostgreSQL 16.15
single-user. Bộ sáu query net revenue phần 1 cũng vẫn qua. Chuyển tên property
JPQL sang cột để kiểm SQL không thay cho Hibernate/JPA.

Main/test Java biên dịch được; **327 unit test qua**, gồm 25 ca đối soát hiện
có kiểm số sống, snapshot đã chốt, quyền và vòng đời kỳ. Hai ca repository mới
có assertion cho 600/NULL/khác root/âm -400 và doanh thu không đổi. Rà soát độc lập map 6/6 tiêu chí, phát hiện **11/11 lỗi thử nghiệm**; 25 ca
đối soát được kiểm lại độc lập đều qua. **38 integration test** chưa chạy
assertion do context bị chặn socket. Chưa có bằng chứng JPA/API/đối soát sống
hoặc hiệu năng runtime.

Spec: [custody-external-refunds/spec.md](../.specs/features/custody-external-refunds/spec.md).
Rà soát: [validation.md](../.specs/features/custody-external-refunds/validation.md).

## Phần còn lại — tiền thu và tiền đang giữ

Lát V112, 2026-10-27: kỳ đối soát chốt mới lưu `collected_cash`,
`held_by_branch_cash`, `unknown_custody_cash` từ reader cash cùng lúc với
`held_by_root`. Trước đây dòng CLOSED suy tiền chi nhánh giữ bằng
`seller_gross - held_by_root`, nên phần học phí trả bằng tín dụng bị hiển thị
như tiền mặt. Cột mới để NULL cho kỳ đã chốt trước V112; reader giữ cách hiển
thị cũ cho các kỳ này, không suy hay ghi đè chứng cứ cash lịch sử. 27/27 test
settlement tập trung qua, gồm kỳ gross 100, cash 70 và ba bucket 40/20/10.
Java biên dịch; chưa chạy Flyway/JPA/HTTP hoặc đối soát dữ liệu thật. Rollback
ứng dụng cũ vẫn đọc được các cột cũ; chưa xoá cột mới hay sửa snapshot cũ.
V112 có CHECK: ba cột cash cùng NULL cho kỳ cũ, hoặc cùng có giá trị và tổng
bằng tiền chi nhánh giữ + root giữ + chưa rõ nơi giữ. Truy vấn chỉ đọc
`scripts/postgresql/audit_legacy_settlement_cash_snapshots.sql` liệt kê kỳ
CLOSED/SETTLED thiếu snapshot để kế toán rà thủ công; không tự tính lại từ sổ
hiện tại. Kiểm nghĩa CHECK và truy vấn bằng SQLite trên fixture tạm; chưa
chạy bản migration này trên PostgreSQL.

Lát V111, 2026-10-26: `POINT_TOPUP` lịch sử có top-up kênh `CREDIT` khớp đúng
`source_ref_id` và root được ghi `cash_movement_amount=0` khi trước đó là NULL.
Đây là chuyển giá trị học phí cũ vào điểm, không có tiền mới. Dòng khác root,
top-up thường, thiếu chứng từ nguồn và chứng cứ cash đã ghi không bị sửa.
V111 còn yêu cầu số tiền gốc, `zone_id=NULL` và người giữ là root khớp
chứng từ top-up; dòng sai cấu trúc giữ NULL để đối soát. Truy vấn audit có
danh sách riêng cho các dòng CREDIT sai cấu trúc.
Nếu một top-up có nhiều dòng `POINT_TOPUP`, V111 cũng giữ NULL cho cả nhóm;
truy vấn audit liệt kê nguồn trùng. Không tự chọn một dòng làm chứng cứ đúng.
Writer `recordPointTopup` cũng ghi cash 0 cho kênh CREDIT mới. Java biên dịch;
14/14 test writer qua. Bản V111 trước điều kiện bổ sung đã qua PostgreSQL 16.15
single-user trên DB tạm (6/6 dòng). Bản hiện tại có 10/10 dòng qua fixture SQL
tương thích SQLite; test migration Java đã biên dịch nhưng chưa chạy assertion
vì EmbeddedPostgres bị sandbox chặn socket. Chưa chạy bản hiện tại trên
PostgreSQL/Flyway hoặc đối soát dữ liệu thật.

Truy vấn chỉ đọc `scripts/postgresql/audit_revenue_cash_movement.sql` liệt kê
NULL cash theo root/nguồn/tiền tệ, dòng `POINT_TOPUP` kênh CREDIT có cash khác
0, nguồn `POINT_TOPUP` trùng và dòng CREDIT sai chứng cứ nguồn. Hai SELECT
ban đầu đã qua PostgreSQL 16.15 single-user trên fixture tạm; hai SELECT mới
chưa chạy PostgreSQL. Chưa chạy
trên dữ liệu thật; kết quả NULL của nguồn an toàn vẫn cần đọc theo loại nguồn,
không tự sửa ledger theo tổng gross.

Lát code tiếp 2026-10-26, reader custody: hai query `custodyByBranchComplex` và
`custodyZone` (dùng chung cho trang Doanh thu và đối soát sống) nay cộng
`cash_movement_amount` thay cho `gross_amount`. Dòng thiếu chứng cứ tiền chỉ lấy
gross khi nguồn không thể dùng lại tín dụng (`RevenueSourceType.cashEqualsGross()`:
bán vé quầy, vé sự kiện, đơn khách, các luồng điểm); dòng của nguồn có thể dùng tín dụng
(đăng ký, nạp buổi, chuyển lớp, rút lớp, chuyển CREDIT điểm) mà NULL được đếm là
chưa phân loại và cả hai reader ném `CUSTODY_CASH_REVIEW_REQUIRED` (HTTP 400), không
cộng gross và không coi là 0. Kỳ đã chốt vẫn dùng snapshot. Writer: `buildEntry` mặc định
cash = gross cho nguồn không dùng lại tín dụng (cả dòng đảo của chúng), nạp buổi trả
bằng điểm ghi cash = số tiền và `POINT_SPEND_OFFSET` lấy lại đúng số đó, chuyển CREDIT điểm
sang tín dụng ghi cash 0. V109 chỉ backfill dòng `REGISTRATION_FEE`/`MOOVPASS_TOPUP` của
root chưa từng có dòng nào trong `tuition_credit_ledger` (không thể dùng lại tín dụng);
dòng của root có tín dụng giữ NULL và cần đối soát. Không đổi doanh thu có dấu, số dư tín
dụng hay kỳ đã chốt. Kiểm chứng: Spring/Flyway/PostgreSQL thật qua
`CustodyExternalRefundIT` (4 ca, gồm 30+70,01 trộn, nạp buổi trả đủ tín dụng, rút lớp cấp
tín dụng và dòng cũ thiếu chứng cứ), `RevenueLedgerSchemaIT`, `CashMovementBackfillMigrationIT`,
`RevenueSourceTypeCashTest` (giữ danh sách JPQL khớp enum), test writer điểm/chuyển CREDIT;
mutation đổi query về cộng gross làm test tín dụng dùng lại đỏ. Frontend trang Doanh thu và
Đối soát hiện thông báo riêng cho mã lỗi. Chưa đối soát dữ liệu thật; chưa phân loại
lịch sử của root có tín dụng.

Lát code tiếp 2026-10-26, chuyển/rút lớp: V108 writer ghi
`cash_movement_amount=0` cho chuyển giá trị buổi cũ, dùng tín dụng trả chênh
lệch và rút lớp cấp tín dụng. Chuyển lớp thu thêm tiền mới ghi đúng phần thu;
hoàn ngoài có chứng cứ ghi khoản chi âm theo người giữ tiền gốc. 50/50 test
Java tập trung qua, gồm số tiền, nơi giữ và phần doanh thu vẫn giữ nguyên.
Reader custody chưa đổi và writer nguồn khác chưa phân loại đủ; chưa nghiệm
thu tiền đang giữ hay chạy Flyway/HTTP.

Lát code tiếp 2026-10-26: V108 thêm `revenue_ledger.cash_movement_amount`
nullable, giữ NULL cho lịch sử chưa có chứng cứ. Writer học phí C8 chụp 0 cho
phần tín dụng dùng lại, phần tiền mới bằng chính số đã thu; writer nạp buổi C8
chụp 0 khi dùng tín dụng và giữ số thu ở luồng nạp thông thường. `gross_amount`
vẫn là doanh thu có dấu. Java main/test biên dịch; 39/39 test tập trung qua
JUnit trực tiếp. Chưa chạy Flyway/PostgreSQL trong môi trường này, chưa đổi
query custody; **trang Doanh thu và settlement vẫn đọc `gross_amount`**, nên
chưa thể dùng các chỉ số đó như tiền thu đúng sau C8. Không backfill lịch sử.

Lát thiết kế 2026-10-26: [spec cash movement/custody](../.specs/features/cash-movement-custody/spec.md)
đã chốt tiêu chí kiểm cho phần còn lại; validator của skill qua 0 lỗi/0 cảnh
báo. Reader hiện cộng `gross_amount` ở cả trang Doanh thu và settlement, trong
khi writer C8 ghi doanh thu tín dụng cùng loại `REGISTRATION_FEE`/
`MOOVPASS_TOPUP` với tiền mới. `source_type` và `gross_amount` không đủ để suy
tiền thu từng dòng. Spec yêu cầu chứng cứ tiền riêng, xử lý lịch sử thiếu chứng
cứ bằng trạng thái cần đối soát và giữ snapshot kỳ đã đóng. Chưa đổi schema,
query hoặc số liệu trong lát thiết kế này.

Phần đầy đủ này chưa triển khai. Phần 3 đã nối hoàn ngoài có chứng cứ. Không
thể lấy bộ lọc `isReversal()` làm định nghĩa
chung cho cả doanh thu và tiền mặt:

| Tình huống | Doanh thu theo sổ | Tiền mới / tiền rời két |
| --- | --- | --- |
| Phiếu 100,01 USD trả 30 tín dụng + 70,01 CASH | 100,01 USD | Thu mới 70,01 USD |
| Nạp buổi 100 USD trả đủ tín dụng | 100 USD | 0 |
| Chuyển 800.000 VND giá trị cũ, áp thêm 800.000 tín dụng | OUT/IN có dấu theo nơi bán | 0 |
| Rút lớp cấp tín dụng 400.000 VND | Giảm 400.000 VND | 0 |
| Rút lớp ghi hoàn ngoài 400.000 VND | Giảm 400.000 VND | Chi ra 400.000 VND |
| Chuyển CREDIT điểm lịch sử sang tín dụng học phí | Đảo phần doanh thu điểm đã xác minh | 0 |

Các chỗ cần nối trong lát tiếp theo:

- `RevenueLedgerServiceImpl.recordRegistrationRevenue` đã tách nguồn tín dụng
  và phần thu thêm nhưng dòng sổ chưa có số tiền cash movement riêng. Chỉ cộng
  `gross_amount` sẽ coi việc dùng lại tín dụng là thu tiền mới.
- Các lần nạp dùng nhóm MOOVPASS_TOPUP theo thẻ. Không suy ngược một lần nạp
  cụ thể bằng cách chọn invoice mới nhất; nhiều khoản có thể cùng thẻ.
- `EnrollmentExitService` đã tách gọi `recordSessionLotCredit` và
  `recordSessionLotRefund`, nhưng cả hai dùng nguồn ENROLLMENT_REFUND trên sổ
  doanh thu. Phần 3 đã đọc outcome để trừ khoản hoàn ngoài; phần còn lại cần
  tách cash movement khỏi cấp/dùng tín dụng.
- Custody của trang Doanh thu và `SettlementServiceImpl` cùng dùng bộ lọc
  đảo mặc định, nhận lại hoàn ngoài có exit evidence. Các thay đổi cash tiếp
  theo cũng cần nối cả hai query để không lệch đối soát.
  Kỳ đã chốt phải tiếp tục dùng snapshot, không tự tính lại lịch sử.
- [C11/V104](CURRENCY_C11.md) đã thêm bản chụp tiền tệ từ nguồn vào receipt và
  revenue, giữ khi hoàn/đảo; lịch sử thiếu chứng cứ giữ NULL. Summary một tiền
  tệ và dashboard trung tâm đã chặn kỳ có nhiều mã/NULL và dùng nhãn ledger.
  Còn response chia nhóm, executive, settlement và reader khác. Không cộng
  khác tiền tệ hoặc coi quốc gia hiện tại là bằng chứng của giao dịch cũ.

Tiêu chí tối thiểu cho phần tiếp: chạy chuỗi thu tiền, cấp tín dụng, dùng lại,
rút lớp và hoàn ngoài qua nhiều kỳ; tiền thu mới không tăng khi dùng tín dụng,
tiền đang giữ giảm đúng khoản hoàn ngoài, tổng theo từng tiền tệ khớp nguồn
chứng từ. Cần kiểm HTTP/JPA và tranh chấp trên môi trường cho phép socket;
SQL/Mockito riêng không thay bằng chứng đó.
