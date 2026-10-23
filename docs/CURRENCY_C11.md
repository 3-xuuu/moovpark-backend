# C11 — Tiền tệ trên chứng từ và sổ doanh thu

Ngày cập nhật: 2026-10-23. Trạng thái: đã có phần nền backend V104 và guard
cho revenue summary/dashboard trung tâm; chưa hoàn tất C11/A14-02.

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
  các kỳ không đủ điều kiện dùng một mã. Executive, settlement, các statistics
  và export cũ ngoài dashboard trung tâm vẫn cần sửa reader. Những reader đó
  vẫn có thể cộng sai khi phạm vi chứa nhiều tiền tệ.
- `SettlementServiceImpl` vẫn suy nhãn từ root/branch. Bước tiếp phải sửa cả
  cách cộng và nhãn hiển thị, giữ nhóm NULL riêng và không tự tính lại snapshot
  kỳ đã chốt.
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
