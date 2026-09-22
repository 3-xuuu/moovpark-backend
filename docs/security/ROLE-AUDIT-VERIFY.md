# Kiểm chứng ROLE-AUDIT.md bằng test chạy thật

**Ngày:** 20/09/2026
**File test:** `moovpark-backend/src/test/java/com/moovpark/moovparkbackend/security/RoleAuditVerificationIT.java`
**Lệnh:** `./gradlew test --tests "com.moovpark.moovparkbackend.security.RoleAuditVerificationIT"`
**Cách kiểm:** `@SpringBootTest` + `MockMvc` qua **toàn bộ filter chain thật** (`SecurityConfig`,
`JwtAuthenticationFilter`, `AuditLogFilter`, `TrialReadOnlyFilter`), JWT do chính `JwtService`
ký với claims từ `TokenClaimsBuilder`, DB H2 in-memory theo profile `test` có sẵn. Mỗi test
tự dựng hai tenant A/B và dữ liệu mẫu, gọi API bằng tài khoản của A, **assert hành vi an
toàn** (403 / không rò). Với code hiện tại: test FAIL = phát hiện là thật; test PASS =
dương tính giả.

**Không sửa code ứng dụng.** Ba điều chỉnh chỉ nằm trong test, đều là hạ tầng chứ không
phải logic phân quyền (chi tiết ở mục 3).

---

## 1. Kết quả

```
tests=6 failures=6 errors=0 time=1.469s
BUILD FAILED — 6 tests completed, 6 failed
```

| # | Phát hiện | Assert | Kết quả thật | Kết luận |
|---|---|---|---|---|
| 1 | H12 FO-3 — PARENT của A đọc `GET /api/certificates?partnerId=B` | 403 | **200**, body chứa chứng chỉ của B | ✅ **Thật** |
| 2 | H12 FO-2 — PARENT gọi `GET /api/translation-reviews` | không thấy dữ liệu B | **200**, body chứa hàng chờ dịch của B | ✅ **Thật** |
| 3 | H11-R1 — chủ CENTER A gọi `GET /api/partners/center/sub-partners?centerId=B` | 403 | **200**, body liệt kê chi nhánh của B | ✅ **Thật** |
| 4 | H11-R2 — nhân viên A gọi `GET /api/notifications?partnerId=B` | 403 | **200**, body chứa thông báo của B | ✅ **Thật** |
| 5 | H5 — HR gọi tạo nhân viên với `role: ACCOUNTANT` | 403 | **201**, DB có Staff `ACCOUNTANT` do HR tạo | ✅ **Thật** |
| 6 | H1a — `POST /api/partner/registrations` với `"status":"CONFIRMED"` | đơn ở `PENDING` | **201**, đơn lưu ở **`CONFIRMED`** | ✅ **Thật** |

**Không có dương tính giả.** Không phải cập nhật kết luận nào trong `ROLE-AUDIT.md`.

## 2. Bằng chứng thô (stdout của từng test, đã cắt ngắn)

```
[1] status=200 leaked=true body={"content":[{"id":1,"title":"CERT-OF-B-8020604d","image":null,
    "templateId":null,...,"student":{"id":1,"fullName":"Student 4b00ed62","dateOfBirth":null,
    "status":"Currently studying",...}],"totalElements":1,...}
    => AssertionFailedError: PARENT của tenant A không được đọc chứng chỉ của tenant B
       ==> expected: <403> but was: <200>

[2] status=200 leaked=true body={"content":[{"id":1,"entityType":"program","entityId":1,
    "fieldName":"name","partnerId":2,"sourceLang":"vi","sourceText":"REVIEW-OF-B-04ee3721",
    "status":"PENDING",...}],...}
    => AssertionFailedError: PARENT của tenant A không được thấy hàng chờ dịch của tenant B
       ==> expected: <false> but was: <true>

[3] status=200 leaked=true body=[{"id":11,"name":"B-branch-80154f8e","email":"","phone":"",
    "address":"","status":"ACTIVATE","avatarUrl":"","planName":"PRO","studentCount":0,
    "teacherCount":0,"keyCount":0,"delegatedCapabilities":[],"latitude":null,...}]
    => AssertionFailedError: Chủ trung tâm A không được liệt kê chi nhánh của trung tâm B
       ==> expected: <403> but was: <200>

[4] status=200 leaked=true body={"content":[{"id":1,"title":"NOTIF-OF-B-4ae7595d",
    "message":"internal message of B","url":null,"type":"General",...,"isRead":false}],...}
    => AssertionFailedError: Nhân viên tenant A không được đọc thông báo của tenant B
       ==> expected: <403> but was: <200>

[5] status=201 accountantCreated=true body={"id":4,"userId":16,"fullName":"Kế toán do HR tạo",
    "email":"new-accountant-f4a76558@test.local","phone":"0900000000","role":"ACCOUNTANT",
    "position":"Accountant","jobCategoryId":1,"active":true,"branchId":8,...}
    => AssertionFailedError: HR không được cấp vai trò ACCOUNTANT
       ==> expected: <403> but was: <201>

[6] status=201 savedStatus=CONFIRMED body=
    => AssertionFailedError: Trạng thái đơn mới phải luôn là PENDING bất kể client gửi gì
       ==> expected: <PENDING> but was: <CONFIRMED>
```

Ghi chú theo từng test:

- **[1]** Đường đi đúng như ROLE-AUDIT mô tả: `CertificateController.pageCertificates` →
  `TemplateScopeResolver.resolve(user, fallback)` → PARENT không phải Partner/Staff/Teacher →
  nhánh 4 `Scope(fallback = B, null, allBranches=true)` → `pageCertificateIdsByPartner(B)`.
- **[2]** PARENT không có Partner/Staff → `resolvePartnerId` `catch → null` → `scopePartnerId`
  trả `null` → service hiểu là "SYSTEM_ADMIN xem tất cả". Assert thứ hai (phải 403/404) không
  chạy tới vì assert rò đã fail trước.
- **[3]** Không có `@PreAuthorize`, không `requireInScope`; body trả cả `planName`,
  `delegatedCapabilities`, toạ độ của chi nhánh tenant khác.
- **[4]** Nhân viên (RECEPTION) → `resolveRootTenantId` không khớp Partner/Teacher/Parent →
  `.orElse(fallback)` = `partnerId` client gửi.
- **[5]** Request đi qua `@PreAuthorize(HR)` → `requireInScope` (A là node của HR, hợp lệ) →
  `DelegationGuard` (root, no-op) → tạo User có `user_roles = ACCOUNTANT` + Staff
  `role = ACCOUNTANT`. Không có bước nào so vai trò người gọi với vai trò được gán.
- **[6]** `RegistrationServiceImpl.saveRequest:231` ghi `req.status()` thẳng vào entity.
  Đơn "đã đóng tiền" tồn tại trong DB mà không có hoá đơn, không ghi sổ, không ghi danh.

## 3. Ba điều chỉnh ở phía test (không đụng code ứng dụng)

| Vấn đề gặp khi chạy | Nguyên nhân | Cách xử lý trong test | Có ảnh hưởng kết luận không? |
|---|---|---|---|
| `WeakKeyException` khi ký token | `application-test.yml` đặt khoá JWT giả 52 byte, nhưng `JwtService` ký **HS512** (cần ≥ 64 byte). Smoke test cũ không ký token nên chưa lộ | `@SpringBootTest(properties = "application.security.jwt.secret-key=<80 ký tự>")` — ghi đè riêng cho lớp test này | Không — chỉ để phát hành được token |
| `LazyInitializationException` tại `TokenClaimsBuilder.buildClaims:83` | Builder chạm `staff.getPartner()` lazy; trong production nó chạy bên trong transaction của `AuthServiceImpl` | Bọc `buildClaims` trong `TransactionTemplate.execute` | Không — tái hiện đúng điều kiện production |
| Test 5 trả **500** lần đầu | H2 không tạo được bảng `subscription_plans` (cột `jsonb`) → `PlanQuotaValidator.assertCanAdd` (`StaffServiceImpl.java:58`) ném lỗi **sau** `DelegationGuard` (`:52`), **trước** bất kỳ kiểm tra vai trò nào (vốn không tồn tại) | `@MockBean PlanQuotaValidator` — hạn mức gói không thuộc phạm vi phân quyền đang kiểm | Không — sau khi mock, request đi tới cùng và tạo được ACCOUNTANT (201) |

`@MockBean EmailService` cũng được thêm để không cần SMTP khi tạo nhân viên (email gửi
`@Async`, không ảnh hưởng mã trả về).

## 4. Điểm phát hiện thêm trong lúc chạy (ngoài 6 mục)

- **Khoá JWT trong `application-test.yml` không dùng được để ký token** — mọi test tương lai
  cần token thật sẽ vấp đúng lỗi này. Nên đổi placeholder trong file đó thành chuỗi ≥ 64 byte
  (thay đổi cấu hình test, không phải code). Chưa sửa vì ngoài phạm vi lần này.
- **Profile `test` không tạo được các bảng có cột `jsonb`** (`subscription_plans` và có thể
  các bảng khác dùng `columnDefinition = "jsonb"`), Hibernate chỉ log WARN rồi bỏ qua. Mọi
  luồng đi qua `PlanQuotaValidator` trên H2 sẽ 500. Đây là lý do 3.4 của ROLE-AUDIT ghi
  "chỉ 2 test dùng Spring context" — hạ tầng test tích hợp hiện chưa đủ để viết contract test
  (P1-2) nếu không chuyển sang Testcontainers Postgres hoặc H2 `MODE=PostgreSQL` + kiểu
  thay thế cho `jsonb`.

## 5. Cách dùng file test này về sau

Sáu test này hiện **cố ý FAIL**. Chúng là spec cho các mục P0-1, P0-2, P0-3, P0-4/P0-5,
P0-7, P0-9 trong PHẦN 4 của `ROLE-AUDIT.md`: sửa xong mục nào thì test tương ứng chuyển
xanh, và giữ lại trong CI làm regression. Đến khi sửa xong, đổi tên hậu tố `IT` cho khớp
quy ước chạy test của dự án nếu cần.
