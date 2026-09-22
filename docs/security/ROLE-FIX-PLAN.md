# Kế hoạch xử lý lỗ hổng phân quyền MoovPark

> Kế hoạch ban đầu 20/09/2026. Chiến lược đã đổi sau khi xác nhận chưa có người dùng —
> xem ROLE-FIX-LOG.md.

**Ngày lập:** 20/09/2026
**Trạng thái:** 6/6 lỗ hổng đã được kiểm chứng bằng test chạy thật, không có dương tính giả.

## Bối cảnh — ba tài liệu trước đó

| File | Nội dung | Độ tin cậy |
|---|---|---|
| `docs/ROLE-MAP.md` | Bản đồ phân quyền, 17 vai trò, sinh từ đọc mã nguồn | Mô tả, chưa kiểm chứng |
| `docs/ROLE-AUDIT.md` | Kiểm toán vòng 2: 12 giả thuyết + tự tìm thêm, phân tích kiến trúc, đề xuất P0/P1/P2 | Đọc code, chưa chạy thử |
| `docs/ROLE-AUDIT-VERIFY.md` | 6 integration test chạy thật, có body trả về làm bằng chứng | **Đã kiểm chứng** |

File này là kế hoạch hành động, gộp từ ba file trên. Không phân tích lại.

---

## Sáu lỗ hổng đã xác nhận

Nguồn: `RoleAuditVerificationIT` — `tests=6 failures=6 errors=0`, tất cả đều fail đúng
như dự đoán, nghĩa là cả 6 lỗ hổng đều có thật.

| # | Lỗ hổng | Ai khai thác được | Lấy được gì | Mục sửa |
|---|---|---|---|---|
| 1 | `GET /api/certificates?partnerId=B` | Tài khoản **phụ huynh** bất kỳ | Chứng chỉ + báo cáo học tập của học viên trung tâm khác | P0-4, P0-5 |
| 2 | `GET /api/translation-reviews` | Mọi token app | Hàng chờ dịch của toàn bộ trung tâm trong hệ thống | P0-3 |
| 3 | `GET /api/partners/center/sub-partners?centerId=B` | Chủ trung tâm A | Danh sách chi nhánh của trung tâm B, kèm gói dịch vụ, uỷ quyền, toạ độ | P0-2 |
| 4 | `GET /api/notifications?partnerId=B` | Nhân viên tenant A | Thông báo nội bộ của tenant B | P0-1 |
| 5 | HR tạo nhân viên với `role: ACCOUNTANT` | Tài khoản HR | Tự cấp cho mình toàn bộ quyền tài chính | P0-7 |
| 6 | `POST /api/partner/registrations` với `"status":"CONFIRMED"` | Lễ tân, kinh doanh | Đơn "đã đóng tiền" không hoá đơn, không ghi sổ | P0-9 |

**Bốn lỗ hổng đầu vượt ranh giới giữa các trung tâm.** Đó là loại nặng nhất: dữ liệu của
khách hàng này lọt sang khách hàng khác. Riêng lỗ hổng số 1 để lộ dữ liệu cá nhân của
trẻ vị thành niên.

---

# VIỆC 1 — Kiểm tra xem đã bị khai thác chưa

**Làm ngay, trước khi vá.** Sau khi vá thì không còn cách nào biết quá khứ ra sao.

## Vì sao phải tra access log chứ không tra nhật ký ứng dụng

`security/AuditLogFilter.java:41-43` chỉ ghi `POST/PUT/PATCH/DELETE`. Cả bốn lỗ hổng rò dữ
liệu đều là `GET`, nên nhật ký thao tác của hệ thống **không có gì**. Chỗ duy nhất còn dấu
vết là access log của nginx hoặc load balancer.

## Lệnh tra

```bash
grep -E "GET /api/(certificates|reports|notifications|translation-reviews|partners/center/sub-partners)" access.log \
  | grep -E "partnerId=|centerId=" \
  | awk '{print $1, $7}' | sort | uniq -c | sort -rn
```

## Dấu hiệu đáng ngờ

- Một IP hoặc một token gọi với **nhiều giá trị `partnerId` khác nhau** trong thời gian ngắn.
- Gọi với `partnerId` **không phải của mình** (đối chiếu với bảng `users` / `staffs` / `partners`).
- Tần suất gọi bất thường vào các endpoint danh sách.
- `/api/translation-reviews` được gọi bởi tài khoản không phải chủ trung tâm.

## Nếu access log không giữ query string

Bật ngay (nginx: `log_format` phải có `$request` hoặc `$query_string`), và ghi nhận rõ trong
báo cáo rằng **giai đoạn trước không kết luận được**. Đừng viết "không phát hiện dấu hiệu
khai thác" khi thực chất là không có dữ liệu để kiểm.

## Nghĩa vụ pháp lý

Lỗ hổng số 1 để lộ dữ liệu cá nhân của trẻ em. Tuỳ hợp đồng đã ký với các trung tâm và theo
Nghị định 13/2023/NĐ-CP về bảo vệ dữ liệu cá nhân, nếu xác định có rò rỉ thật thì **có thể
phát sinh nghĩa vụ thông báo**.

Đây không phải tư vấn pháp lý. Cần chuyển cho người phụ trách pháp lý của công ty quyết định,
và đừng bỏ qua vì nghĩ đây thuần tuý là chuyện kỹ thuật.

## Checklist Việc 1

- [ ] Xác định access log nằm ở đâu, giữ được bao lâu
- [ ] Kiểm tra log có ghi query string không
- [ ] Chạy lệnh tra cho 5 endpoint
- [ ] Đối chiếu `partnerId` trong log với `partnerId` thật của tài khoản gọi
- [ ] Viết kết luận: có / không / không đủ dữ liệu để kết luận
- [ ] Nếu có hoặc không kết luận được → chuyển cho bộ phận pháp lý
- [ ] Bật ghi query string nếu chưa có

---

# VIỆC 2 — Vá theo ba đợt

Không làm cả 6 một lượt. Chia theo bản chất lỗi và theo mức độ ảnh hưởng tới quy trình
làm việc.

| Đợt | Nội dung | Vì sao tách ra | Ước tính |
|---|---|---|---|
| **1** | 4 lỗ hổng rò chéo tenant (P0-1 → P0-5) | Cùng một bản chất, cùng một cách sửa, khách hàng khai thác được | ~1 ngày |
| **2** | HR leo thang quyền + `status` nhận từ client (P0-7, P0-9) | Rủi ro nội bộ, cần thông báo trước cho HR | ~2 ngày |
| **3** | Nhóm thất thoát tiền (P0-8, P0-10 → P0-14) | Phải đổi cả quy trình làm việc, không chỉ đổi code | 1 sprint |

## 2.1. Prompt cho Đợt 1

Dán nguyên khung dưới đây vào công cụ AI có quyền đọc repo.

````
Đọc docs/ROLE-AUDIT-VERIFY.md và docs/ROLE-AUDIT.md.

ĐỢT 1 — chỉ sửa 4 lỗ hổng rò chéo tenant. KHÔNG đụng tới mục 5 và 6.

Trước khi sửa bất cứ dòng nào, làm bước khảo sát này và báo cáo cho tôi, rồi DỪNG:
  a) grep toàn bộ moovpark-web, moovpark-family-web, moovpark-teacher-web,
     moovpark-staff-web, moovpark-center-web, moovpark-mobile, moovpark-mobile-rn
     tìm mọi nơi đang gọi:
       /api/certificates, /api/reports, /api/translation-reviews,
       /api/notifications, /api/partners/center/sub-partners
  b) Với mỗi nơi tìm được: client nào gọi, bằng vai trò nào, có truyền
     partnerId/centerId không, và giá trị đó lấy từ đâu.
  c) Kết luận: nếu vá theo đúng ROLE-AUDIT (P0-1 đến P0-5) thì màn hình nào sẽ vỡ.

Sau khi tôi duyệt kết quả khảo sát, mới sửa, theo đúng thứ tự P0-3 → P0-2 → P0-4/P0-5
→ P0-1, và sau MỖI mục:
  - chạy lại RoleAuditVerificationIT, dán kết quả thật
  - chạy toàn bộ test suite hiện có, dán kết quả thật
  - diff phải nhỏ, chỉ chạm đúng file của mục đó

QUY TẮC
- KHÔNG sửa test để nó xanh. Test phải xanh vì code đã đúng.
- Nếu một bản vá làm hỏng test khác, báo lại, đừng tự ý nới lỏng.
- Mỗi mục là một commit riêng, message ghi rõ mã mục (vd "fix(P0-3): ...").
- Ghi nhật ký vào docs/ROLE-FIX-LOG.md: sửa gì, file nào, test trước/sau.
````

### Vì sao bước khảo sát là bắt buộc

P0-4 bắt `TemplateScopeResolver` ném `Forbidden` thay vì trả fallback. Nếu app phụ huynh
đang gọi nhầm đường đó thật, vá xong là app trắng màn hình. Mười lăm phút grep tiết kiệm
được một lần rollback lúc nửa đêm.

### Thứ tự sửa và lý do

| Thứ tự | Mục | File | Vì sao ở vị trí này |
|---|---|---|---|
| 1 | P0-3 | `TranslationReviewController.java:151-175` | Rủi ro vỡ bằng 0, bỏ `catch → null` |
| 2 | P0-2 | `PartnerController.java:456-460` | Web đã gọi với `centerId` = chính mình, không vỡ |
| 3 | P0-4, P0-5 | `TemplateScopeResolver.java:104-105`, `Endpoints.java`, `ReportController.java:92-108` | Rủi ro cao nhất, làm sau khi đã quen tay |
| 4 | P0-1 | `NotificationController.java:72-119` | Phải giữ nhánh riêng cho Teacher/Parent dùng `/api/app/notifications` |

## 2.2. Đợt 2 — sau khi Đợt 1 xanh hết

| Mục | Việc | File | Lưu ý |
|---|---|---|---|
| P0-7 | HR: danh sách `HR_ASSIGNABLE`, cấm tự sửa mình, đổi email phải xác minh | `StaffServiceImpl.java:50,128,139`, `JobApplicationServiceImpl.java:347` | **Thông báo trước cho HR.** Nếu họ đang tạo tài khoản kế toán hợp lệ thì phải chuyển việc đó cho chủ trường |
| P0-9 | Bỏ `status` khỏi DTO tạo đơn, ép `PENDING` | `dto/request/RegistrationRequest.java:11`, `RegistrationServiceImpl.java:231` | Kiểm frontend có gửi `status` không trước khi bỏ |
| P1-4 | `JwtAuthenticationFilter` kiểm `isEnabled()` và `staff.isActive` | `JwtAuthenticationFilter.java:83-95`, `StaffServiceImpl.java:179-186` | **Kéo từ P1 lên.** Hiện khoá tài khoản nhân viên xong họ vẫn dùng token cũ tới 24h, không có đường thu hồi |

### Vì sao kéo P1-4 lên Đợt 2

`ROLE-AUDIT.md` mục 3.3 dòng D3: `staffs.is_active` và `users.is_active` không ai giữ đồng bộ.
`StaffServiceImpl.toggleStatus:179-186` chỉ set `staff.active`, còn `JwtAuthenticationFilter:83-95`
không kiểm gì ngoài username và hạn token. Token sống 24h (`JwtService.java:45`).

Hệ quả: sa thải một người lúc 9 giờ sáng thì tới 9 giờ sáng hôm sau họ vẫn vào được hệ thống.
Đây là thứ sẽ xảy ra trong thực tế, không phải giả thuyết.

## 2.3. Đợt 3 — nhóm thất thoát tiền

P0-8, P0-10, P0-11, P0-12, P0-13, P0-14 trong `ROLE-AUDIT.md`.

Nhóm này khác hẳn hai đợt trên: sửa code xong vẫn phải đổi cách làm việc. Ví dụ P0-11 đặt
trần giảm giá thì phải chốt với kinh doanh trần là bao nhiêu; P0-8 cấm kế toán tự duyệt lương
cho mình thì phải có người khác duyệt.

**Đừng nhét chung sprint với Đợt 1 và 2.** Cần họp với vận hành trước khi viết code.

## Checklist Việc 2

- [ ] Đợt 1 — khảo sát client, duyệt kết quả
- [ ] Đợt 1 — P0-3 xanh
- [ ] Đợt 1 — P0-2 xanh
- [ ] Đợt 1 — P0-4, P0-5 xanh
- [ ] Đợt 1 — P0-1 xanh
- [ ] Đợt 1 — toàn bộ test suite xanh, deploy staging, kiểm tay app phụ huynh
- [ ] Đợt 2 — thông báo HR trước
- [ ] Đợt 2 — P0-7, P0-9, P1-4
- [ ] Đợt 3 — họp vận hành chốt trần giảm giá và quy trình duyệt lương

---

# VIỆC 3 — Hai phát hiện hạ tầng, đừng để rơi

Mục 4 của `ROLE-AUDIT-VERIFY.md` nêu hai thứ quan trọng hơn vẻ ngoài của chúng. Chúng không
phải lỗ hổng, nhưng là lý do vì sao sáu lỗ hổng kia tồn tại được lâu đến vậy.

## 3.1. Khoá JWT trong `application-test.yml` không ký nổi HS512

Khoá placeholder chỉ 52 byte, `JwtService` ký HS512 cần tối thiểu 64 byte. Mọi test muốn
phát hành token thật đều ném `WeakKeyException`.

**Nghĩa là:** trước hôm nay, dự án chưa từng có một test nào phát hành token thật. Toàn bộ
tầng bảo mật chưa bao giờ được test tự động. Sáu lỗ hổng trên nằm đúng vùng đó.

**Sửa:** đổi placeholder thành chuỗi ≥ 64 byte. Một dòng cấu hình, không đụng code.
Làm luôn, không cần chờ đợt nào.

## 3.2. Profile test không dựng được bảng có cột `jsonb`

Hibernate chỉ log WARN rồi bỏ qua, nên `subscription_plans` không tồn tại trên H2. Mọi luồng
đi qua `PlanQuotaValidator` sẽ trả 500.

**Nghĩa là:** không viết được contract test (P1-2) — cái duy nhất ngăn loại lỗi này tái diễn.

**Sửa:** chuyển sang Testcontainers Postgres, hoặc H2 `MODE=PostgreSQL` với kiểu thay thế
cho `jsonb`. Mở ticket riêng, làm **song song** với Đợt 1, không xếp sau.

Nếu bỏ qua mục này thì sáu tháng nữa sẽ lại có một file audit y hệt file này.

## 3.3. Xử lý 6 test đang cố tình đỏ

Sáu test trong `RoleAuditVerificationIT` hiện fail có chủ đích — chúng là spec, không phải lỗi.

Đừng để chúng làm đỏ CI chung, vì đội sẽ quen với màu đỏ rồi bỏ qua cả những lỗi thật.

**Cách làm:** tách thành một job CI riêng tên kiểu `known-vulnerabilities`, cho phép fail,
hiển thị rõ còn bao nhiêu cái chưa vá. Sửa xong mục nào thì chuyển test tương ứng sang job
chính làm regression.

## Checklist Việc 3

- [ ] Sửa khoá JWT trong `application-test.yml` (≥ 64 byte)
- [ ] Mở ticket Testcontainers Postgres, gán người, chạy song song Đợt 1
- [ ] Tách job CI `known-vulnerabilities`
- [ ] Sau Đợt 1: chuyển 4 test tương ứng sang job CI chính
- [ ] Sau khi có Testcontainers: viết contract test P1-2 (ma trận endpoint × role)

---

# Thứ tự ưu tiên tổng thể

| Khi nào | Việc | Ai làm |
|---|---|---|
| Hôm nay | Việc 1 — tra access log | DevOps |
| Hôm nay | 3.1 — sửa khoá JWT test | Bất kỳ ai, 5 phút |
| Hôm nay | Nếu có dấu hiệu rò → báo pháp lý | Quản lý |
| Ngày 1–2 | Đợt 1 — 4 lỗ hổng chéo tenant | Backend |
| Song song | 3.2 — Testcontainers | Backend khác |
| Ngày 3–4 | Đợt 2 — HR, status đơn, thu hồi token | Backend |
| Sprint sau | Đợt 3 — nhóm tiền | Backend + vận hành |
| Sau Testcontainers | P1-2 contract test | Backend |
| Khi có nhịp | P1-3 gom resolver, P2 kiến trúc | Backend |

---

# Nguyên tắc chung cho toàn bộ kế hoạch

1. **Không sửa test cho xanh.** Test xanh phải vì code đúng.
2. **Mỗi mục một commit**, message ghi mã mục để truy ngược được.
3. **Chạy test thật, dán kết quả thật.** Không chấp nhận "đã sửa xong" mà không có output.
4. **Bản vá nào làm hỏng test khác thì báo lại**, không tự nới lỏng điều kiện.
5. **Ghi nhật ký** vào `docs/ROLE-FIX-LOG.md` để lần sau không phải điều tra lại từ đầu.
6. **Gốc chung của phần lớn lỗi:** mỗi controller tự viết resolver phạm vi riêng thay vì dùng
   `CallerContextService` fail-closed. Vá từng lỗ là chữa triệu chứng. P1-3 mới là chữa gốc.
