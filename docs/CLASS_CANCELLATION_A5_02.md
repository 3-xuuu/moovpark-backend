# A5-02 / Q13 — lựa chọn khi trung tâm huỷ lớp

Bản backend ngày 2026-10-22 trên `audit/sprint1-p0` thêm V100, nối tiếp V99.
Chưa triển khai. Q13 đã có luồng backend chọn và quyết toán; còn UI, kiểm chứng
integration và đối soát dữ liệu thật trước khi chốt.

## V100: phụ huynh chọn, hệ thống quyết toán

`cancel-class` ngừng nhận mới, huỷ lịch chưa bắt đầu và dọn đơn mở như V99.
**Không tự rút học viên hoặc cấp tín dụng học phí.** Các trường response cũ
`studentsExited`, `studentsCredited`, `totalCredited` bằng 0 ở bước bắt đầu/thử lại.
Học viên ACTIVE/FROZEN tiếp tục là nghĩa vụ chưa xử lý; lớp chưa đóng.
Thông báo huỷ lớp gửi một lần khi bắt đầu, theo nhóm người giám hộ nhận thông báo.

Phụ huynh có quyền `PAY` của học viên đọc báo giá, xác nhận một trong hai lựa chọn:

- `TRANSFER`: lớp đích cùng khoá học (`courseId` khác NULL), cùng cây tenant,
  đang nhận mới, còn chỗ và học viên chưa ACTIVE/FROZEN ở đó. Giữ toàn bộ buổi
  còn lại, cả buổi tặng, và giá trị lô đã trả. Không áp giá bán mới, thu chênh lệch
  hoặc cấp tín dụng thay thế. Thẻ bảo lưu được chuyển và mở lại ở lớp đích.
  Chuyển lớp và lưu quyết định nằm trong cùng transaction. Không vượt sức chứa.
- `REFUND`: ghi lựa chọn và số tiền theo giá trị các phần lô chưa học. Không áp
  phí nghỉ học hoặc ngưỡng tỷ lệ buổi còn lại. Chưa rút học viên, chưa đảo doanh
  thu, chưa coi là tiền đã hoàn. Chủ trung tâm/chi nhánh đúng phạm vi và có quyền
  xác nhận thanh toán ghi nhận khoản đã hoàn ngoài hệ thống, kèm tham chiếu chứng
  từ và đúng số tiền phụ huynh đã xác nhận. Lúc này mới rút, mất quyền sử dụng buổi
  còn lại và đảo đúng doanh thu về nguồn/người giữ tiền ban đầu. Không gọi gateway
  để chuyển tiền. Số tiền làm tròn xuống theo đơn vị nhỏ nhất của tiền tệ như C2.

Báo giá gắn snapshot lô, số buổi và giá trị bằng SHA-256. Báo giá thay đổi thì
không ghi quyết định hoặc quyết toán âm thầm. Lựa chọn đã ghi là bất biến; gửi
lại đúng lựa chọn và hash trả kết quả cũ, kể cả khi lớp đã đóng. Mỗi lựa chọn chỉ
có tối đa một exit hoặc transfer; không cấp lại tiền khi caller mất response.

Sau quyết toán, hệ thống khoá lớp trong transaction khác rồi đếm lại ghi danh và
đơn mở. Chỉ đóng khi cả hai bằng 0. Nếu bước đóng cuối lỗi sau khi quyết toán đã
commit, gửi lại cùng lựa chọn hoặc gọi lại `cancel-class` để thử đóng tiếp.

### API V100

Tiền tố phụ huynh: `/api/app/students/{studentId}/class-cancellations`.
Mọi endpoint dưới tiền tố này yêu cầu role PARENT, quyền nhìn học viên và `PAY`.

| Method và đuôi URL | Nội dung |
|---|---|
| GET tiền tố | Danh sách đang chờ chọn và quyết định đã ghi của học viên |
| GET `/{classId}/options` | Các lớp cùng khoá học có thể xem xét chuyển, kèm nhãn giáo viên/chi nhánh và cờ đầy chỗ |
| GET `/{classId}/preview?choice=REFUND` | Số buổi, tiền, tiền tệ và `quoteHash` |
| GET `/{classId}/preview?choice=TRANSFER&destinationClassId=...` | Báo giá chuyển tương đương, không đổi giá trị |
| POST `/{classId}/choice` | `{ "choice": "REFUND", "quoteHash": "..." }` hoặc TRANSFER kèm `destinationClassId` |

Nhân viên đọc `GET /api/partner/enrollments/class-cancellations/{classId}/choices`
để biết ai chưa chọn, ai chọn hoàn và ai đã xử lý. Phạm vi tenant/chi nhánh áp
như endpoint tiến độ. Chi nhánh cần uỷ quyền `MANAGE_STUDENTS`.

Chủ sở hữu ghi nhận hoàn ngoài bằng
`POST /api/partner/enrollments/class-cancellations/{classId}/students/{studentId}/refund`:

```json
{"externalRef":"bank-receipt-123","amount":600000}
```

`externalRef` bắt buộc, tối đa 200 ký tự; số tiền phải đúng lựa chọn. Đây là xác
nhận của người vận hành rằng khoản hoàn đã xảy ra, không phải xác minh chứng từ
ngân hàng tự động. Ngay cả số tiền 0 cũng cần tham chiếu xác nhận xử lý.
Gửi lại cùng số tiền và `externalRef` đã ghi trả quyết định cũ; tham chiếu khác
trả HTTP 400 `REFUND_REFERENCE_MISMATCH` và không ghi thêm chứng từ.
Lượt gửi lại vẫn cần quyền xác nhận thanh toán hiện hành theo cấu hình tài chính.
Nếu quyết định đã hoàn nhưng không tìm được chứng từ exit khớp lựa chọn/học viên/lớp,
gửi lại trả HTTP 400 `REFUND_EVIDENCE_REVIEW_REQUIRED` để đối soát.
Chứng từ khớp còn phải có outcome `REFUNDED_OUTSIDE`; exit cấp tín dụng không
được hiển thị hoặc chấp nhận như bằng chứng đã hoàn ngoài.
Response quyết định có `resolved`, `transferId`, `exitId`; chưa có lựa chọn thì
`id`, `choice`, tiền và thời điểm là NULL. Không suy tiền bằng 0 từ số buổi hiển
thị mặc định của dòng chưa chọn; luôn lấy báo giá trước khi xác nhận.

### Tiếp tục Q13: dữ liệu cho màn hình chọn lớp

Bản tiếp ngày 2026-10-22 bổ sung API `options` và các trường response, không thêm
migration sau V100. Phần bổ sung này chưa commit hoặc triển khai.

- `options` chỉ cho người giám hộ có quyền `PAY` của học viên đang ACTIVE/FROZEN
  tại lớp đang huỷ. Phạm vi lớp đích lấy theo cây tenant của học viên, bao gồm
  chi nhánh; không lấy tenant từ dữ liệu client gửi lên.
- Chỉ liệt kê lớp cùng `courseId`, đang nhận mới, khác lớp nguồn và học viên chưa
  ACTIVE/FROZEN ở đó. Không có `courseId` thì trả danh sách rỗng. Khi đã ghi lựa
  chọn, danh sách cũng rỗng vì quyết định hiện tại không được thay đổi.
- Mỗi dòng có `id`, `className`, `teacherName`, `partnerName`, `full`. Hai nhãn
  giáo viên/chi nhánh có thể NULL. Lớp đầy vẫn hiện với `full=true` để UI giải
  thích; lớp không giới hạn sức chứa có `full=false`.
- Cờ `full` dùng cùng phép đếm chỗ cố định của `SeatWaitlistService`: gồm học viên
  đang học và các chỗ đang được giữ. Danh sách chỉ hỗ trợ chọn, không giữ chỗ hoặc
  bảo đảm lớp đáp ứng mọi điều kiện quyết toán. UI vẫn phải lấy preview rồi gửi
  `quoteHash`; bước xác nhận tiếp tục kiểm tra sức chứa trong transaction.
- Danh sách/quyết định có thêm `className`, `destinationClassName` để hiển thị.
  Đây là tên hiện tại, không phải bản chụp tên bất biến trong chứng từ.
- Danh sách và chi tiết lớp của nhân viên có thêm `cancellationStartedAt`.
  Khi trường này có giá trị nhưng `closedAt` còn NULL, lớp đang huỷ và chưa đóng.
  UI cần dùng cả hai trường để phân biệt với lớp vẫn đang nhận mới.

UI phụ huynh và nhân viên vẫn chưa được nối trong bản backend này. Các trường
response mới là bổ sung; request chọn/hoàn và schema V100 giữ nguyên.

Kiểm chứng bản tiếp: toàn bộ Java main/test biên dịch được bằng `javac` và
dependency cache. Bộ chọn 13 lớp unit test về huỷ/chuyển lớp, lô buổi, tín dụng và
đối soát điểm có **148 test qua**, gồm các ca mới cho options, quyền PAY, học viên
ngoài phạm vi, thẻ bảo lưu, lớp đầy/không giới hạn và quyết định đã ghi. Đã bổ sung
assertion HTTP cho options, tên lớp và `cancellationStartedAt` trong
`EnrollmentTransferIT`, nhưng **7 test của lớp này không khởi động được context**:
EmbeddedPostgres gặp `java.net.SocketException: Operation not permitted` khi mở
socket. Chưa có assertion HTTP mới nào được thực thi.

Gradle wrapper bị cache read-only; chạy Gradle đã cài với thư mục cache tạm cũng
dừng ở `Could not determine a usable wildcard IP for this machine`. JUnit chạy
trực tiếp với Mockito agent là kiểm chứng thay thế cho unit test, không thay thế
Gradle/Flyway/JPA/API. Không chạy lại migration SQL vì bản tiếp không sửa schema.
Trên môi trường cho phép socket, chạy lại:

```bash
bash gradlew test --tests '*ClassCancellationChoiceServiceTest' \
  --tests '*ClassCancellationServiceTest' --tests '*EnrollmentTransferServiceTest' \
  --tests '*EnrollmentTransferIT'
```

### Schema, tương thích và rollback

V100 thêm `class_cancellation_choices`, liên kết duy nhất từ exit/transfer và
trigger giữ nguyên quyết định, buộc quyết toán đúng lựa chọn. Writer cũ không
được tự cấp tín dụng khi huỷ, chuyển thông thường hoặc rút/xoá ghi danh để lách
đồng ý của phụ huynh. Đường auto-credit cũ trong service cũng bị vô hiệu hoá.

Không backfill sự đồng ý. Tín dụng đã hoàn tất trước V100 giữ nguyên; học viên còn
ACTIVE/FROZEN trong lớp đang huỷ V99 đi vào luồng chọn mới. Không hoàn/chuyển lại
cho người đã được quyết toán. Không xoá bảng, cột hoặc trigger khi rollback.
Writer V99 không hiểu lựa chọn mới và sẽ bị DB chặn tự quyết toán. Giữ writer V100
cho nghĩa vụ đang mở hoặc triển khai bản sửa tương thích; không quay lại luồng
cấp tín dụng tự động. Không tự đảo các bút toán đã commit.

### Phần còn lại

- UI phụ huynh chọn lớp/hoàn và UI chủ trung tâm ghi chứng từ chưa nối.
- Dữ liệu lịch sử thiếu giá lô, nợ buổi hoặc thiếu courseId cần đối soát trước.
  Học viên chưa có tài khoản người giám hộ được cấp PAY cần hoàn tất hồ sơ trước
  khi chọn; nhân viên không được giả lập sự đồng ý của phụ huynh.
- Chưa có quy trình sửa một lựa chọn đã xác nhận. Nếu có chỉnh điểm danh/lô sau
  khi chọn hoàn, quyết toán dừng với `CANCELLATION_QUOTE_CHANGED`; cần đối soát
  chênh lệch trước, không tự thay số tiền đã được đồng ý.
- Chưa tự xác minh tham chiếu ngân hàng, xử lý tiền về muộn từ gateway hoặc trả
  tiền tự động. Những phần C8/báo cáo còn lại đi theo kế hoạch riêng.
- SQL offline và unit test không thay thế Flyway/JPA/HTTP, kiểm quyền thực tế và
  tranh chấp transaction trên môi trường có socket.

## Kiểm chứng V100

Main/test Java biên dịch bằng dependency cache; bộ chọn **300 unit test qua**.
**100 migration trên audit (V0–V100, không có V95 của nhánh Talent)** chạy trong
PostgreSQL 16.15 single-user ở database mới. Chỉ mục CONCURRENTLY cũ dựng thường
trong DB scratch; V99/V100 chạy nguyên văn. Fixture V99 và V100 qua; V100 kiểm
consent, tenant, tính bất biến, gửi lặp, liên kết chứng từ, chuyển đúng course và
chỉ đóng sau khi mọi lựa chọn đã quyết toán. Lịch sử tín dụng cũ được giữ nguyên.

Gradle wrapper không chạy vì cache read-only (`gradle-8.14-bin.zip.lck`). Chạy
JUnit từ cache chọn `EnrollmentExitIT`, `EnrollmentTransferIT`, `SessionLotsIT`,
`ClassCancellationMigrationIT`, `ClassEndIT`: **35 test không khởi động được
context**, cùng nguyên nhân `java.net.SocketException: Operation not permitted`
khi EmbeddedPostgres mở socket. Chưa có bằng chứng Flyway/JPA/HTTP thành công;
phải chạy lại integration và tranh chấp giao dịch trên môi trường cho phép socket.

## V99: nền vòng đời huỷ lớp

Phần dưới ghi lại hành vi và bằng chứng kiểm chứng của bản V99. Hành vi tự cấp
tín dụng trong V99 đã được V100 thay bằng hai lựa chọn nêu trên.

### Hành vi

Trước V99, `cancel-class` đóng lớp trước rồi xử lý từng học viên. Một lô buổi thiếu
giá có thể làm học viên còn ACTIVE trên lớp đã đóng. V99 giữ lớp đang huỷ khi còn
ghi danh ACTIVE/FROZEN hoặc đơn PENDING/PAID/WAITLISTED. Lớp chỉ có `closed_at` sau
khi các bộ đếm này đều bằng 0.

| Trạng thái | `cancellation_started_at` | `closed_at` | Nhận mới |
|---|---|---|---|
| Đang hoạt động | NULL | NULL | Có |
| Đang huỷ | Có | NULL | Không |
| Đã huỷ xong | Có | Có | Không |
| Đóng theo luồng cũ/kết thúc khoá | NULL | Có | Không |

Mốc bắt đầu, lý do và người bắt đầu được giữ nguyên qua các lần gọi lại. Actor
trên từng bút toán tiền vẫn là người thực hiện lần xử lý đó. Không suy ngược lớp
đã đóng trước V99 thành lớp đang huỷ; lớp cũ thiếu trạng thái cần đối soát riêng,
không tự mở lại hoặc tự cấp thêm tín dụng.

### API

Giữ `POST /api/partner/enrollments/cancel-class`, chỉ chủ trung tâm/chi nhánh đúng
phạm vi như trước. Request vẫn gồm `classId`, `reason`.

Response giữ các trường cũ và thêm:

```json
{
  "completed": false,
  "studentsPending": 1,
  "openOrdersPending": 0,
  "cancellationStartedAt": "2026-10-22T08:00:00"
}
```

HTTP 200 có thể là một lượt xử lý chưa xong. FE phải đọc `completed`, các bộ đếm
pending và `failures`; không coi HTTP 200 là lớp đã đóng. Các trường số học viên,
đơn đã xử lý và tín dụng là kết quả **lần gọi hiện tại**, không phải tổng tích luỹ.

Thêm `GET /api/partner/enrollments/class-cancellations/{classId}` cho nhân viên có
quyền quản lý học viên trong phạm vi lớp. Response gồm `classId`, `startedAt`,
`reason`, `completed`, `studentsPending`, `openOrdersPending`. Dùng endpoint này
để đọc lại tiến độ sau khi tải lại trang hoặc mất response.

### Transaction và chạy lại

1. Khoá và đọc mới dòng lớp, kiểm lại tenant/chi nhánh. Ghi trạng thái đang huỷ,
   huỷ buổi chưa bắt đầu theo `TenantClock`, đọc các đơn và ghi danh cần xử lý.
   Transaction này chưa đóng lớp.
2. Xử lý từng đơn và học viên trong transaction riêng như trước. Một người lỗi
   không rollback các khoản đã xử lý thành công của người khác.
3. Khoá lớp lần nữa, đếm lại ghi danh và đơn mở bằng truy vấn SQL. Không dùng entity
   đã giữ trong persistence context để suy trạng thái sau khi caller khác chạy.
   Chỉ đóng khi cả hai bộ đếm bằng 0.

Gọi lại chỉ liệt kê ghi danh/đơn còn cần xử lý. Nếu caller khác vừa xử lý xong thì
không báo lại lỗi “đã rời lớp” như một việc còn tồn. Phần đã cấp tín dụng không
được cấp lại. Lỗi còn thật vẫn trả trong `failures` và lớp tiếp tục đang huỷ.

Buổi đã bắt đầu, buổi đã qua và buổi hôm nay thiếu giờ bắt đầu được giữ nguyên như
bản sửa A5-03. Lịch tương lai đã huỷ không được khôi phục bằng cách sửa lịch.

### Chặn phát sinh mới

`isClosed()` tiếp tục chỉ phản ánh `closed_at`. `isAcceptingEnrollments()` tách
quyền nhận mới: cả lớp đã đóng và lớp đang huỷ đều không nhận mới.

Các luồng đăng ký/duyệt/xác nhận, ghi danh hoặc quay lại sau bảo lưu, lời mời hàng
chờ, lớp đích chuyển/tái tục, học thử/học bù và gán lớp khi import đều kiểm điều
kiện nhận mới. Duyệt kết thúc khoá và tự đóng theo học vụ bỏ qua lớp đang huỷ;
không dùng kết thúc học vụ để thay cho việc xử lý huỷ lớp.

Trigger V99 bảo vệ cả writer cũ hoặc writer đi ngoài service: khoá dòng lớp khi
ghi đăng ký, ghi danh, lịch và lượt đặt mới; từ chối nhận/khôi phục chúng vào lớp
đang huỷ. Trigger cũng chặn đóng sớm, sửa/xoá metadata huỷ, mở lại lớp đã huỷ, xoá
lớp có lịch sử huỷ và ghi kết quả hoàn thành học vụ để lách bước xử lý học viên.
Rút lớp, huỷ đơn và đánh dấu buổi CANCELLED vẫn được ghi để hoàn tất công việc.

### Giới hạn của giai đoạn này

- Luồng tiền vẫn là luồng trước V99: học viên rời lớp nhận tín dụng học phí cho
  100% giá trị buổi chưa học qua C2/C8. Không thay cách tính giá lô hoặc sổ tiền.
- Chưa có hồ sơ lựa chọn của phụ huynh, lớp thay thế được phụ huynh xác nhận,
  chứng từ hoàn ngoài hệ thống gắn với quyết định đó hoặc UI tương ứng. Không coi
  việc cấp tín dụng hiện tại là đã đáp ứng Q13.
- FE cần hiển thị trạng thái đang huỷ, số người/đơn còn lại và thao tác thử lại.
- Lớp đã đóng từ trước nhưng còn học viên không được tự sửa bằng V99. API trả
  `CLASS_ALREADY_CLOSED`; cần đối soát và xử lý từng nghĩa vụ qua luồng được duyệt.
- Tiền về muộn từ gateway, trường hợp nhiều tiền tệ trong báo cáo và các phần C8
  còn lại tiếp tục theo kế hoạch riêng.

Bước tiếp theo của Q13 là lưu và thực thi lựa chọn chuyển lớp tương đương hoặc
hoàn phần chưa học của phụ huynh; giữ các điều kiện đóng cuối cùng của V99.

### Tương thích và rollback

Schema thêm cột nullable và trigger, không sửa dữ liệu lịch sử. Lớp cũ không có
metadata huỷ giữ cách đóng/mở thông thường. Các trường response mới là bổ sung;
client cũ vẫn phải được cập nhật để hiểu kết quả huỷ chưa hoàn tất.

Khi nhiều phiên bản chạy cùng lúc, writer cũ không biết trạng thái đang huỷ vẫn
bị trigger chặn nhận mới/đóng sớm. Bản trước V99 đóng lớp ở đầu quy trình nên không
thể tiếp tục một lớp đang huỷ còn nghĩa vụ: nó sẽ bị DB từ chối. Vì vậy cần dùng
writer V99 xử lý hết các lượt đang huỷ trước khi rollback về bản cũ, hoặc giữ V99
để vận hành các lớp đó. Không drop cột/trigger, xoá trạng thái huỷ hoặc mở lại lớp
để ép writer cũ chạy. Các khoản tiền đã ghi không được đảo tự động.

### Kiểm chứng

Main/test Java biên dịch bằng dependency cache. Bộ chọn **283 unit test qua**,
gồm 13 ca mới về vòng đời huỷ/ghi danh và 270 ca hồi quy. **99 migration hiện có
trên audit, V0–V99 không có V95 của nhánh Talent**, qua PostgreSQL 16.15 single-user
trong database mới. Chỉ mục CONCURRENTLY cũ dựng thường trong DB scratch; V99 chạy
nguyên văn. Fixture kiểm 15 tình huống bị chặn, đơn mở còn tồn, hoàn tất sau xử lý,
giữ buổi quá khứ và hành vi lớp thông thường. SQL offline không thay thế
Flyway/JPA/HTTP hoặc kiểm tranh chấp thực tế.

Có thêm ca HTTP xử lý lỗi giá rồi thử lại, chống cấp lại tín dụng, đọc tiến độ
khác tenant, huỷ đồng thời và fixture schema. Bộ chọn integration
`EnrollmentExitIT`, `ClassEndIT`, `ClassCancellationMigrationIT` có 23 test;
cả 23 không khởi động được context vì
`java.net.SocketException: Operation not permitted`, chưa chạy assertion API.
Cần chạy lại trên môi trường cho phép socket PostgreSQL trước khi merge/deploy.

```bash
bash gradlew test --tests '*ClassCancellation*' --tests '*EnrollmentServiceTest' \
  --tests '*EnrollmentExitIT' --tests '*EnrollmentChangeIT' \
  --tests '*EnrollmentTransferIT' --tests '*ClassEndIT' \
  --tests '*TrialIT' --tests '*MakeupIT'
```

## Contract frontend Q13 — READY, 2026-10-24

READY ở đây nghĩa là route/DTO đã có để nối UI; không có nghĩa integration,
merge hoặc deployment đã qua. Không thay đổi route hay payload trong lượt này.
Nguồn chuẩn: `ClassCancellationChoiceController`, các record `Quote`,
`Decision`, `ClassOption` trong `ClassCancellationChoiceService` và API V100
được mô tả phía trên.

Bổ sung `studentName` vào `Decision` ngày 2026-10-26: lấy từ hồ sơ học viên
trong phạm vi đã kiểm quyền; danh sách staff đọc tên theo lô. Tên có thể NULL
nếu hồ sơ không còn, nên UI giữ fallback mã học viên. Route, request và các
trường cũ giữ nguyên. Bổ sung tiếp ngày 2026-10-26: `guardianUserId`, `resolvedAt`,
`refundReference`, `refundRecordedByUserId` ở cuối `Decision`, đều nullable khi
chưa có lựa chọn/quyết toán/chứng từ. Tham chiếu và người ghi hoàn chỉ lấy từ
`EnrollmentExit` có `cancellationChoiceId`, học viên và lớp khớp quyết định;
không lấy chứng từ khác theo `exitId` đơn thuần. `refundReference` không chứng
minh ngân hàng đã chuyển tiền; đó là tham chiếu hoàn ngoài do chủ sở hữu xác nhận.
Bản mở rộng này là `READY` cho frontend, 19/19 unit test Q13 qua; chưa kiểm HTTP thật.

- Phụ huynh dùng list/options/preview/choice dưới
  `/api/app/students/{studentId}/class-cancellations`.
  Cần role PARENT và quyền PAY của học viên. `ClassOption` trả `id`,
  `className`, `teacherName`, `partnerName`, `full`; không tự lọc mất thông tin
  đầy chỗ hoặc cho rằng options đồng nghĩa đã giữ chỗ.
- `Quote` trả `studentId`, `classId`, `choice`, `destinationClassId`,
  `sessions`, `amount`, `currencyCode`, `quoteHash`. Lấy quote ngay trước khi
  ghi lựa chọn, gửi nguyên hash 64 ký tự; không tự tính tiền ở client.
- `Decision` trả các trường định danh/lựa chọn/số tiền tương ứng, `chosenAt`,
  `resolved`, `transferId`, `exitId`, `className`, `destinationClassName`,
  `studentName`, `guardianUserId`, `resolvedAt`, `refundReference`,
  `refundRecordedByUserId`.
  Chưa chọn thì các field nullable là NULL; không tự hiển thị đã hoàn khi
  `resolved=false`. REFUND chờ chủ sở hữu ghi chứng từ hoàn ngoài.
- Staff list cho CENTER/COMPLEX/PARTNER/RECEPTION/ACADEMIC theo tenant/nhánh;
  nhánh cần uỷ quyền MANAGE_STUDENTS. Ghi hoàn ngoài chỉ dành cho chủ sở hữu
  CENTER/COMPLEX/PARTNER trong phạm vi hợp lệ, không dành cho lễ tân/học vụ.

Ví dụ yêu cầu chọn hoàn, sau khi preview trả amount 600000 và currencyCode VND:

```json
{"choice":"REFUND","quoteHash":"<64-character hash returned by preview>"}
```

Đây là mẫu hình dạng; thay placeholder bằng hash thật từ preview. Sau lựa chọn,
hiển thị chờ hoàn nếu chưa resolved; không gọi endpoint staff từ tài khoản cha mẹ.
Chủ sở hữu xác nhận bên ngoài bằng `{ "externalRef": "receipt-example",
"amount": 600000 }`, giữ tiền tệ từ quyết định, không suy từ quốc gia.

Các lỗi nghiệp vụ trả HTTP 400 qua errorCode:

| errorCode | UI cần làm |
| --- | --- |
| CANCELLATION_QUOTE_CHANGED | Tải quote mới, yêu cầu người dùng xem và xác nhận lại. |
| CANCELLATION_CHOICE_EXISTS | Tải quyết định đã ghi; không tự thay lựa chọn. |
| SESSION_LOTS_UNPRICED | Hiện cần trung tâm đối soát; không coi giá trị thiếu là 0. |
| CANCELLATION_ENROLLMENT_INACTIVE | Tải lại trạng thái ghi danh, ngừng thao tác lựa chọn. |
| CLASS_NOT_CANCELLING | Tải lại lớp; ngừng thao tác lựa chọn. |
| CANCELLATION_OPTION_INVALID | Tải lại lựa chọn/lớp đích hợp lệ. |
| CANCELLATION_CHOICE_REQUIRED | Chờ phụ huynh chọn REFUND trước khi ghi hoàn ngoài. |
| CANCELLATION_NOT_REFUND | Tải quyết định; không ghi hoàn cho lựa chọn TRANSFER. |
| REFUND_AMOUNT_MISMATCH | Đối chiếu đúng số tiền từ quyết định. |

Lỗi quyền và validation giữ hợp đồng chung hiện có; không biến lỗi thành thành
công hoặc tự gửi lựa chọn khác. Claude báo contract gap vào file tiến độ riêng;
Codex sở hữu mọi thay đổi backend sau mốc READY.
