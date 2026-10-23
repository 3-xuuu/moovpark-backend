# C11 — Tiền tệ trên chứng từ và sổ doanh thu

Ngày cập nhật: 2026-10-23. Trạng thái: đã có phần nền backend V104 và guard
cho revenue summary/dashboard trung tâm, đối soát nội bộ root/chi nhánh;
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
  các kỳ không đủ điều kiện dùng một mã. Executive, royalty, các statistics
  và export cũ ngoài dashboard trung tâm vẫn cần sửa reader. Những reader đó
  vẫn có thể cộng sai khi phạm vi chứa nhiều tiền tệ.
- Đối soát nội bộ đã có guard ở phần 3, chưa có response chia nhóm tiền tệ.
  Phần royalty của `SettlementServiceImpl` vẫn cần sửa riêng; không suy diễn
  guard nội bộ đã sửa cơ sở phí hoặc nhãn tiền tệ của royalty.
- Sự kiện, vé standalone và đăng ký thủ công không có phiếu học phí chưa có
  tiền tệ bất biến ở nguồn giá. Receipt/ledger của những đường này tiếp tục
  NULL, chờ bổ sung hợp đồng giá và kiểm chứng riêng.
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
