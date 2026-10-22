# A5-02 / Q13 — vòng đời huỷ lớp, giai đoạn 1

Bản backend ngày 2026-10-22, nhánh `audit/sprint1-p0`, migration V99.
Chưa triển khai. Đây là phần sửa trạng thái và khả năng chạy lại; **chưa hoàn tất
Q13 cho phụ huynh chọn chuyển lớp hoặc hoàn tiền**. Kế hoạch gốc ở
[BUSINESS_AUDIT_2026-10-19.md](BUSINESS_AUDIT_2026-10-19.md).

## Hành vi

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

## API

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

## Transaction và chạy lại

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

## Chặn phát sinh mới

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

## Giới hạn của giai đoạn này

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

## Tương thích và rollback

Schema thêm cột nullable và trigger, không sửa dữ liệu lịch sử. Lớp cũ không có
metadata huỷ giữ cách đóng/mở thông thường. Các trường response mới là bổ sung;
client cũ vẫn phải được cập nhật để hiểu kết quả huỷ chưa hoàn tất.

Khi nhiều phiên bản chạy cùng lúc, writer cũ không biết trạng thái đang huỷ vẫn
bị trigger chặn nhận mới/đóng sớm. Bản trước V99 đóng lớp ở đầu quy trình nên không
thể tiếp tục một lớp đang huỷ còn nghĩa vụ: nó sẽ bị DB từ chối. Vì vậy cần dùng
writer V99 xử lý hết các lượt đang huỷ trước khi rollback về bản cũ, hoặc giữ V99
để vận hành các lớp đó. Không drop cột/trigger, xoá trạng thái huỷ hoặc mở lại lớp
để ép writer cũ chạy. Các khoản tiền đã ghi không được đảo tự động.

## Kiểm chứng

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
