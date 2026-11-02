# C11 — Tiền tệ trên chứng từ và sổ doanh thu

Ngày cập nhật: 2026-10-24. Trạng thái: đã có phần nền backend V104 và guard
cho revenue summary/dashboard trung tâm, đối soát nội bộ root/chi nhánh,
revenue trend executive, doanh thu matrix/overview/export executive và nguồn
tiền tệ phí nền tảng/royalty, snapshot tiền tệ vé bán tại quầy V105 và guard
công nợ/tỷ lệ chi phí nhân sự trong matrix;
chưa hoàn tất C11/A14-02.

`Invoice.currencyCode` và `RevenueLedger.currencyCode` lưu đơn vị tiền từ nguồn
giao dịch. Ví dụ, khoản thu có chứng cứ USD vẫn ghi USD khi partner hiện đặt quốc
gia VN. Hoàn hoặc đảo doanh thu dùng tiền tệ của dòng gốc, không đọc lại quốc gia.
Mã nguồn `usd` hoặc `uSd` được chụp thành `USD` bằng `Locale.ROOT`; không đổi bản
giá nguồn hoặc tự điền tiền tệ khi NULL.

## Nguồn tiền tệ khi ghi mới

| Luồng | Nguồn chụp |
| --- | --- |
| Xác nhận học phí tại quầy có phiếu DUE | `TuitionCharge.currencyCode` của phiếu đã khoá. |
| Thanh toán qua link đăng ký | `TuitionPaymentIntent.currencyCode`. |
| Thanh toán phiếu học phí, gồm tín dụng/kết hợp | `TuitionCharge.currencyCode`. Các dòng tín dụng và tiền mới dùng cùng tiền tệ của receipt. |
| Nạp buổi online, duyệt chuyển khoản, tín dụng hoặc điểm | `MoovPassTopUpRequest.currencyCode` của bản duyệt. Receipt, PURCHASE và doanh thu dùng cùng nguồn. |
| Nhân viên nạp buổi có thu tiền trực tiếp | Gọi `SessionPurchasePricing.currencyOf` một lần; dùng kết quả đó cho PURCHASE, receipt và doanh thu. Đây là lựa chọn tại thời điểm mua mới. |
| Thu thêm khi chuyển lớp | `EnrollmentTransfer.currencyCode`, cho cả receipt thủ công và tín dụng. |
| Giá trị chuyển vào lớp đích | Tiền tệ của bản chụp transfer; phần chuyển ra sao chép dòng doanh thu gốc. |
| Vé khách website | `GuestOrder.currencyCode`. |
| Nạp điểm | `PointTopup.currencyCode`, kể cả khi cài đặt chương trình đã đổi. |
| Mua bằng điểm và dòng bù doanh thu | `PointOrder.currencyCode`; dòng bù sao chép dòng mua. Nạp buổi bằng điểm dùng bản duyệt nạp buổi. |
| Hoàn khi đóng ví | Tiền tệ của chương trình dùng để tính số tiền hoàn trong lần đóng ví. |
| Hoàn/đảo học phí, sự kiện hoặc chuyển CREDIT lịch sử | Sao chép `RevenueLedger.currencyCode` của nguồn bị đảo, kể cả NULL. |

Các overload doanh thu cũ vẫn tồn tại. Chúng giữ tiền tệ NULL khi caller không
truyền chứng cứ; không tự điền SGD/VND. Các writer có nguồn tiền tệ nêu trên đã
chuyển sang overload truyền rõ tiền tệ.

## Dữ liệu cũ và ràng buộc V104

V104 thêm hai cột nullable, không backfill hoặc đổi số tiền lịch sử. NULL có nghĩa
là **chưa rõ tiền tệ**, không có nghĩa là tiền tệ mặc định của trung tâm.

DB chỉ nhận NULL hoặc ba chữ cái ASCII viết hoa. Trigger chặn thay đổi tiền tệ
trên dòng đã tồn tại, gồm NULL sang có giá trị, có giá trị sang NULL và đổi mã.
Những cập nhật metadata invoice không đổi tiền tệ vẫn được phép.

Dòng doanh thu âm có `reverses_entry_id` phải cùng tiền tệ với nguồn. USD không
thể đảo bằng VND hoặc NULL. Nguồn NULL chỉ nhận dòng đảo NULL. Kiểm tra cũng chạy
khi sửa liên kết của dòng âm. Đây là ràng buộc tiền tệ; không thay thế các ràng
buộc tổng tiền, quyền, nguồn thanh toán và bất biến ở V92–V103.

Không tự nâng NULL thành tiền tệ của lô buổi hoặc quốc gia hiện tại. Việc sửa
lịch sử cần chứng cứ đối soát và một migration riêng có kiểm soát.

## Triển khai và quay lui

Chưa deploy hoặc chạy migration lên cơ sở dữ liệu thật.

Khi triển khai, tạm dừng các thao tác ghi tiền, áp V104, chuyển toàn bộ writer
sang binary mới rồi mở lại thao tác ghi. Cột nullable cho phép binary cũ ghi
dòng chưa rõ tiền tệ; nhưng binary cũ không thể ghi dòng đảo NULL cho một nguồn
đã có tiền tệ. Vì vậy không chạy lẫn phiên bản cho thao tác ghi tài chính sau
khi bật writer mới.

Nếu chưa có dòng tiền tệ mới, có thể quay lui binary mà giữ schema. Sau khi đã
ghi tiền tệ, binary quay lui phải giữ tương thích các field và writer tiền tệ.
Tạm dừng thao tác ghi cho tới khi binary tương thích sẵn sàng. Giữ cột, chứng cứ
và trigger; không xoá dữ liệu hoặc tắt kiểm tra để quay lui.

## Giới hạn và phần tiếp theo

- Revenue summary chưa trả nhiều nhóm tiền tệ; guard ở phần 2 bên dưới chặn
  các kỳ không đủ điều kiện dùng một mã. Các statistics và reader tiền khác
  vẫn cần rà tiếp. Executive revenue trend có guard ở phần 4;
  doanh thu matrix/overview/export có guard ở phần 5; công nợ và tỷ lệ chi phí
  nhân sự trong matrix có guard ở phần 8. Staff-cost trend và mục tiêu KPI
  vẫn chưa được kiểm chứng tiền tệ nguồn, cần xử lý riêng.
- Đối soát nội bộ đã có guard ở phần 3, chưa có response chia nhóm tiền tệ.
  Phí nền tảng và royalty có guard riêng ở phần 6; chưa sửa chính sách cơ sở
  phí khi dùng lại tín dụng, cách làm tròn royalty hoặc đối soát kỳ lịch sử.
- Vé standalone mới có snapshot tiền tệ ở V105, xem phần 7. Vé cũ vẫn NULL;
  không backfill theo bảng giá hiện tại. Sự kiện và đăng ký thủ công không có
  phiếu học phí vẫn thiếu tiền tệ bất biến ở nguồn giá, cần xử lý riêng.
- DTO/export/FE chưa được chuyển đồng bộ để hiển thị snapshot và trạng thái
  chưa rõ. Không suy diễn currency mới là đã sửa giao diện báo cáo.
- Dữ liệu lịch sử chưa được đối soát. SQL offline không chứng minh Flyway,
  Hibernate, HTTP, rollback hoặc tranh chấp giao dịch qua Spring.
- Tiền thu mới và tín dụng dùng lại vẫn cần tách ở
  [C12 — Báo cáo doanh thu](REVENUE_C12.md).

## Kiểm chứng phần nền

Toàn bộ main/test Java biên dịch được bằng `javac` với dependencies đã cache.
**374 unit test qua**, không bỏ qua test, gồm các ca nguồn USD trên partner VN,
chuẩn hoá chữ hoa mà giữ nguyên nguồn, receipt nạp điểm sau khi chương trình đổi
tiền tệ, tiền tệ trên hoàn/đảo và nguồn cũ NULL. Các assertion cũ về số tiền,
người giữ tiền, số buổi, quyền và chống gửi lặp vẫn được giữ.
Rà soát độc lập map **6/6 tiêu chí** vào assertion, phát hiện **12/12 lỗi thử
nghiệm** trong bản sao tạm. Bộ 101 ca chạy thêm dưới locale Thổ Nhĩ Kỳ cũng qua;
bộ này trùng một phần với tổng 374 ca, không cộng thêm. Ca `idr` kiểm đúng `IDR`
thay vì `İDR` để bảo vệ cách chuẩn hoá mã tiền tệ.

**104 migration SQL** và fixture V101–V104 qua PostgreSQL 16.15 single-user.
Fixture V104 kiểm dòng cũ NULL/số tiền nguyên vẹn, mã không hợp lệ, đổi mã theo
cả hai chiều NULL, liên kết hoàn khác tiền tệ và cập nhật metadata hợp lệ.
Các index `CONCURRENTLY` cũ chỉ được đổi thành index thường trong bản SQL tạm để
chạy offline; không đổi migration trong repository.

**39 integration test chưa chạy được assertion** vì PostgreSQL nhúng bị chặn
socket (`Operation not permitted`), gồm ca migration V104 mới. Không coi các
ca này đã qua; Flyway, Hibernate, HTTP và tranh chấp giao dịch vẫn cần kiểm trên
môi trường cho phép socket. Chưa commit, deploy hoặc sửa cơ sở dữ liệu thật.

Tiêu chí triển khai và bằng chứng độc lập nằm ở
[spec C11](../.specs/features/currency-snapshots/spec.md) và
[báo cáo kiểm chứng](../.specs/features/currency-snapshots/validation.md).

## Phần 2d — Đọc chứng cứ V114

`GET /api/admin/tenants/{rootId}/legacy-revenue-currency` đọc số dòng ledger
chưa có currency, số dòng là reversal, nhóm theo `source_type` và review V114 đã
có. `POST` cùng route nhận `currencyCode` + `evidenceRef`, ghi review và cập
nhật toàn bộ dòng NULL trong **một transaction**, thứ tự gốc trước rồi reversal.
Database trigger vẫn là guard cuối; review là bất biến và chỉ áp một lần.
Role `SYSTEM_ADMIN`.

Chỉ dùng cho dữ liệu giả/staging cho tới khi có chứng từ thật. Script SQL
`scripts/postgresql/apply_legacy_revenue_currency_review.sql` vẫn là đường vận
hành chuẩn khi có chứng từ.

## Phần 2c — KPI target theo currency

V122 thêm `kpi_targets.currency_code` nullable, CHECK ba chữ ASCII hoa. Target
mới luôn lưu currency: request có `currencyCode` thì dùng, không có thì lấy
currency của root. Dòng cũ NULL chỉ là fallback legacy.

Reader KPI chỉ áp target có `currencyCode = null` hoặc đúng currency của summary.
Executive anomaly cũng bỏ target khác currency, nên không so VND với target USD.
Không quy đổi FX.

## Phần 2b — Nhóm currency additive, không quy đổi FX

`GET /api/partner/revenue/currency-groups?from=YYYY-MM-DD&to=YYYY-MM-DD` trả
`from`, `to`, `scope`, `tenantId`, `tenantName`, `groups`. Mỗi group gồm
`currencyCode`, `grossTotal`, `netTotal`, `entryCount`, `reviewRequired`.

- Không quy đổi tỷ giá và không cộng chéo currency.
- `currencyCode = null` là group riêng, `reviewRequired = true`.
- Label không đúng ba chữ ASCII hoa cũng `reviewRequired = true`.
- Complex dùng `complexNet`; Zone dùng `zoneNet`.
- Endpoint cũ `/summary` giữ nguyên và vẫn trả lỗi
  `REVENUE_CURRENCY_REVIEW_REQUIRED` khi kỳ có nhiều currency hoặc NULL.
- Frontend Doanh thu gọi endpoint này khi gặp lỗi trên và hiển thị bảng nhóm
  currency, không hiển thị số 0 thay cho chứng cứ thiếu.

## Phần 2 — Guard cho summary một tiền tệ

`GET /api/partner/revenue/summary?from=YYYY-MM-DD&to=YYYY-MM-DD` đọc các nhóm
`revenue_ledger.currency_code` trong đúng scope và khoảng ngày của báo cáo.
Root kiểm `complex_id`; chi nhánh kiểm `zone_id`. Query tính cả dòng âm,
giá trị 0 và tiền tệ NULL, không dùng bộ lọc đảo để bỏ mất chứng cứ.

Nếu chỉ có một mã đã biết, API dùng mã đó cho response và giữ cách tính tiền,
phí, breakdown, trend và custody hiện có. Ví dụ, thu 100 USD rồi đảo 40 USD
cho partner quốc gia VN trả gross 60, currencyCode USD.

Nếu có nhiều mã hoặc bất kỳ dòng NULL nào, API trả **HTTP 400** với
`errorCode=REVENUE_CURRENCY_REVIEW_REQUIRED` trước khi chạy các query cộng tiền.
Kỳ rỗng trả tổng 0, `currencyCode=null`. Cấp quyền và route giữ như cũ.
Lịch sử cũ NULL sẽ cần đối soát; không còn tự gắn nhãn theo quốc gia để tiếp tục
trả một tổng chưa được xác minh. Chưa có response chia nhóm hoặc quy đổi FX.

Dashboard trung tâm dùng mã từ summary đã kiểm tra và truyền nguyên lỗi cần
đối soát. Chỉ kỳ rỗng mới giữ tiền tệ cấu hình để hiển thị số 0. Những đường
statistics khác chưa được sửa trong phần này.

Summary khai báo transaction `REQUIRES_NEW`, `readOnly=true`,
`REPEATABLE_READ`. Cấu hình tách snapshot khỏi transaction yếu hơn của caller;
kiểm chứng local mới xác nhận cấu hình, chưa chứng minh hành vi tranh chấp qua
Hibernate/Spring. Không thêm migration hoặc sửa dòng tiền/kỳ đã chốt.

Kiểm chứng: main/test Java compile; **390 unit test qua**, gồm 16 ca mới cho
guard, nhãn, kỳ rỗng, lỗi HTTP và dashboard. Query lấy trực tiếp từ annotation
qua fixture PostgreSQL offline cho root/branch, mốc ngày, NULL và lịch sử
triệt tiêu về 0. **49 integration test chưa chạy assertion** do socket bị chặn,
gồm 6 ca mới và các ca phân quyền route hiện có. Các gate SQL 104 migration
ở phần nền vẫn áp dụng vì phần 2 không đổi schema.
Rà soát độc lập map đủ 5/5 tiêu chí và phát hiện 12/12 lỗi thử nghiệm trong bản
sao tạm, gồm lỗi nhận NULL, sai phạm vi/ngày và mất nhãn. Assertion kiểm đủ
breakdown, trend, custody và phí 5% trên gross 60 thành 3, còn 57.

Tiêu chí phần 2 và bằng chứng độc lập:
[spec guard](../.specs/features/revenue-currency-guard/spec.md),
[kiểm chứng guard](../.specs/features/revenue-currency-guard/validation.md).

## Phần 3 — Guard cho đối soát nội bộ

`GET /api/partner/settlements?period=YYYY-MM` dùng tiền tệ của ledger cho kỳ
chi nhánh còn mở. Ví dụ trung tâm quốc gia VN có gross 100 USD, hoa hồng 7 và
root giữ 100: báo cáo trả USD, số chuyển về chi nhánh 93. Không đổi công thức
hoa hồng/custody hoặc tự quy đổi tiền.

Kỳ CLOSED/SETTLED dùng số tiền và `branch_settlement_periods.currency` đã chụp.
Chi nhánh không đọc lại tiền tệ ledger cho kỳ này. Root kiểm chung tiền tệ
các snapshot với ledger của chi nhánh chưa chốt và phần root tự bán. Ledger
mới của chi nhánh đã chốt không đổi nhãn hoặc số snapshot. Khu tự vận hành
vẫn bị loại khỏi đối soát nội bộ, gồm cả chứng cứ tiền tệ của khu đó.

Có nhiều mã hoặc bất kỳ nhóm NULL nào trong chứng cứ liên quan thì trả
**HTTP 400**, `errorCode=SETTLEMENT_CURRENCY_REVIEW_REQUIRED`. Dòng âm, giá trị
0 và lịch sử có tổng 0 không được bỏ qua. Root có hai snapshot USD/VND cũng
bị chặn thay vì cộng chúng; chi nhánh vẫn xem được snapshot của chính mình.
Không tự sửa nhãn snapshot cũ theo tiền tệ mới của ledger hoặc quốc gia.

Kỳ mở rỗng trả tổng 0 và `currencyCode=null`. Luồng chốt kỳ rỗng vẫn lưu
tiền tệ cấu hình của root cho snapshot 0, giữ hợp đồng cũ và cột NOT NULL.
Snapshot 0 này tham gia kiểm tra root theo mã đã lưu. Đây không phải backfill
chứng cứ cho các giao dịch lịch sử thiếu mã.

`POST /api/partner/settlements/branches/{branchId}/close` chụp tiền tệ đã
kiểm tra của chi nhánh. Chốt kỳ và ghi nhận đã chuyển tiền đều trả lại báo cáo
root; nếu báo cáo đó không đủ điều kiện một tiền tệ, transaction bị rollback.
Không coi phần ghi đã thành công khi response trả lỗi. Cả reader, chốt kỳ và
ghi nhận chuyển tiền khai báo `REQUIRES_NEW`/`REPEATABLE_READ`; chỉ reader đặt
`readOnly=true`. Không đổi quyền hoặc quy tắc CLOSED/SETTLED hiện hành.

Kiểm chứng local: toàn bộ main/test Java compile; **226 unit test/20 lớp qua**,
gồm **21 ca mới** và 25 ca đối soát cũ. Fixture lấy query annotation thực tế,
chạy PostgreSQL 16.15 single-user: giữ scope root/branch, biên ngày, root tự
bán, nhóm theo zone/mã, NULL và lịch sử triệt tiêu. **27 integration test chưa
chạy assertion** do PostgreSQL nhúng bị chặn socket, gồm 9 ca mới về HTTP/JPA,
snapshot và rollback. Chưa chứng minh isolation, rollback hoặc Hibernate qua
Spring runtime. Không thêm migration, sửa dữ liệu thật hoặc deploy.

Rà soát độc lập map đủ 6/6 tiêu chí vào assertion và phát hiện **19/19 lỗi thử
nghiệm** trong bản sao tạm (13 Java, 6 SQL). Mã nguồn thật giữ nguyên sau sensor.

Tiêu chí: [spec đối soát](../.specs/features/settlement-currency-guard/spec.md),
[báo cáo kiểm chứng](../.specs/features/settlement-currency-guard/validation.md).

## Phần 4 — Guard cho revenue trend executive

`GET /api/executive/trend?metric=REVENUE` lấy tiền tệ từ ledger trong đúng
root, danh sách chi nhánh đã chọn và khoảng ngày của query cộng doanh thu.
Ví dụ trung tâm quốc gia VN có thu 100 USD rồi đảo 40 USD thì series trả 60,
`currencyCode=USD`. Thứ tự, tên chi nhánh, bucket ngày/tuần/tháng và series
rỗng giữ nguyên. Không quy đổi tiền hoặc sửa dữ liệu lịch sử.

Nhiều mã hoặc bất kỳ nhóm NULL nào trả **HTTP 400** với
`errorCode=EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED` trước query cộng tiền.
Dòng 0, dòng âm và lịch sử đã đảo hết vẫn là chứng cứ tiền tệ. Phạm vi rỗng
trả `currencyCode=null`, giữ tên chi nhánh và danh sách điểm rỗng.

Query dùng `COALESCE(zone_id, complex_id)` như query doanh thu: giao dịch
root tự bán chỉ tham gia khi chọn root. Trụ sở CENTER có chi nhánh vẫn bị
loại khỏi danh sách vận hành; COMPLEX là địa điểm bán nên vẫn có thể xuất
hiện. Chi nhánh ngoài phạm vi, sibling không được chọn, root khác và ngày
ngoài kỳ không ảnh hưởng tiền tệ trả về.

Các metric hài lòng, ghi danh ròng và tỷ lệ chi phí nhân sự giữ cách tính,
bucket và tiền tệ cấu hình hiện có. Phần này không xác nhận các báo cáo
tiền khác đã an toàn với dữ liệu nhiều tiền tệ.

Reader khai báo `REQUIRES_NEW`, `readOnly=true`, `REPEATABLE_READ` để hai
query đọc cùng snapshot. Kiểm tra annotation không thay thế bằng chứng
isolation qua Spring runtime. Không thêm migration hoặc thay quyền route.

Kiểm chứng local: toàn bộ main/test Java compile, **266 unit test/24 lớp qua**,
gồm 19 ca mới cho guard/scope/bucket và giữ hành vi metric khác. Fixture lấy
query trực tiếp từ annotation chạy PostgreSQL 16.15 single-user, kiểm cả
chứng cứ tiền tệ và tổng có dấu 60. Bộ unit chạy với JVM headless vì sandbox
không có X11 cho ca xuất XLSX. Không bỏ qua test hoặc đổi assertion để chạy.
Rà soát độc lập map đủ 6/6 tiêu chí, chạy lại 31/31 ca tập trung và phát hiện
5/5 lỗi thử nghiệm trong bản sao tạm; mã nguồn thật không bị thay đổi.

**16 integration test chưa chạy assertion** do socket PostgreSQL nhúng bị
chặn (`Operation not permitted`), gồm 6 ca mới và 10 ca repository/summary
hiện có. Gradle wrapper không chạy được vì file lock dưới `~/.gradle` chỉ
đọc; số đo trên dùng `javac` và JUnit với dependency đã cache. HTTP, binding
Hibernate và isolation runtime chưa được chứng minh. Chưa commit hoặc deploy.

Tiêu chí và bằng chứng:
[spec executive](../.specs/features/executive-revenue-currency/spec.md),
[kiểm chứng executive](../.specs/features/executive-revenue-currency/validation.md).

## Phần 5 — Guard doanh thu matrix, overview và export executive

Matrix dùng một nhãn tiền tệ chung cho nhiều metric. Guard mới kiểm ledger
của doanh thu phải cùng mã với nhãn đã cấu hình. Một nguồn USD trên matrix
VND bị chặn, không tự đổi nhãn cả matrix sang USD vì chưa kiểm chứng đơn vị
của công nợ và các metric tiền khác. Đây là giới hạn có chủ đích của phần này.

`RevenueMetricProvider.compute` kiểm chứng cứ trong đúng root, chi nhánh
được phép và toàn bộ khoảng ngoài của query cộng doanh thu: từ `prevFrom`
đến `to`, gồm hai mốc. Kỳ trước có NULL, nhiều mã hoặc mã khác nhãn cũng
chặn báo cáo, kể cả dòng 0, dòng âm và lịch sử đã đảo hết. Giữ nguyên phạm
vi ngày của query hiện có, kể cả phần giây lẻ nằm giữa hai kỳ trong khoảng
ngoài; không sửa cách FILTER kỳ trước/hiện tại hoặc restate số liệu.

Lỗi dùng `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED`. Matrix truyền nguyên
BusinessException từ worker bất đồng bộ để HTTP advice trả 400. Overview,
XLSX và PDF dùng cùng matrix nên cũng nhận lỗi trước khi có báo cáo hoặc file.
Lỗi worker khác giữ CompletionException và nguyên nhân gốc.

Chứng cứ khớp mã cấu hình giữ nguyên tiền có dấu và so sánh: VND 60 so với
40 vẫn là 60, 40 và tăng 50%. Không có giao dịch vẫn là ô thiếu dữ liệu,
không giả số 0; matrix giữ tên chi nhánh và nhãn cấu hình. Country guard,
quyền, provider khác, cách xếp hạng, export và trend đã sửa ở phần 4 giữ nguyên.

Provider doanh thu khai báo transaction riêng `REQUIRES_NEW`,
`readOnly=true`, `REPEATABLE_READ` trên worker. Không thêm transaction chung
cho các provider khác. Guard chạy khi tính lại matrix; cache thành công vẫn theo
TTL và `asOf` hiện có. Không thêm migration, sửa tiền hoặc dữ liệu lịch sử.

Kiểm chứng: toàn bộ main/test Java compile; **295 test/28 lớp qua**, gồm
19 ca mới, 52 ca tập trung và các regression tài chính/executive/provider.
52 ca tập trung nằm trong tổng 295, không cộng thêm. HTTP standalone chạy
controller/service/advice thật và Java future thật với repository mock;
giữ đúng HTTP 400 và mã lỗi cho matrix, overview, XLSX và PDF. Đây chưa phải
kiểm chứng Spring security, proxy `@Async` hoặc giao dịch JPA.

Query annotation thực tế qua fixture PostgreSQL 16.15 single-user, giữ scope,
mốc ngày, kỳ trước, NULL, lịch sử triệt tiêu và tổng 60/40. **14 integration
test chưa chạy assertion** vì socket PostgreSQL nhúng bị chặn, gồm 4 ca mới,
6 ca trend và 4 ca repository. HTTP qua toàn bộ filter chain, Hibernate,
async proxy và isolation runtime vẫn chưa được chứng minh. Gradle wrapper
không ghi được lock trong thư mục chỉ đọc; phép đo dùng javac/JUnit đã cache,
JVM headless cho test XLSX. Chưa commit hoặc deploy.

Rà soát độc lập chạy lại 295/295 test, map đủ 8/8 tiêu chí và phát hiện 6/6
lỗi thử nghiệm trong bản sao tạm. Hash toàn bộ source/test và trạng thái git
không đổi trong lượt thử lỗi; không sửa code thật để chạy sensor.

Tiêu chí: [spec matrix](../.specs/features/executive-matrix-currency/spec.md),
[báo cáo kiểm chứng](../.specs/features/executive-matrix-currency/validation.md).

## Phần 6 — Tiền tệ nguồn phí nền tảng và royalty

Ngày 2026-10-24, `PlatformFeeCalculator` lấy mã từ `Invoice.currencyCode`
và `RevenueLedger.currencyCode` cho hoàn điểm. Không suy theo quốc gia hiện
hành. Giá, ngày, nguồn giao dịch, phạm vi root/chi nhánh, tỷ lệ phí và bộ lọc
key giữ nguyên. Thu 100 USD, hoàn điểm 40 USD trên root VN vẫn có cơ sở 60 USD
và phí 3 ở tỷ lệ 5%.

Key bán lẻ tại quầy chưa có snapshot tiền tệ. Dù có `issuePrice`, accrual của
key vẫn mang NULL; không dùng quốc gia hoặc bảng giá hiện tại để gán mã.
Phương thức tính accrual thô giữ số tiền cũ. Các consumer tiền kiểm tra trước
khi cộng; `computeAll` kiểm từng root để bảo vệ các báo cáo admin và thống kê
phí nền tảng dùng chung nguồn này. Hai root riêng có USD và VND vẫn trả hai
đơn vị riêng; một root có nhiều mã hoặc nguồn NULL/rỗng phải đối soát.

Lỗi dùng `ROYALTY_CURRENCY_REVIEW_REQUIRED`, HTTP 400, kể cả dòng 0, dòng âm
và lịch sử đã triệt tiêu. Ước tính của tenant lấy mã chứng từ, không tạo kỳ
DRAFT; kỳ không có nguồn trả 0 và `currencyCode=null`. Kỳ đã lưu được đọc theo
snapshot hiện có; CLOSED/COLLECTED không tính lại nguồn giao dịch.

Tạo/refresh DRAFT chưa có điều chỉnh được cập nhật toàn bộ số tiền và mã theo
nguồn. Khi đã có bất kỳ dòng điều chỉnh nào, mã nguồn phải khớp mã của kỳ;
điều chỉnh +10 và -10 vẫn ràng buộc mã, dù tổng bằng 0. Kỳ DRAFT rỗng giữ mã
đã lưu để đáp ứng schema. Quy tắc gross làm tròn HALF_UP và phí làm tròn DOWN
về số nguyên giữ nguyên; chưa sửa giới hạn đơn vị nhỏ nhất của royalty.

Không thêm migration, đổi dữ liệu cũ hoặc thay quyền route. Transaction và
luồng affiliate khi COLLECTED giữ nguyên. Không tuyên bố tăng isolation hoặc
chống trùng writer; rollback qua Spring cần integration thực thi thành công.

Kiểm chứng local: toàn bộ main/test Java compile bằng `javac -parameters` với
dependency đã cache; 88 test tập trung và **350 test/33 lớp** trong bộ tài
chính/executive qua. Bộ 88 nằm trong 350, không cộng thêm. HTTP standalone
kiểm tra controller/service/advice thật cho estimate, refresh, điều chỉnh và
close; chưa thay thế security, JPA hoặc rollback qua transaction proxy.
Gradle wrapper không ghi được file lock trong thư mục chỉ đọc.

Tiêu chí: [spec royalty](../.specs/features/royalty-currency-guard/spec.md).
Báo cáo độc lập: [kiểm chứng royalty](../.specs/features/royalty-currency-guard/validation.md).

**13 integration test chưa chạy assertion** vì PostgreSQL nhúng không được mở
socket (`java.net.SocketException: Operation not permitted`): 4 ca royalty mới
và 9 ca settlement hiện có. Chưa chứng minh filter chain, Hibernate binding,
rollback tạo kỳ/điều chỉnh hoặc transaction isolation. Không sửa hoặc bỏ test
để vượt giới hạn môi trường. Chưa commit vì git metadata chỉ đọc; chưa deploy.

Rà soát độc lập map đủ 6/6 tiêu chí, chạy lại 350/350 test và phát hiện
9/9 lỗi thử nghiệm trong bản sao tạm. Hash toàn bộ source/test và Git status
giữ nguyên sau thử lỗi. Chỉ đạt kiểm chứng offline; C11 vẫn chưa hoàn tất.


## Phần 7 — Snapshot tiền tệ vé bán tại quầy V105

Ngày 2026-10-24, hoàn tất code và kiểm chứng offline cho phần vé standalone.
`MoovPassKey.issueCurrencyCode` chụp tiền tệ từ đúng `CenterKeyConfig` đã
chọn để tính `issuePrice`. Không suy theo quốc gia trung tâm. Mã viết thường
được chuẩn hoá bằng `Locale.ROOT`, gồm `idr` khi JVM dùng locale Thổ Nhĩ Kỳ.

Vé có thu tiền thiếu mã hoặc có mã không hợp lệ bị chặn bằng
`STANDALONE_CURRENCY_REQUIRED` trước khi lưu key, PURCHASE hoặc doanh thu.
Vé miễn phí được giữ tiền tệ NULL. Nếu có mã, mã phải gồm ba chữ ASCII viết
hoa. Giá, số lượng, cách phát theo lô và quyền phát hành giữ nguyên.

PURCHASE dùng overload truyền rõ số tiền và tiền tệ. Doanh thu và phí nền
tảng đọc snapshot trên key. Ví dụ, vé giá 100 USD tại chi nhánh VN vẫn ghi
100 USD; hoa hồng 10% chia 10/90 và phí nền tảng 5% là 5, không đổi công thức.
Key cũ thiếu mã vẫn chưa rõ; key thiếu `issuePrice` không được lấy bảng giá
hiện tại làm chứng cứ tiền tệ, kể cả key có mã. Guard royalty ở phần 6 vẫn
chặn tổng tiền thiếu chứng cứ.

V105 chỉ thêm cột nullable, CHECK định dạng và trigger bất biến. Dữ liệu cũ
không đổi; writer cũ bỏ cột mới vẫn INSERT được với NULL. Không được đổi mã,
NULL sang có mã hoặc có mã sang NULL. Cập nhật số buổi và metadata khác vẫn
được phép. Bất biến giá và quy trình sửa chứng cứ nằm ngoài phần này.

Triển khai schema V105 trước binary mới; tạm dừng thao tác ghi tài chính khi
đổi phiên bản. Quay lui giữ schema và chứng cứ; binary quay lui phải giữ writer
hoàn/đảo tương thích V104. Binary cũ có thể tạo key NULL nhưng không có guard
royalty mới, nên không coi chạy lẫn writer là an toàn. Chưa deploy hoặc chạy
migration lên cơ sở dữ liệu thật.

Kiểm chứng ngày 2026-10-24: toàn bộ main/test Java compile bằng Java 21,
Lombok, `-parameters` và dependencies đã cache. **416 test/41 lớp qua**,
không skip hoặc abort, gồm **17 ca standalone mới** cùng các regression
phát thẻ kèm, quyền, nạp buổi, FIFO, tín dụng, doanh thu, đối soát và royalty.
17 ca nằm trong 416, không cộng thêm. Migration V105 thật và fixture bảo toàn
qua PostgreSQL 16.15 single-user trong schema tạm, rollback sau kiểm tra.

Tự rà tiêu chí và thử lỗi trong bản sao tạm phát hiện **5/5 mutation Java**
và **1/1 mutation SQL**; source thật giữ nguyên. Lượt này chưa có verifier
độc lập. **Hai ca StandaloneCurrencyIT chưa chạy assertion** vì context không
khởi tạo được: PostgreSQL nhúng bị chặn socket (`Operation not permitted`).
Chưa chứng minh Flyway/JPA, HTTP/security, rollback hoặc isolation runtime.
Không coi phần này đã đủ điều kiện deploy hoặc toàn bộ C11 đã hoàn tất.

Tiêu chí: [spec vé quầy](../.specs/features/standalone-currency-snapshot/spec.md).
Bằng chứng: [kiểm chứng V105](../.specs/features/standalone-currency-snapshot/validation.md).

### V106 — đối soát tiền tệ key cũ có chứng cứ

V105 khóa cả lần chuyển NULL sang mã tiền tệ, nên key bán tại quầy cũ thiếu mã
không có đường đối soát. V106 thêm `legacy_moovpass_currency_reviews` và cho
gán mã đúng một lần khi bản ghi review khớp key. Review lưu mã, tham chiếu
chứng từ, người xác nhận và thời điểm; không thể sửa hoặc xóa. Key phải có
`issue_price > 0` và tiền tệ đang NULL. Mọi lần đổi mã sau đó vẫn bị chặn.

Người vận hành phải kiểm chứng từ gốc của từng key. Không suy mã từ quốc gia,
giá hiện hành hoặc mặc định SGD. Trong một transaction, tạo review rồi cập
nhật `moov_pass_keys.issue_currency_code` cùng mã. Constraint cuối transaction
chặn review chưa áp vào key. Quy trình này không sửa giá, doanh thu hoặc kỳ
royalty đã chốt; các khoản đó cần đối soát riêng.

Fixture `legacy-moovpass-currency-fixture.sql` + V105 + V106 +
`legacy-moovpass-currency-assert.sql` qua PostgreSQL 16.15 single-user trên
DB tạm. Ca kiểm gồm thiếu review, mã review không khớp, key miễn phí, chứng
từ rỗng, đổi/xoá chứng cứ, đổi mã sau xác nhận, giữ giá và cập nhật số buổi.
Chưa chạy Flyway/JPA/HTTP hoặc dữ liệu thật; chưa đủ điều kiện rollout.

### Audit chứng cứ revenue lịch sử trước V114

Chạy `scripts/postgresql/audit_legacy_revenue_currency_evidence.sql` trước khi
ghi review V114. Script chỉ dùng `SELECT` trong transaction `READ ONLY` và
tương thích từ V104. Nó liệt kê:

- dòng currency NULL trước và sau V104;
- nguồn revenue đã bị xoá;
- reversal cũ thiếu `reverses_entry_id` và bản gốc ứng viên;
- snapshot từ guest order, point top-up, MoovPass top-up và invoice đăng ký;
- tính nhất quán của point wallet và sự hiện diện của top-up `CREDIT`.

Kết quả chỉ là danh sách đối soát. Không dùng bản gốc ứng viên để tự nối
reversal. Không dùng country, hình dạng số tiền hoặc cấu hình giá hiện tại để
gán currency. Chỉ chạy `apply_legacy_revenue_currency_review.sql` sau khi chứng
từ xác nhận một currency cho toàn bộ dòng lịch sử của root.

Script chạy nguyên văn trên PostgreSQL 16.15 single-user với fixture V104 tối
thiểu. Sáu assertion qua: dòng trước V104, nguồn mồ côi, reversal và bản gốc
ứng viên, snapshot VND, cùng balance point wallet. Không có câu lệnh ghi ngoài
`BEGIN TRANSACTION READ ONLY` và `COMMIT` trong script audit.

### Cấu hình giá vé mới — tiền tệ chọn rõ

`saveConfig` trước đây bỏ qua `currencyCode` trong request và suy từ quốc gia;
quốc gia thiếu hoặc không hỗ trợ rơi về SGD. Form admin lại hiển thị ô chọn
tiền tệ, nên giá hiển thị trước khi lưu có thể khác giá lưu trong DB. Bản sửa
đọc chính mã đã chọn, chuẩn hoá chữ hoa và chỉ nhận mã được hệ thống hỗ trợ;
thiếu hoặc không hỗ trợ trả `KEY_CONFIG_CURRENCY_REQUIRED` trước khi lưu.
Form admin không điền sẵn SGD. Ba unit test tập trung qua bằng JUnit trực tiếp;
TypeScript form qua. Gradle vẫn bị chặn khi tìm wildcard IP trong sandbox.

Cấu hình giá và key đã tồn tại không bị sửa. Cần đối chiếu từng cấu hình có
SGD hoặc mã khác quốc gia với chứng từ giá gốc trước khi dùng làm chứng cứ
cho key mới; khác quốc gia chỉ là dấu hiệu cần xem, không tự động là lỗi.


### Royalty: key quầy giá 0 và thông báo lỗi (2026-10-26)

`PlatformFeeCalculator.currencyOf` bỏ qua dòng key quầy có **giá bán ghi nhận bằng 0**
(`FeeAccrual.noMoney`, lấy từ `issue_price = 0`): không có tiền thì không cần chứng cứ
tiền tệ và không thể trộn tiền tệ. V106 chỉ nhận key `issue_price > 0`, nên trước đây
key miễn phí cũ (tiền tệ NULL) làm royalty lỗi `ROYALTY_CURRENCY_REVIEW_REQUIRED` mà
không có đường đối soát. Key chưa có giá ghi nhận (`issue_price` NULL) mà base tính ra 0
**không** được bỏ qua, vì giá thật chưa biết. Key quầy giá > 0 thiếu tiền tệ và hoá đơn
giá 0 thiếu tiền tệ vẫn bị chặn như cũ. Lỗi từ `computeAll` nay nêu `Complex #id`; lượt
tính vẫn dừng toàn bộ (không bỏ sót complex nào).

Phát hành key miễn phí (`issuePrice = 0`) không còn ném `STANDALONE_CURRENCY_REQUIRED`
khi tiền tệ cấu hình rỗng hoặc sai dạng: lưu tiền tệ NULL, đúng spec V105. Key có giá > 0
vẫn bắt buộc tiền tệ hợp lệ. 3 ca mới ở `PlatformFeeCurrencyTest` (ca key miễn phí fail
khi bỏ dòng bỏ qua) và 4 ca ở `StandaloneCurrencyTest`; `StandaloneCurrency*`,
`PlatformFeeCurrencyTest`, `RoyaltyCurrency*`, `SettlementCurrency*`,
`SettlementServiceImplTest`, `AdminRevenueServiceTest` qua. DDL V105 giữ nguyên: Flyway chạy
cả migration trong một transaction nên `NOT VALID` không giảm thời gian giữ khoá.

## Phần 8 — Guard công nợ và tỷ lệ chi phí nhân sự executive

Ngày 2026-10-24, hai provider còn cộng tiền trong matrix có guard chứng cứ
trước khi chạy query tổng. Không thêm migration, không đổi tiền hoặc dữ liệu
lịch sử, không đổi route hay DTO thành công. Nhãn tiền tệ chung của matrix
vẫn theo cấu hình; không dùng một metric để đổi nhãn cho các metric khác.

Công nợ đọc `tuition_charges.currency_code` của đúng danh sách chi nhánh,
`status=DUE` và `due_date` nhỏ hơn ngày cuối báo cáo. Đây là số dư quá hạn:
phiếu trước ngày đầu vẫn tham gia; không lọc thành dòng tiền phát sinh trong
kỳ. Phiếu PAID/DRAFT/CANCELLED, đến hạn đúng ngày cuối, tương lai hoặc NULL
ngày hạn không có đóng góp tiền và không cung cấp chứng cứ. Phiếu quá hạn có
số tiền 0/âm vẫn tham gia kiểm tiền tệ. Không thay query tổng hoặc tạo delta:
công nợ tiếp tục trả snapshot, previousValue/deltaPercent NULL.

Tỷ lệ chi phí nhân sự kiểm `payroll_items.currency` trong đúng chi nhánh,
kỳ LOCKED/APPROVED/PAID và khoảng ngoài từ đầu kỳ trước đến hết kỳ hiện tại,
gồm hai mốc. Không lấy tiền tệ của kỳ lương hoặc quốc gia thay cho mã trên
dòng lương. Đồng thời kiểm tiền tệ ledger doanh thu trong đúng root/chi nhánh
và khoảng ngoài tương ứng. Cả hai nguồn phải khớp mã cấu hình matrix trước
khi chạy một trong hai query cộng tiền; không chia USD cho VND. Giữ công thức
hiện có: 250/1000 = 25%, kỳ trước 100/500 = 20%, delta 25%; doanh thu không
dương không sinh tỷ lệ giả. Không sửa công thức khấu trừ lương ở lát này.

Một nguồn có nhiều mã, NULL, rỗng hoặc khác nhãn matrix trả HTTP 400. Không
có dữ liệu vẫn giữ ô thiếu; nhánh có phiếu nhưng tổng quá hạn 0 vẫn giữ 0.
Mỗi provider khai báo transaction read-only REQUIRES_NEW/REPEATABLE_READ;
đây không phải snapshot chung giữa các worker và chưa chứng minh isolation
qua proxy thật. Cache thành công giữ TTL/asOf hiện có; guard chạy khi tính lại.

### Contract frontend — READY, 2026-10-24

Các route hiện có `/api/executive/branch-matrix`, `/api/executive/overview`,
`/api/executive/branch-matrix.xlsx` và `/api/executive/branch-matrix.pdf`
giữ payload thành công, query ngày và quyền như cũ. Thêm hai errorCode cho
nguồn cần đối soát, dùng HTTP 400 qua advice hiện có:

| errorCode | Ý nghĩa |
| --- | --- |
| EXECUTIVE_RECEIVABLE_CURRENCY_REVIEW_REQUIRED | Chứng cứ tiền tệ công nợ không đủ điều kiện cho nhãn matrix. |
| EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED | Tiền tệ lương hoặc doanh thu không đủ điều kiện tính tỷ lệ. |

Claude hiển thị trạng thái cần trung tâm đối soát; không thay lỗi bằng 0,
không đổi nhãn theo quốc gia, không tải file rỗng như export thành công.
Luồng doanh thu giữ mã lỗi riêng ở phần 5. Lỗi BusinessException qua worker
được truyền nguyên bằng xử lý đã có; lỗi bất đồng bộ khác giữ hành vi cũ.

### Kiểm chứng

Toàn bộ main/test Java compile; **437 test/42 lớp qua**, không skip hoặc
abort. **21 ca mới** nằm trong tổng 437, gồm tám yêu cầu HTTP (hai lỗi trên
bốn route) thực thi trong bốn ca tham số. HTTP standalone dùng controller,
service, future và advice thật với repository/context mock; không thay thế
filter chain, async proxy hoặc JPA. Các regression cũ về tỷ lệ, công nợ,
country guard, thiếu dữ liệu, doanh thu và export vẫn chạy nguyên.

Fixture PostgreSQL 16.15 single-user lấy query từ annotation thật, kiểm
scope/date/status, tiền tệ NULL, zero/âm/lịch sử triệt tiêu và tổng công nợ
150/100, lương 250/100. Chạy trong schema transaction tạm rồi rollback.
**Ba integration test mới chưa chạy assertion** do PostgreSQL nhúng không
mở được socket (`Operation not permitted`). Flyway/JPA, security, async proxy,
rollback và isolation runtime chưa được chứng minh. Chưa commit/deploy.

Rà soát độc lập chạy lại **437/437 test**, map tiêu chí vào assertion và phát
hiện **6/6 mutation Java cùng 6/6 mutation SQL** trong bản sao tạm. Hash source
và Git status thật không đổi trong lúc thử lỗi. Chỉ đạt kiểm chứng offline.

Spec và báo cáo độc lập tại
[guard tài chính executive](../.specs/features/executive-financial-currency/spec.md)
và [kiểm chứng](../.specs/features/executive-financial-currency/validation.md).
Cập nhật 2026-10-26: staff-cost trend nay dùng cùng guard với matrix
(`StaffCostRatioMetricProvider.requireCurrency`): nguồn lương hoặc doanh thu trộn, thiếu
hoặc khác nhãn gốc thì trả `EXECUTIVE_STAFF_COST_CURRENCY_REVIEW_REQUIRED` trước khi tính;
`ExecutiveRevenueCurrencyTest` có 5 ca mới. Mục tiêu KPI doanh thu (`kpi_targets`) chưa có cột
tiền tệ và vẫn so với doanh thu theo nhãn tiền tệ của gốc; cần cột tiền tệ riêng nếu muốn đặt
mục tiêu khác nhãn đó.
Staff-cost trend (đã có guard, xem trên), KPI, nguồn giá khác, đối soát lịch sử và cash/custody C12
vẫn còn mở; không coi phần 8 đã hoàn tất toàn bộ C11.
