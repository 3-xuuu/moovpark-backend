# Kiểm toán phân quyền MoovPark — Vòng 2

**Ngày:** 20/09/2026
**Phạm vi:** PHẦN 1 — đủ 12 giả thuyết H1–H12 trong `ROLE-MAP-REVIEW-va-PROMPT-AUDIT.md`
(làm theo 3 đợt: H1/H2/H3/H5 → H4/H6/H7/H8 → H9/H10 → H11/H12), PHẦN 2 (SoD, quy tắc tự phủ định, leo thang, đường vòng), PHẦN 3 (kiến trúc) và PHẦN 4 (đề xuất nâng cấp + phương án một nguồn sự thật). Đủ 4 phần.
Thứ tự mục trong file theo thứ tự thực hiện, không theo số.
**Cách làm:** đọc trực tiếp mã nguồn `moovpark-backend` và `moovpark-web`. Mọi khẳng định
kèm `file:line` (đường dẫn tính từ `moovpark-backend/src/main/java/com/moovpark/moovparkbackend/`
trừ khi ghi khác). Chỗ nào code không đủ căn cứ ghi "⚠️ Chưa xác định được".

**Ký hiệu mức độ:** 🔴 lỗ hổng bảo mật · 🟠 xung đột nghiệp vụ · 🟡 nợ kỹ thuật

**Đã kiểm chứng bằng test chạy thật (20/09/2026):** H1a, H5, H11-R1, H11-R2, H12 FO-2, H12 FO-3 —
6/6 xác nhận là thật, không có dương tính giả. Xem `docs/ROLE-AUDIT-VERIFY.md`.

---

## H1. Lễ tân làm trọn chuỗi: chọn gói → xác nhận tiền → duyệt đơn → cấp thẻ

**Kết luận: ĐÚNG — và thực tế còn rộng hơn giả thuyết.** 🟠 (một điểm 🔴 kèm theo)

### Thứ tự thật của luồng trong code

Giả thuyết viết "xác nhận tiền → duyệt đơn". Code đi ngược lại, nhưng kết luận không đổi:

| Bước | API | Trạng thái đơn | Ai chặn |
|---|---|---|---|
| 1. Tạo đơn | `POST /api/partner/registrations` | → `PENDING` | `PartnerRegistrationController.java:85-91` — **không** có `assertCanSettlePayments`, lễ tân tạo được |
| 2. Duyệt đơn | `PATCH /{id}/approve` | `PENDING → PAID` | `:103-110` — chỉ chặn SALES |
| 3. Chọn gói học phí | `POST /{id}/tuition-charge` | sinh khoản thu | `:163-172` — chỉ chặn SALES |
| 4. Xác nhận đã nhận tiền | `POST /confirm-invoice` | `PAID → CONFIRMED` | `:139-150` — chặn SALES + `finance_settings` |
| 5. Cấp thẻ MoovPass | (tự động trong bước 4) | — | `RegistrationServiceImpl.java:883` gọi `issueBundledForRegistration` ngay trong cùng transaction |

Nghĩa là lễ tân không cần "bấm cấp thẻ" — thẻ tự sinh khi bấm "đã nhận tiền". Bốn bước
1→4 đều do **một tài khoản lễ tân** làm được, không ai phải ký thứ hai.

### Có chốt kiểm soát nào không?

Có ba thứ tồn tại, nhưng không thứ nào là "chữ ký thứ hai":

1. **Tách vai chỉ áp cho SALES.** `PartnerRegistrationController.java:187-192` —
   `assertCanSettlePayments` chỉ ném lỗi khi `isSales()`. Chú thích tại `:183-185` nói rõ
   ý định: *"Chủ trường + các role khác (ACCOUNTANT / RECEPTION / ACADEMIC) không bị chặn"*.
   Người viết code đã cố ý chỉ bịt lỗ "người tạo deal tự thu tiền deal đó", nhưng lễ tân
   cũng tạo được đơn (bước 1) nên lỗ đó với lễ tân **vẫn mở**.

2. **`finance_settings` chỉ là công tắc bật/tắt, không phải duyệt hai người.**
   `FinanceSettings.java:21,24` — mặc định `[RECEPTION, ACCOUNTANT]` đều được bấm "đã nhận tiền".
   `FinanceSettingsServiceImpl.java:68-73` — chủ trường luôn qua, nhân viên chỉ cần vai trò
   nằm trong danh sách. Chủ trung tâm có thể **tắt** lễ tân (`updateConfirmRoles`, `:48-64`),
   nhưng bật thì lễ tân làm một mình.

3. **Nhật ký thao tác có, nhưng không ghi số tiền.** `security/AuditLogFilter.java:41-43,86-90`
   ghi mọi POST/PUT/PATCH/DELETE có JWT: ai, vai trò, đường dẫn, mã trả về, IP.
   **Không ghi body** → biết lễ tân đã gọi `confirm-invoice`, không biết ghi bao nhiêu tiền.
   Số tiền nằm ở `invoices.amount` + `invoices.confirmed_by`
   (`RegistrationServiceImpl.java:912`) — kế toán muốn đối chiếu phải tra bảng hoá đơn,
   không tra được từ nhật ký.

### Ba chỗ khiến chuỗi này nguy hiểm hơn giả thuyết

**(a) 🔴 Trạng thái đơn do người gọi tự gửi lên.**
`dto/request/RegistrationRequest.java:11` có trường `status`, và
`RegistrationServiceImpl.java:231` ghi thẳng:
```java
.status(req.status() != null ? req.status() : RegistrationStatus.PENDING)
```
Hệ quả: gọi `POST /api/partner/registrations` với `"status": "PAID"` là đơn nhảy thẳng
qua bước duyệt. Gửi `"status": "CONFIRMED"` thì đơn "đã đóng tiền" mà không có hoá đơn,
không ghi sổ, không ghi danh vào lớp. **SALES cũng gọi được API này** (controller cho phép
SALES ở `:35`, `saveRequest` không có guard) — nên "SALES không được duyệt đơn" ở `:187-192`
bị đi vòng bằng chính API tạo đơn. Giao diện web có thể không lộ trường này, nhưng chốt
ở backend không có.

**(b) 🟠 Số tiền là con số lễ tân gõ tay.**
`confirmInvoice` lấy `req.amount()` (`RegistrationServiceImpl.java:445`) và ghi thẳng vào
hoá đơn. Không so với bảng giá, không so với `TuitionCharge` (nếu có). Với tiền mặt
(`CASH`), biên lai không bắt buộc (`:430-437` chỉ bắt buộc chứng từ khi `BANK_TRANSFER`).
Lễ tân thu 5 triệu, ghi 3 triệu, không cần đính kèm gì.

**(c) 🟠 Xoá đơn không cần trạng thái.**
`RegistrationServiceImpl.java:240-246` — `deleteRequest` xoá cứng mọi đơn thuộc phạm vi,
không kiểm tra `PENDING/PAID/CONFIRMED`. Bảng `tuition_charges` có khoá ngoại tới đơn
(`V20260905_08__tuition_plans.sql:83`) nên xoá đơn đã có khoản thu sẽ lỗi DB; nhưng đơn
`PAID` chưa sinh khoản thu, hoặc `CONFIRMED` theo luồng cũ không có `tuition_charge`,
thì ⚠️ chưa xác định được có xoá trót lọt không (phụ thuộc FK của bảng `invoices`,
chưa dò hết).

### Ai lợi dụng được, bằng cách nào, hậu quả

- **Ai:** một tài khoản `RECEPTION` bất kỳ (mặc định được bật trong `finance_settings`).
- **Cách:** tạo đơn cho một học viên → tự duyệt → bấm "đã nhận tiền" với `CASH`, số tiền
  tuỳ ý, không cần biên lai → thẻ MoovPass tự phát hành. Hoặc thu tiền thật nhưng ghi
  thấp hơn. Hoặc ghi 0 đồng cho người quen.
- **Hậu quả:** thất thoát tiền mặt; học viên vào lớp và có thẻ mà sổ doanh thu không khớp.
  Kế toán chỉ phát hiện được nếu chủ động đối chiếu `invoices` với số học viên thực tế
  trong lớp — không có báo cáo nào làm việc này sẵn (⚠️ chưa quét hết module báo cáo).

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | Bỏ trường `status` khỏi `RegistrationRequest` DTO, hoặc ép cứng `PENDING` trong `saveRequest` | `dto/request/RegistrationRequest.java:11`, `RegistrationServiceImpl.java:231` |
| P1 | Ghi `approved_by` vào đơn khi `approve()` (hiện `approve(Integer requestId, Integer partnerId)` không nhận user — `RegistrationServiceImpl.java:317`) và chặn `confirmInvoice` nếu `confirmed_by == approved_by == created_by` khi `finance_settings` bật chế độ "hai người" | `RegistrationServiceImpl.java:317-323,404` |
| P1 | Khi đơn có `TuitionCharge` DUE, `confirmInvoice` phải lấy `amount` từ charge, không nhận từ request | `RegistrationServiceImpl.java:413-415,445` |
| P1 | `AuditLogFilter` ghi thêm body (hoặc ít nhất `amount`) cho các route tài chính | `security/AuditLogFilter.java:86-90` |
| P2 | Thêm báo cáo đối chiếu "học viên trong lớp × hoá đơn × người xác nhận" cho `ACCOUNTANT` | (mới) |

Đoạn code mẫu cho P0:
```java
// RegistrationServiceImpl.saveRequest — không tin trạng thái từ client
.status(RegistrationStatus.PENDING)
```
và xoá `RegistrationStatus status` khỏi record `RegistrationRequest`.

---

## H2. Lễ tân vừa nạp buổi vào thẻ, vừa quét trừ buổi tại cổng

**Kết luận: ĐÚNG. Có log cho phần "quét", KHÔNG có log cho phần "nạp miễn phí".** 🟠

### Lễ tân có đủ cả hai quyền — xác nhận ở backend

| Việc | Route | Ai được | Dẫn chứng |
|---|---|---|---|
| Cấp thẻ mới | `POST /api/partner/moovpass-keys/generate` | CENTER, COMPLEX, PARTNER, **RECEPTION** | `security/SecurityConfig.java:265-266` + `Endpoints.java:412-419` (`MOOVPASS_ADMIN_ROUTES`) |
| Nạp thêm buổi | `POST /api/partner/moovpass-keys/{id}/top-up` | như trên | `controllers/MoovPassKeyController.java:97-110` |
| Quét trừ buổi | `POST /api/auth/checkin` | **RECEPTION**, GATE_SCANNER | `controllers/AuthController.java:248-250` |

Lễ tân quét được bằng **hai kênh**: (1) web quản trị có route `/admin/scan`
(`moovpark-web/src/libs/role-routes.ts:605`) — mục menu bị comment
(`role-config.ts:686`) nhưng gõ URL vẫn vào, trang gọi `/auth/checkin`
(`moovpark-web/src/services/moovpass.service.ts:38`); (2) app quét cổng `moovpark-staff-web`
— đăng nhập qua `/api/auth/app/login` với `clientType: 'Staff'`, và
`AuthServiceImpl.processStaffAppLogin` (`services/impl/AuthServiceImpl.java:119-135`)
chỉ kiểm tra `staff.isActive`, **không giới hạn vai trò** → lễ tân đăng nhập app quét được.

### Log và đối chiếu — phần nào có, phần nào không

**Có:**
- Mỗi lần quét ghi một dòng `moov_pass_scan_logs` kèm `staff_id`
  (`models/MoovPassScanLog.java:36-37`). Bảng thống kê quét có `staffList` — số lượt quét
  theo từng nhân viên (`dto/response/MoovPassResponses.java:103-110`).
- Nạp buổi **có thu tiền** (`amount > 0`): qua guard `finance_settings`
  (`MoovPassKeyController.java:103-105`), ghi sổ doanh thu + tạo hoá đơn có `confirmed_by`
  (`services/impl/MoovPassKeyServiceImpl.java:458-460`).
- Nạp buổi theo **yêu cầu của phụ huynh** (`/moovpass-topup-requests/{id}/approve`): ghi
  `approved_by`, giảm giá và lý do (`services/impl/MoovPassTopUpServiceImpl.java:291-300`);
  buổi chỉ được cộng **sau khi** phụ huynh trả tiền (`:393-395,415`). Luồng này sạch.

**Không có:**
- **Nạp buổi miễn phí** (`amount` null hoặc 0) đi thẳng, không qua `finance_settings`
  (`MoovPassKeyController.java:102-105` — guard chỉ chạy khi `amount > 0`). Trong service,
  nhánh không thu tiền chỉ làm đúng một việc: `key.addSessions(...)` rồi `save`
  (`MoovPassKeyServiceImpl.java:452-453`). Không ghi sổ, không hoá đơn, không bảng lịch sử.
  Toàn bộ dấu vết là một dòng `log.info` ở `:463-465` (log ứng dụng, không phải DB).
- `AuditLogFilter` ghi được `POST /api/partner/moovpass-keys/123/top-up` do ai gọi
  (`security/AuditLogFilter.java:86-90`) nhưng **không ghi body** → không biết nạp bao
  nhiêu buổi.
- `MoovPassKey.addSessions` (`models/MoovPassKey.java:204-213`) chỉ cộng vào
  `totalSessions` và `remainingSessions`. Không có bảng `moov_pass_topup_logs` — đã dò
  toàn bộ migration: chỉ có `moov_pass_topup_requests` (luồng phụ huynh xin nạp,
  `V20260907_02`), không có bảng ghi lịch sử nạp phía nhân viên.
- Không có báo cáo "buổi nạp vs buổi tiêu theo nhân viên". Thống kê hiện có
  (`/api/partner/moovpass-keys/stats`, `/api/moovpass/scan-dashboard`) chỉ đếm thẻ và lượt quét.

**Đường thứ hai để "cộng buổi khống":** khi xác nhận tiền đơn đăng ký, lễ tân gửi
`sessions` tuỳ ý (`dto/request/ConfirmInvoiceRequest.java:24` — chỉ `@Positive`, không có trần).
Thẻ được phát hành với đúng số buổi đó (`MoovPassKeyServiceImpl.issueBundledForRegistration`,
`sessionsOverride` ưu tiên hơn số buổi của lớp). Lớp 20 buổi, gõ 200 — không ai chặn.

### Ai lợi dụng được, bằng cách nào, hậu quả

- **Ai:** một tài khoản `RECEPTION` (hoặc chủ trung tâm — nhưng chủ tự hại mình thì không tính).
- **Cách:** (1) mở thẻ của người quen → `top-up` với `additionalSessions: 50`, không gửi
  `amount` → 50 buổi miễn phí, không hoá đơn; (2) hoặc lúc `confirm-invoice` gõ `sessions`
  lớn hơn số buổi đã thu tiền. Sau đó chính lễ tân (hoặc bất kỳ ai) quét thẻ tại cổng —
  lượt quét có log nhưng lượt nạp thì không, nên đối chiếu không ra.
- **Hậu quả:** mất doanh thu theo buổi. Nếu trung tâm bán MoovPass lẻ (Entry/Session Pass
  cho khách vãng lai, `passCategory 1/2`), đây là kênh rò tiền trực tiếp. Muốn phát hiện
  phải so `moov_pass_keys.total_sessions` với tổng `invoices` + `revenue_ledger` của thẻ đó
  bằng tay trong DB.

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | Tạo bảng `moov_pass_session_adjustments` (key_id, delta, amount, reason, staff_user_id, created_at). `addSessions` chỉ được gọi từ một chỗ ghi bảng này. Áp cho cả top-up tay, top-up phụ huynh, và `sessionsOverride` lúc confirm | `MoovPassKeyServiceImpl.java:452`, `MoovPassTopUpServiceImpl.java:415,497`, migration mới |
| P0 | Nạp miễn phí phải bắt buộc `reason` và cũng qua `assertCanConfirmPayments` — hoặc tách quyền riêng chỉ chủ trung tâm mới được nạp 0 đồng | `MoovPassKeyController.java:102-105` |
| P1 | `sessions` trong `ConfirmInvoiceRequest` không được vượt số buổi của lớp (hoặc của `TuitionPlan` đã chọn) | `RegistrationServiceImpl.java:445`, `MoovPassKeyServiceImpl.issueBundledForRegistration` |
| P1 | Bỏ `RECEPTION` khỏi `@PreAuthorize` của `/api/auth/checkin` nếu nghiệp vụ chấp nhận; nếu không, thêm báo cáo "nạp vs quét theo nhân viên" cho `ACCOUNTANT` dựa trên bảng mới ở P0 | `AuthController.java:250` |
| P2 | Chặn vai trò ≠ `GATE_SCANNER` đăng nhập app quét cổng, hoặc ghi rõ đây là chủ đích | `AuthServiceImpl.java:119-135` |

Đoạn code mẫu cho P0 (controller):
```java
@PostMapping("/{id}/top-up")
public ResponseEntity<Void> topUpSessions(...) {
    boolean paid = request.amount() != null && request.amount().signum() > 0;
    // Nạp 0 đồng cũng là một quyết định tài chính — không được đi cửa sau.
    financeSettingsService.assertCanConfirmPayments(user);
    if (!paid && (request.note() == null || request.note().isBlank())) {
        throw new BusinessException("Nạp buổi miễn phí phải ghi lý do.");
    }
    keyService.topUpSessions(id, request, getPartnerId(user), user.getId());
    return ResponseEntity.noContent().build();
}
```

---

## H3. 9/11 uỷ quyền chỉ ràng buộc chủ chi nhánh, không ràng buộc nhân viên chi nhánh

**Kết luận: SAI về con số — nhưng ĐÚNG về bản chất ở 2 quyền, và 1 trong 2 quyền đó rò
nặng hơn giả thuyết.** 🔴 (MANAGE_NOTIFICATIONS) · 🟠 (MANAGE_STUDENTS, MANAGE_REPORTS)

`ROLE-MAP.md` (D6, E4) và chú thích trong `moovpark-web/src/libs/role-routes.ts:326-345`
đều nói "chỉ `MANAGE_MOOVPASS` và `MANAGE_BANK_ACCOUNTS` ràng buộc nhân viên chi nhánh".
Đọc code backend cho kết quả khác: **8/11 quyền ràng buộc cả nhân viên**, 1 quyền không
liên quan tới nhân viên, **2 quyền nhân viên đi vòng được**.

### Cơ chế: guard không nhìn vai trò, chỉ nhìn `partnerId`

`services/DelegationGuard.java:43-58` — `assertDelegated(callerPartnerId, cap)` chỉ hỏi
"node này đã được uỷ quyền chưa". Nó **không biết** người gọi là chủ hay nhân viên.
Nên câu trả lời "có ràng buộc nhân viên không" phụ thuộc hoàn toàn vào **mỗi controller
lấy `partnerId` từ đâu**:

| Cách lấy `partnerId` | Nhân viên chi nhánh ra node nào | Guard áp lên nhân viên? |
|---|---|---|
| `partnerService.findByUserId(user)` — `services/impl/PartnerServiceImpl.java:349-364` | Không có Partner row → dò `Staff.partnerId` → **chi nhánh** | ✅ Có |
| `callerContextService.resolve(user)` — `services/CallerContextService.java:30-56` | `staff.getPartnerId()` → **chi nhánh** | ✅ Có |
| `TemplateScopeResolver.resolve(user)` — `services/TemplateScopeResolver.java:81-89` | staff ở zone → `branchId = zone` | ✅ Có |
| `partnerRepository.findByUserId(user)` **trực tiếp** | Không có Partner row → `null` | ❌ **Không** |
| `user.getRoles().contains(PARTNER)` | nhân viên không có role PARTNER → `false` | ❌ **Không** (cố ý) |

### Bảng 11 quyền — soi từng cái

| Quyền | Chặn ĐỌC? | Chặn GHI? | Ràng buộc nhân viên chi nhánh? | Dẫn chứng |
|---|:--:|:--:|:--:|---|
| `MANAGE_STAFF` | ✅ | ✅ | ✅ HR chi nhánh bị chặn | `StaffServiceImpl.java:52,129,180,189-191,199-200` — cả `findByPartnerId` (đọc) cũng guard; `partnerId` từ path + `requireInScope` (`PartnerController.java:386-391`) nên HR chi nhánh chỉ truyền được id chi nhánh mình |
| `MANAGE_MOOVPASS` | ✅ | ✅ | ✅ | `MoovPassKeyServiceImpl.java:71,81` (list/search) `:198,410` (ghi); `partnerId` từ `findByUserId` |
| `MANAGE_BANK_ACCOUNTS` | ✅ | ✅ | ✅ Kế toán chi nhánh bị chặn | `BankAccountServiceImpl.java:51` (list) `:96,113,182`; `BankAccountController.java:100-102` dùng `findByUserId` |
| `MANAGE_RECRUITMENT` | ✅ | ✅ | ✅ HR chi nhánh bị chặn | `JobPostServiceImpl.java:70,112,155,176,184-185,208` — `listJobPosts` cũng guard; `JobApplicationServiceImpl.java:444`, `JobInterviewServiceImpl.java:168`; controller dùng `findByUserId` (`JobPostController.java:69-70`) |
| `MANAGE_CERTIFICATES` | ❌ | ✅ | ✅ Học vụ chi nhánh bị chặn ghi | `CertificateServiceImpl.java:120,156,226` (`if branchId != null`); `pageCertificateStudents` `:76` không guard; `branchId` từ `TemplateScopeResolver` (`CertificateController.java:60-61`) |
| `MANAGE_CERTIFICATE_TEMPLATES` | ❌ | ✅ | ✅ | `CertificateTemplateServiceImpl.java:56,70,79`; controller dùng `scopeResolver` (`CertificateTemplateController.java:47-68`) |
| `MANAGE_REPORTS` | ❌ | ⚠️ chỉ **mẫu** báo cáo | ✅ với mẫu · ❌ với báo cáo | `ReportTemplateServiceImpl.java:103,118,128,154,167` guard mẫu. **`ReportController.java:161-204`** (tạo/sửa/duyệt/xoá báo cáo học viên) **không gọi `assertDelegated` ở đâu cả** — đã grep toàn bộ, `MANAGE_REPORTS` chỉ xuất hiện trong `ReportTemplateServiceImpl`. Chủ chi nhánh chưa được uỷ quyền vẫn tạo và duyệt báo cáo qua API; web chỉ ẩn `/admin/reports` (`role-routes.ts:285`) |
| `MANAGE_STUDENTS` | ❌ | ✅ chỉ chủ | ❌ **Nhân viên đi vòng — cố ý** | `StudentController.java:232-238`: `requiresBranchDelegation = user.getRoles().contains(PARTNER)`, chú thích `:234-236` nói thẳng nhân viên "must not be rejected by the owner's delegated-capability switch". `StudentServiceImpl.java:58-63`, `StudentImportServiceImpl.java:535-538` cùng logic. `LeadServiceImpl.java:676` dùng `ctx.isBranchOwner()` — cùng ý |
| `MANAGE_PAYMENT_PROVIDER` | ❌ (GET không guard) | ✅ | — không áp dụng | `TuitionPaymentProviderController.java:69-121` — mọi POST/DELETE có `@PreAuthorize CENTER/COMPLEX/PARTNER`, nhân viên không vào được từ đầu |
| `PREPARE_BRANCH_PAYROLL` | — | ✅ | ✅ Kế toán chi nhánh bị chặn | `PayrollServiceImpl.java:207-215` — cho phép chủ chi nhánh **hoặc** kế toán chi nhánh, rồi `assertDelegated(ctx.partnerId(), ...)` |
| `MANAGE_NOTIFICATIONS` | — | ✅ chỉ chủ | ❌ **Nhân viên đi vòng — và rộng hơn** | xem mục riêng dưới |

**Đếm lại:** ràng buộc nhân viên = 8 (STAFF, MOOVPASS, BANK, RECRUITMENT, CERTIFICATES,
CERT_TEMPLATES, REPORTS-mẫu, PAYROLL). Không áp dụng = 1 (PAYMENT_PROVIDER). Nhân viên đi
vòng = 2 (STUDENTS, NOTIFICATIONS). Ngoài ra REPORTS chỉ chặn nửa đối tượng.

### Phát hiện nặng nhất: `MANAGE_NOTIFICATIONS` — học vụ chi nhánh phát thông báo toàn trung tâm 🔴

`controllers/NotificationController.java:130-148` cho phép `ACADEMIC` gọi
`POST /api/notifications/send`. Hai hàm resolve cho nhân viên:

- `resolveBranchId(user)` (`:113-119`) dùng `partnerRepository.findByUserId` **trực tiếp**
  → nhân viên không có Partner row → trả `null`.
- `resolveRootTenantId(user, fallback)` (`:72-102`) lần lượt thử Partner → Teacher → Parent,
  nhân viên không khớp cái nào → **trả `fallback` = `partnerId` do client gửi lên** (`:102`).

Hệ quả cho học vụ **của chi nhánh**:
1. `branchId == null` → bỏ qua `assertDelegated(MANAGE_NOTIFICATIONS)` **và** bỏ qua
   `assertClassInZone` (`:144-147`) — hai chốt được viết riêng cho chi nhánh đều không chạy.
2. `classId` có thể để trống → gửi broadcast toàn tenant (chính điều chú thích `:126-129`
   nói phải tránh: "tránh tràn notif sang teacher/parent ngoài zone").
3. `rootTenantId` lấy từ tham số — ⚠️ chưa xác định được `NotificationServiceImpl.send`
   có kiểm `partnerId` thuộc tenant của người gọi không (chỉ thấy `quotaValidator`
   dùng nó). Nếu không kiểm, đây trùng nhóm H11/F3 (scope từ client).

So sánh: chủ chi nhánh cùng chi nhánh đó, chưa được uỷ quyền → 403 và bắt buộc chọn lớp
thuộc chi nhánh. Nhân viên của chính chủ đó → gửi gì cũng được.

### `MANAGE_STUDENTS` — đi vòng có chủ đích, nhưng làm uỷ quyền vô nghĩa 🟠

Trung tâm mẹ tắt `MANAGE_STUDENTS` cho chi nhánh X. Chủ X mở `/admin/students` → 403.
Lễ tân của X → tạo, sửa, import Excel học viên bình thường (`StudentController.java:237`,
`StudentImportServiceImpl.java:536`). Đây đúng là điều giả thuyết N3 mô tả, và code ghi rõ
là chủ ý (`StudentAccessContext.java:6-9`). Vấn đề: công tắc uỷ quyền khi đó chỉ khoá
**một tài khoản** thay vì **một chi nhánh**. Chủ X muốn làm thì đăng nhập bằng tài khoản
lễ tân.

### Nhận xét chung

- Không có quy tắc thống nhất. Ba resolver cho ba kết quả khác nhau với cùng một nhân viên
  (`CallerContextService` → chi nhánh; `TemplateScopeResolver` → chi nhánh;
  `partnerRepository.findByUserId` → null). `NotificationController` tự viết resolver
  riêng thay vì dùng `CallerContextService` — và sai.
- Tài liệu frontend (`role-routes.ts:326-345`) đã kết luận sai từ việc chỉ đọc
  `StudentAccessContext`, rồi suy ra cho cả 11 quyền. Web hiện **ẩn thiếu** menu với nhân
  viên chi nhánh ở 6 quyền (STAFF, RECRUITMENT, CERTIFICATES, CERT_TEMPLATES, REPORTS, PAYROLL):
  họ thấy menu, bấm vào là 403 — cùng loại lỗi F1.

### Ai lợi dụng được, bằng cách nào, hậu quả

- **MANAGE_NOTIFICATIONS:** một tài khoản `ACADEMIC` gắn ở chi nhánh. Gọi
  `POST /api/notifications/send?partnerId=<root>` không kèm `classId` → đẩy push tới
  mọi giáo viên/phụ huynh của toàn trung tâm, kể cả chi nhánh khác. Hậu quả: spam, phát
  tán nội dung sai, mất uy tín thương hiệu chung; trung tâm mẹ không có cách tắt vì công
  tắc uỷ quyền không chạm tới người này.
- **MANAGE_STUDENTS:** chủ chi nhánh bị tắt quyền nhưng dùng tài khoản lễ tân để tiếp tục
  quản học viên. Hậu quả: quyết định "khoá chi nhánh này khỏi dữ liệu học viên" của trung
  tâm mẹ không có hiệu lực thật.

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | `NotificationController` bỏ hai resolver riêng, dùng `CallerContextService.resolve(user)`: `rootTenantId = ctx.rootId()`, `branchId = ctx.isRootNode() ? null : ctx.partnerId()`. Giữ nhánh Teacher/Parent cho các endpoint app | `controllers/NotificationController.java:72-119,141-148` |
| P0 | `ReportController` (tạo/sửa/duyệt/xoá báo cáo học viên) gọi `assertDelegated(branchId, MANAGE_REPORTS)` khi `branchId != null` | `controllers/ReportController.java:161-204` |
| P1 | Quyết định rõ cho `MANAGE_STUDENTS`: nếu uỷ quyền là "theo chi nhánh" thì đổi `requiresBranchDelegation = !ctx.isRootNode()` (áp cả nhân viên); nếu giữ như hiện tại thì ghi vào `DelegatedCapability.java` javadoc và vào ROLE-MAP rằng đây là ngoại lệ duy nhất | `StudentController.java:237`, `StudentImportServiceImpl.java:536`, `LeadServiceImpl.java:676` |
| P1 | Cấm dùng `partnerRepository.findByUserId` trực tiếp trong controller để suy phạm vi; mọi chỗ đi qua `CallerContextService`. Có thể chốt bằng ArchUnit test | toàn bộ `controllers/` |
| P1 | Sửa `STAFF_SCOPED_CAPABILITIES` ở web thành 8 quyền đúng với backend, hoặc tốt hơn: backend trả về `delegatedCaps` đã tính sẵn cho từng persona trong JWT | `moovpark-web/src/libs/role-routes.ts:342-345` |

Đoạn code mẫu cho P0 (`NotificationController.send`):
```java
CallerContext ctx = callerContextService.resolve(user);   // fail-closed: không có Staff/Partner → 404
Integer rootTenantId = ctx.rootId();
Integer branchId = ctx.isRootNode() ? null : ctx.partnerId();
if (branchId != null) {
    delegationGuard.assertDelegated(branchId, DelegatedCapability.MANAGE_NOTIFICATIONS);
    assertClassInZone(request.classId(), branchId);
}
return ResponseEntity.ok(notificationService.send(request, rootTenantId, branchId));
```

---

## H5. HR tạo tài khoản nhân viên — có bị giới hạn vai trò được gán không?

**Kết luận: ĐÚNG — HR không bị giới hạn gì. Tự tạo được ACCOUNTANT, HR khác, và
chiếm được tài khoản nhân viên có sẵn.** 🔴

### Ba đường HR đi tới quyền cao hơn

**Đường 1 — Tạo mới tài khoản với vai trò tuỳ ý.**

- Route: `POST /api/partners/{partnerId}/staff`, `@PreAuthorize CENTER/COMPLEX/PARTNER/HR`
  (`controllers/PartnerController.java:259-269`). Chốt duy nhất là `requireInScope`
  (`:386-391`) — chỉ kiểm `partnerId` thuộc cây của HR.
- DTO `CreateStaffRequest.role` là `StaffRole` bất kỳ (`dto/request/StaffRequests.java:27`),
  không có validation.
- `StaffServiceImpl.createStaff` (`:50-98`) chỉ kiểm: đã uỷ quyền `MANAGE_STAFF` chưa (`:52`),
  còn quota không (`:58`), có email + role khi category cần tài khoản (`:66-71`).
  **Không có dòng nào so vai trò của người gọi với vai trò được gán.**
- `mapToUserRole` (`:266-275`) ánh xạ 1:1 sang `UserRole`, gồm `ACCOUNTANT` và `HR`.
  `createUserAccount` (`:214-232`) sinh mật khẩu và **gửi về email do HR nhập**.

Web cũng không giới hạn: form tạo nhân viên liệt kê đủ 6 vai trò cho mọi người dùng
(`moovpark-web/src/app/admin/(dashboard)/staff/_components/staff-form-modal.tsx:92-99`).

**Đường 2 — Đổi vai trò tài khoản có sẵn (kể cả của chính mình).**

`updateStaff` (`StaffServiceImpl.java:128-176`) nhận `UpdateStaffRequest.role` và ghi
thẳng vào cả `staffs.role` lẫn `user_roles` (`:150-162`). Phạm vi chỉ kiểm bằng
`findOrThrow(staffId, partnerId)` (`:256`) — chính hồ sơ của HR cũng nằm trong phạm vi
đó. HR sửa một lễ tân thành ACCOUNTANT, hoặc tự đổi mình.

**Đường 3 — Chiếm tài khoản kế toán đang có, không cần tạo mới.** Đây là đường
nguy hiểm nhất vì không để lại tài khoản lạ:

1. `updateStaff` cho đổi email: `if (request.email() != null) user.setEmail(request.email())`
   (`:139`). Không xác minh email mới, không thông báo cho chủ tài khoản cũ.
2. `POST /api/auth/web/reset-password` (`controllers/AuthController.java:185`) tra
   `staffRepository.findByEmail(email)` — truy vấn qua `users.email`
   (`repositories/StaffRepository.java:84-90`) — rồi gửi link đặt lại mật khẩu về email đó
   (`services/impl/AuthServiceImpl.java:326-332`).
3. HR đổi email của kế toán sang hộp thư mình kiểm soát → bấm "quên mật khẩu" → nhận link
   → đặt mật khẩu mới → đăng nhập bằng tài khoản kế toán thật. Sau đó đổi email lại như cũ.
   Dấu vết còn lại: hai dòng `PUT /api/partners/{id}/staff/{staffId}` trong `audit_logs`
   (không có body nên không thấy đổi email gì) và một `POST /api/auth/web/reset-password`
   không có JWT nên **không được ghi log** (`security/AuditLogFilter.java:60-65`).

**Đường phụ — khoá người khác.** `toggleStatus` (`:179-186`) không giới hạn vai trò đích:
HR khoá được kế toán, khoá được HR khác. Không khoá được chủ trung tâm (chủ không có
Staff row).

**Đường tuyển dụng.** Hire ứng viên thành nhân viên cũng ra đủ 6 vai trò
(`services/impl/JobApplicationServiceImpl.java:593-612`, `staffRoleOverride` do người
duyệt chọn khi category không có role mặc định). Cùng hệ quả với Đường 1.

### Giới hạn duy nhất tìm thấy

HR **không** tạo được tài khoản chủ (`CENTER`, `COMPLEX`, `PARTNER`) — `StaffRole` chỉ có
6 giá trị nhân viên (`models/enums/StaffRole.java:8-15`), và tạo chi nhánh cần
`requireRootOwner` (`PartnerController.java:393-398`). Trần leo thang của HR là
**mọi quyền nhân viên cộng lại**, không tới quyền chủ.

### Ai lợi dụng được, bằng cách nào, hậu quả

- **Ai:** bất kỳ tài khoản `HR` nào; ở chi nhánh cần thêm `MANAGE_STAFF` đã bật.
- **Cách:** tạo `ACCOUNTANT` với email của mình (Đường 1) → có toàn bộ màn tài chính:
  khoản phải thu, xác nhận chuyển khoản tay, hoá đơn, tài khoản ngân hàng, bảng lương
  toàn trung tâm nếu ở root (theo C2 của ROLE-MAP). Kết hợp với H1: tài khoản ACCOUNTANT
  mặc định nằm trong `finance_settings.confirmRoles` → bấm "đã nhận tiền" được luôn.
  Hoặc tạo `RECEPTION` để tự cấp thẻ MoovPass (H2). Hoặc Đường 3 để hành động dưới tên
  kế toán thật.
- **Hậu quả:** tiền — ghi nhận/xoá khoản thu, sửa số tài khoản ngân hàng nhận tiền
  (nếu là root, không cần duyệt); dữ liệu — đọc toàn bộ hoá đơn, lương; truy vết — hành
  vi gán cho người khác. Cả chuỗi này nằm trong tay một vai trò mà `role-config.ts:809-812`
  mô tả là "phạm vi hẹp có chủ đích".

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | Thêm bảng "ai được gán vai trò nào": chủ trung tâm → 6 vai trò; HR → chỉ `RECEPTION, ACADEMIC, SALES, GATE_SCANNER` (không `ACCOUNTANT`, không `HR`). Áp ở `createStaff`, `updateStaff` (khi `role != null`), và hire ứng viên | `StaffServiceImpl.java:50,128`, `JobApplicationServiceImpl.java:593` |
| P0 | `updateStaff` cấm sửa **chính mình** (role, email, isActive) và cấm HR sửa hồ sơ có vai trò ngoài danh sách được gán | `StaffServiceImpl.java:128-176,179-186` |
| P0 | Đổi email tài khoản phải xác minh qua email **cũ** (hoặc chỉ chủ trung tâm được đổi), và gửi thông báo về email cũ | `StaffServiceImpl.java:139` |
| P1 | `AuditLogFilter` ghi cả request không JWT cho nhóm `/api/auth/*reset-password*` (email đích + IP) | `security/AuditLogFilter.java:60-65` |
| P1 | Thông báo cho chủ trung tâm mỗi khi có tài khoản `ACCOUNTANT`/`HR` mới hoặc đổi vai trò | `StaffServiceImpl.java` (event sau commit) |

Đoạn code mẫu cho P0 (đặt trong `StaffServiceImpl`, gọi ở cả `createStaff` lẫn `updateStaff`):
```java
/** Vai trò mà mỗi persona được phép gán. Chủ trường: tất cả. HR: chỉ nhân viên vận hành. */
private static final Set<StaffRole> HR_ASSIGNABLE =
        Set.of(StaffRole.RECEPTION, StaffRole.ACADEMIC, StaffRole.SALES, StaffRole.GATE_SCANNER);

private void assertCanAssignRole(User caller, Staff target, StaffRole newRole) {
    CallerContext ctx = callerContextService.resolve(caller);
    if (ctx.isOwner()) return;
    if (ctx.staffId() != null && target != null && ctx.staffId().equals(target.getId())) {
        throw new ForbiddenException("Không thể tự sửa hồ sơ của chính mình.");
    }
    if (ctx.role() == StaffRole.HR
            && (!HR_ASSIGNABLE.contains(newRole)
                || (target != null && target.getRole() != null && !HR_ASSIGNABLE.contains(target.getRole())))) {
        throw new ForbiddenException("HR không được gán hoặc sửa vai trò " + newRole + ".");
    }
}
```
Controller phải truyền `User caller` xuống service (hiện `createStaff(request, partnerId)`
chỉ nhận `partnerId` — `PartnerController.java:269`).

---


## H4. Chi nhánh tự sửa bảng giá không cần duyệt, nhưng đổi số tài khoản phải trung tâm mẹ duyệt

**Kết luận: ĐÚNG. Và bảng giá không phải chỗ hở lớn nhất — giảm giá từng đơn mới là.** 🟠

### Ba thứ "chạm tới tiền" của chi nhánh, ba mức kiểm soát khác nhau

| Việc | Cần uỷ quyền? | Cần trung tâm mẹ duyệt? | Ai ở chi nhánh làm được | Dẫn chứng |
|---|:--:|:--:|---|---|
| Sửa bảng giá học phí (tạo/sửa/đóng gói, gắn gói vào lớp kèm `priceOverride`) | ❌ | ❌ | Chủ chi nhánh | `controllers/TuitionPlanController.java:81-127` — chỉ có `assertCanManagePricing` (`:135-142`) chặn RECEPTION/SALES; `services/impl/TuitionPlanServiceImpl.java:72-119` không gọi `DelegationGuard`, không có trạng thái chờ duyệt; `ZoneScopeResolver.resolve` (`:56-59`) chủ chi nhánh tự ghi vào zone mình |
| Kết nối cổng thanh toán online (tiền online về đâu) | ✅ `MANAGE_PAYMENT_PROVIDER` | ❌ | Chủ chi nhánh | `controllers/TuitionPaymentProviderController.java:69-76` — có `assertDelegated`, ghi thẳng, không pending |
| Đổi số tài khoản ngân hàng (tiền chuyển khoản về đâu) | ✅ `MANAGE_BANK_ACCOUNTS` | ✅ | Chủ chi nhánh + kế toán chi nhánh, rồi chờ | `services/impl/BankAccountServiceImpl.java:113-116` — `requiresApproval = partner.getParentId() != null`, ghi vào `pendingBankAccounts`; root duyệt ở `controllers/BankAccountController.java:78-95` |

Nhận xét về tính nhất quán:

- **Cổng thanh toán online và số tài khoản ngân hàng là cùng một loại rủi ro** ("tiền của
  phụ huynh chảy về tài khoản nào"). Một cái phải duyệt, một cái không. Chi nhánh muốn đổi
  nơi nhận tiền chỉ cần đổi cổng online thay vì đổi STK.
- **Bảng giá** không có cả hai lớp. Chi nhánh tạo gói mới giá bất kỳ (`validatePositive`
  chỉ bắt `> 0`, `TuitionPlanServiceImpl.java:219-223`), hoặc ghi đè giá cho từng lớp
  (`attachToClass` với `priceOverride`, `:160`) mà không có trần/sàn, không có biên độ so
  với gói của trung tâm mẹ. Lịch sử phiên bản có (`effectiveFrom/effectiveTo`) nên truy vết
  được, nhưng chỉ sau khi đã áp dụng.

### Chỗ hở lớn hơn: giảm giá 100% từng đơn, không cần sửa bảng giá

`POST /api/partner/registrations/{id}/tuition-charge` nhận `discountAmount` và
`discountReason` (`dto/request/GenerateTuitionChargeRequest.java:20-24`). Trong service
(`services/impl/TuitionChargeServiceImpl.java:118-123`):
```java
BigDecimal total = baseAmount.subtract(discount);
if (total.signum() < 0) total = BigDecimal.ZERO; // giảm giá không được vượt quá giá gốc
```
Nghĩa là giảm **tới 0 đồng** là hợp lệ, `discountReason` không bắt buộc. Endpoint này
mở cho `RECEPTION` (chỉ chặn SALES — `PartnerRegistrationController.java:168`). Luồng nạp
buổi MoovPass cũng cho giảm tới đúng giá gốc (`MoovPassTopUpServiceImpl.java:284-289`).

Vậy `assertCanManagePricing` chặn lễ tân sửa bảng giá là đúng ý, nhưng lễ tân vẫn quyết
được giá thực thu của **từng đơn** — từ 100% xuống 0%. Bảng giá thành giá tham khảo.

### Ai lợi dụng được, bằng cách nào, hậu quả

- **Chủ chi nhánh:** hạ giá gói của chi nhánh mình để hút học viên từ chi nhánh anh em,
  hoặc bán phá giá so với chính sách chuỗi. Trung tâm mẹ chỉ biết sau khi xem doanh thu.
- **Lễ tân (mọi cấp):** sinh khoản thu với `discountAmount = baseAmount` cho người quen,
  không cần lý do. Kết hợp H1 (tự xác nhận tiền) thành chuỗi hoàn chỉnh không ai đối chiếu.
- **Hậu quả:** doanh thu thực thấp hơn bảng giá mà không có cảnh báo; không phân biệt được
  "giảm giá đúng chính sách" với "giảm giá tuỳ tiện" vì không có trần và không bắt buộc lý do.

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | Trần giảm giá theo cấu hình root (`finance_settings.maxDiscountPercent`, mặc định ví dụ 20%); vượt trần → chỉ chủ trường được duyệt. `discountReason` bắt buộc khi `discount > 0` | `TuitionChargeServiceImpl.java:118-123`, `MoovPassTopUpServiceImpl.java:284-289`, `models/FinanceSettings.java` |
| P1 | Chi nhánh sửa giá phải nằm trong biên độ so với gói cùng tên của root (ví dụ ±10%), hoặc đi qua trạng thái `PENDING_APPROVAL` giống bank account | `TuitionPlanServiceImpl.java:72-119` |
| P1 | Đưa `MANAGE_PAYMENT_PROVIDER` vào cùng luồng duyệt với `MANAGE_BANK_ACCOUNTS` (hoặc ngược lại, bỏ duyệt STK nếu chuỗi thấy quá nặng — nhưng phải cùng một mức) | `TuitionPaymentProviderController.java:69-121`, `BankAccountServiceImpl.java:113-116` |
| P2 | Báo cáo "giá bán thực / giá niêm yết" theo chi nhánh và theo người thao tác | (mới) |

Đoạn code mẫu cho P0 (`TuitionChargeServiceImpl.generateForRegistration`):
```java
BigDecimal discount = discountAmount == null || discountAmount.signum() <= 0 ? BigDecimal.ZERO : discountAmount;
if (discount.signum() > 0) {
    if (discountReason == null || discountReason.isBlank()) {
        throw new BusinessException("Giảm giá phải ghi lý do.");
    }
    BigDecimal cap = baseAmount.multiply(financeSettingsService.getForTree(partnerId).maxDiscountRatio());
    if (discount.compareTo(cap) > 0 && !callerContextService.resolve(caller).isOwner()) {
        throw new ForbiddenException("Giảm giá vượt trần — cần chủ trường thực hiện.");
    }
}
```

---

## H6. ACADEMIC và HR cùng thêm/sửa/khoá giáo viên — khoá giáo viên đang có lịch thì sao?

**Kết luận: ĐÚNG. Hai vai trò có quyền y hệt nhau. Khoá giáo viên đang có lịch:
lịch giữ nguyên, giáo viên mất đăng nhập, không ai được báo.** 🟡 (nợ nghiệp vụ) + 🟠 (một điểm)

### Hai vai trò, một bộ quyền, không có "chủ sở hữu"

`controllers/TeacherManagementController.java` — mọi thao tác ghi đều
`@PreAuthorize("hasAnyRole('CENTER','COMPLEX','ACADEMIC','HR')")`:

| Thao tác | Dòng |
|---|---|
| Tạo giáo viên (kèm tài khoản đăng nhập) | `:76-77` |
| Sửa hồ sơ, thêm chứng chỉ | `:89-90` |
| Xoá chứng chỉ | `:103-104` |
| **Khoá / mở khoá** (`PATCH /{id}/status`) | `:114-115` |
| Ẩn/hiện trên web công khai | `:125-126` |
| Mời giáo viên, duyệt/từ chối đơn ứng tuyển giáo viên | `:143-144,160-161,170-171` |

Không có cột "ai tạo", "ai khoá", không có ràng buộc "HR chỉ hồ sơ nhân sự, ACADEMIC chỉ
chuyên môn". Phân công giáo viên vào chi nhánh lại là chuyện khác: route
`/api/partner/teacher-assignments` chỉ cho `PARTNER` + `ACADEMIC`
(`security/Endpoints.java:332-334`, `SecurityConfig.java:233`) — HR không phân công được
nhưng khoá được người đã phân công.

### Khoá giáo viên đang có lịch — hệ thống làm gì

`services/impl/TeacherManagementServiceImpl.java` — `toggleStatus` (`:157-168`):
```java
var teacher = findOwnedTeacher(teacherId, partnerId);
teacher.setActive(active);
syncUserActiveStatus(teacher.getUserId(), active);   // :579-585 → users.is_active = false
revalidationService.invalidateByPartnerId(partnerId); // chỉ xoá cache trang public
```
Không có bước nào chạm tới `class_schedules`. Cụ thể:

1. **Lịch không bị huỷ, không bị gắn cờ.** `ScheduleServiceImpl` không tham chiếu
   `teacherRepository` hay `isActive` ở bất kỳ đâu (đã grep toàn file). Lịch tuần vẫn hiện
   cho phụ huynh với tên giáo viên đã khoá.
2. **Giáo viên không đăng nhập được nữa.** `users.is_active = false` → `loginForWeb`
   (`AuthServiceImpl.java:141-143`) và app login (`:50`) đều từ chối. Hệ quả thực tế: buổi
   học vẫn diễn ra theo lịch nhưng **không ai điểm danh được** trên app, phụ huynh không
   nhận báo cáo buổi học.
3. **Xếp lịch mới cho giáo viên đã khoá vẫn được.** `createSchedule`
   (`ScheduleServiceImpl.java:83-107`) chỉ kiểm trùng giờ (`hasConflict`), không kiểm giáo
   viên còn hoạt động. Học vụ có thể vô tình xếp lịch cho người HR vừa khoá.
4. **Không có thông báo chéo.** HR khoá xong, ACADEMIC không biết; lịch không đổi màu,
   không báo lỗi. Người phát hiện đầu tiên là phụ huynh hoặc chính giáo viên.
5. **Lương:** ⚠️ chưa xác định được `PayrollServiceImpl` xử lý giáo viên `isActive=false`
   trong kỳ đang tính ra sao (không thấy filter `isActive` trong file, nhưng chưa đọc hết
   logic gom công).

### Ai lợi dụng được, bằng cách nào, hậu quả

Đây chủ yếu là **lỗi vận hành**, không phải lỗ hổng: HR xử lý thủ tục nghỉ việc, bấm khoá
đúng ngày cuối hợp đồng, trong khi ACADEMIC đã xếp lịch tuần sau. Kết quả: lớp có lịch,
không có người điểm danh, không có cảnh báo. Ngược lại, ACADEMIC cũng khoá được giáo viên
mà HR đang làm thủ tục — hai bên ghi đè nhau. Điểm 🟠 duy nhất: HR (vai trò không đụng lớp
học) khoá được người đang giảng dạy, tức là gián tiếp làm gián đoạn lớp mà không có quyền
xem lớp.

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P1 | `toggleStatus(active=false)` phải kiểm `class_schedules` tương lai của giáo viên: có → từ chối kèm số buổi, hoặc yêu cầu `effectiveFrom` (ngày khoá) và chỉ khoá từ ngày đó | `TeacherManagementServiceImpl.java:157-168`, `repositories/ClassScheduleRepository.java` |
| P1 | `createSchedule` / `createWeeklySchedule` / `updateSchedule` từ chối `teacherId` có `isActive=false` | `ScheduleServiceImpl.java:83,169,228` |
| P1 | Chốt chủ sở hữu: HR giữ hồ sơ nhân sự (tạo, sửa thông tin, khoá); ACADEMIC giữ chuyên môn (chứng chỉ, phân công, lịch). Bỏ `HR` khỏi `@PreAuthorize` của chứng chỉ/mời/duyệt ứng tuyển; bỏ `ACADEMIC` khỏi khoá tài khoản — hoặc quyết định ngược lại, nhưng phải chọn | `TeacherManagementController.java:77-171` |
| P2 | Sự kiện `TeacherDeactivated` → thông báo cho ACADEMIC cùng tenant kèm danh sách lịch bị ảnh hưởng | (mới, sau commit) |

Đoạn code mẫu cho P1 (trong `toggleStatus`):
```java
if (!active) {
    long upcoming = scheduleRepository.countByTeacherIdAndDateGreaterThanEqualAndStatus(
            teacherId, LocalDate.now(), ScheduleStatus.SCHEDULED);
    if (upcoming > 0) {
        throw new BusinessException("Giáo viên còn " + upcoming
                + " buổi dạy sắp tới. Hãy đổi giáo viên cho các buổi đó trước khi khoá.");
    }
}
```

---

## H7. SALES nhập học viên từ Excel — có đi vòng luồng đơn đăng ký → thu tiền → duyệt không?

**Kết luận: ĐÚNG. Và không cần Excel — có API xếp lớp trực tiếp còn dễ hơn.** 🟠

### Ai gọi được import và xếp lớp

`/api/partner/students/**` và `/api/partner/classes/**` nằm trong `CORE_SCHOOL_ROUTES`
(`security/Endpoints.java:181-189`), mở cho `CENTER, COMPLEX, PARTNER, RECEPTION, SALES,
ACADEMIC` (`SecurityConfig.java:214-215`). `StudentController` không có `@PreAuthorize`
riêng cho từng hàm (`:33-37`). Nên **SALES có đủ** các API dưới đây.

### Đường 1 — Import Excel có cột «Lớp» → vào lớp ngay

`services/impl/StudentImportServiceImpl.java:69` (javadoc thiết kế) ghi rõ:
> *Cột «Lop» (tuy chon) → xep lop ngay (StudentClass, khong invoice/MoovPass).*

Code tương ứng `:478-484`: mỗi dòng có tên lớp hợp lệ → `studentClassRepository.save(...)`.
Không tạo `RegistrationRequest`, không `Invoice`, không `TuitionCharge`, không thẻ.
Đây là thiết kế cho **chuyển dữ liệu từ phần mềm cũ** (`docs/MIGRATION_CENTER_PLAN.md`,
đợt A), nhưng route không phân biệt "đang migrate" với "đang vận hành", và không phân biệt
SALES với chủ trường.

Có dấu vết: mỗi lần commit ghi `import_jobs` với `actorUserId`, `fileSha256`, số dòng
(`models/ImportJob.java:35-59`). Nhưng không có bước duyệt.

### Đường 2 — `POST /api/partner/students/bulk-assign` → vào lớp ngay, không cần file

`controllers/StudentController.java:213-220` → `StudentServiceImpl.bulkAssign` (`:325-341`):
kiểm lớp thuộc phạm vi, kiểm sức chứa, rồi `assignStudentToClass` (`:526-540`) ghi thẳng
`StudentClass`. Không kiểm đơn, không kiểm tiền, không kiểm lớp đã đóng (`closedAt`) —
trong khi `RegistrationServiceImpl.saveRequest` (`:214-219`) có chặn lớp đóng.

Nghĩa là toàn bộ luồng E1 (lead → đơn → duyệt → thu tiền → thẻ) là **một trong ba đường**
để học viên vào lớp, và là đường duy nhất có kiểm soát tài chính. Hai đường còn lại mở cho
SALES, vai trò mà `assertCanSettlePayments` cố tình chặn khỏi tiền.

### Hệ quả về dữ liệu

- Học viên trong `student_classes` mà không có `registration_requests` → báo cáo "học viên
  chưa đóng tiền" (nếu dựa trên đơn) không thấy; báo cáo doanh thu không có gì để so.
- Không có thẻ MoovPass bundled → học viên vào cổng không quét được. Đây là điểm duy nhất
  khiến đường vòng "khó dùng" ở trung tâm có cổng quét; trung tâm không dùng cổng thì
  không có gì cản.
- Import tạo cả **tài khoản phụ huynh** (chưa kích hoạt, `ParentProvisioningService`) —
  SALES gián tiếp tạo được user.

### Ai lợi dụng được, bằng cách nào, hậu quả

- **Ai:** `SALES`, `RECEPTION`, `ACADEMIC`; ở chi nhánh thì nhân viên không bị
  `MANAGE_STUDENTS` chặn (xem H3).
- **Cách:** SALES chốt được phụ huynh → thay vì tạo đơn để lễ tân thu tiền, gọi
  `bulk-assign` (hoặc import 1 dòng có cột Lớp) → học viên vào lớp, phụ huynh thấy lịch
  trên app. Tiền thu ngoài hệ thống, hoặc "hứa đóng sau" rồi không ai đòi.
- **Hậu quả:** thất thoát học phí; số học viên thực tế lớn hơn số hoá đơn; KPI của SALES
  (nếu tính theo học viên vào lớp) có thể bị thổi.

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | `bulk-assign` và import-có-cột-Lớp chỉ cho chủ trường và `ACADEMIC`; chặn `SALES` và `RECEPTION` bằng guard theo `CallerContext.role()` | `StudentController.java:213-220,165-176`, `StudentServiceImpl.java:325` |
| P1 | Import vận hành (không phải migrate) khi có cột Lớp → tạo `RegistrationRequest` ở `PENDING` thay vì `StudentClass`; chỉ `MigrationController` (đã chốt root, `Endpoints.java:187-188`) mới xếp lớp thẳng | `StudentImportServiceImpl.java:478-484` |
| P1 | `bulk-assign` kiểm `clazz.getClosedAt() == null` giống `saveRequest` | `StudentServiceImpl.java:329-330` |
| P2 | Báo cáo "học viên trong lớp không có đơn/hoá đơn" cho `ACCOUNTANT` và chủ trường | (mới) |

Đoạn code mẫu cho P0 (`StudentController`):
```java
private void assertCanEnrollWithoutRegistration(User user) {
    CallerContext ctx = callerContextService.resolve(user);
    if (ctx.isSales() || ctx.role() == StaffRole.RECEPTION) {
        throw new ForbiddenException("Xếp lớp không qua đơn đăng ký chỉ dành cho chủ trường và học vụ.");
    }
}
// gọi ở bulkAssign(...) và importStudents(...) khi commit=true
```

---

## H8. ACCOUNTANT và HR đăng nhập web nhưng không có trang tổng quan — rơi vào đâu?

**Kết luận: SAI (không có lỗi). Có trang mặc định riêng, có chống vòng lặp.** ✅
Phần phụ (kế toán thiếu hồ sơ học viên): **MỘT PHẦN** — màn khoản phải thu có đủ tên,
nhưng không tra ngược được. 🟡

### Sau đăng nhập rơi vào đâu

Một nguồn duy nhất: `moovpark-web/src/libs/role-routes.ts:364-381`
(`role-config.ts:82` chỉ `export *` lại, không có bản sao):

| Vai trò | Trang mặc định | Có trong danh sách route cho phép? |
|---|---|---|
| `ACCOUNTANT` | `/admin/invoices` | ✅ `role-routes.ts:528-539` |
| `HR` | `/admin/recruitment` | ✅ `role-routes.ts:541-547` |

Ba chỗ dùng cùng hằng số này:
- Sau đăng nhập: `app/admin/login/page.tsx:48-49` → `router.push(callbackUrl || defaultRoute)`.
- Guard phía server (`proxy.ts:70-87`): không đủ quyền → về trang mặc định; **nếu chính
  trang mặc định cũng bị từ chối thì về login** (`:85-87`, có chú thích "tuyệt đối không
  redirect vòng tròn").
- Guard phía client (`components/admin/tenant-route-guard.tsx:42-47`): cùng logic,
  `if (pathname !== fallback) router.replace(fallback)`.

Cả hai trang đích tồn tại (`app/admin/(dashboard)/invoices/page.tsx`,
`app/admin/(dashboard)/recruitment/page.tsx`) và backend mở API tương ứng cho đúng vai trò
(`Endpoints.java:337-339` + `SecurityConfig.java:234-235` cho hoá đơn;
`SecurityConfig.java:200-201` cho tuyển dụng). Không có màn trắng, không có vòng lặp.

### Kế toán có ✅ khoản phải thu nhưng ❌ học viên — làm việc được không?

`dto/response/CollectionHubResponses.java:20-46` — mỗi dòng khoản phải thu đã kèm
`studentId, studentName, parentId, parentName, className, planName, branchName`, số tiền,
giảm giá, hạn, trạng thái, cờ "có ảnh chứng từ chờ duyệt". Đủ để đối chiếu một khoản.

Thiếu: kế toán **không mở được hồ sơ học viên** (`/admin/students` không có trong
`role-routes.ts:528-539`; backend `CORE_SCHOOL_ROUTES` cũng không có `ACCOUNTANT`,
`SecurityConfig.java:214-215`). Muốn biết số điện thoại phụ huynh để đòi nợ, lịch sử
các lớp đã học, hay học viên có còn học không → phải hỏi lễ tân. Đây là ma sát vận hành,
không phải lỗi bảo mật; ngược lại, mở toàn bộ `/admin/students` cho kế toán lại là quá tay.

### Đề xuất

| Ưu tiên | Việc | File |
|---|---|---|
| P2 | Thêm endpoint đọc-only `GET /api/partner/collection/students/{id}` trả hồ sơ rút gọn (tên, phụ huynh + SĐT, lớp đang học, tổng nợ) cho `ACCOUNTANT`; hoặc mở `GET /api/partner/students/{id}` cho ACCOUNTANT và chỉ GET | `Endpoints.java`, `StudentController.java:94` |
| P2 | Ở màn khoản phải thu, tên học viên bấm được → mở drawer hồ sơ rút gọn (dùng endpoint trên) | `app/admin/(dashboard)/receivables/` |

---

## H9. Chủ trung tâm (CENTER/COMPLEX/PARTNER) có phiếu lương của chính mình không?

**Kết luận: KHÔNG có. E3 đúng, bảng C2 sai. Thêm một chỗ lệch nhỏ ở menu chủ chi nhánh.** 🟡

### Backend nói gì

`services/impl/PayrollServiceImpl.java`:
- `findSelf` (`:289-295`) chỉ tìm chủ thể lương qua **`Staff`** hoặc **`Teacher`** gắn với
  `userId`. Tài khoản chủ (Partner) không có hai hồ sơ này → `Optional.empty()`.
- `myPeriods` (`:1182-1195`): chủ thể rỗng → trả **danh sách rỗng, không lỗi** — chú thích
  nói rõ *"Chủ trường không có hồ sơ nhân sự → danh sách rỗng, không 403"*.
- `myPayslip` (`:1199-1213`): `resolveSelf` (`:283-286`) ném `ForbiddenException`
  *"Chỉ nhân sự hoặc giáo viên thuộc một trung tâm mới xem được phiếu lương của mình."*

Vậy ba vai trò chủ (`CENTER`, `COMPLEX`, `PARTNER`) đều **không có phiếu lương**. Bảng lương
chỉ có hai loại chủ thể: `PayrollSubjectType.STAFF` và `TEACHER`; không có cách nào đưa
chủ trường vào bảng lương (điều này hợp lý — chủ nhận lợi nhuận, không nhận lương).

### Frontend

| Vai trò | Route `/admin/my-payslip` mở? | Có mục menu "Phiếu lương của tôi"? | Kết quả khi vào |
|---|:--:|:--:|---|
| `CENTER`, `COMPLEX` | ✅ `role-routes.ts:419` (`ROOT_ALLOWED_ROUTES`) | ❌ cố ý — `role-config.ts:499-502` ghi *"KHÔNG có My Payslips ở đây… Route vẫn mở cho deep-link, trang tự hiện trạng thái rỗng"* | trang rỗng |
| `PARTNER` (chủ chi nhánh) | ✅ `role-routes.ts:589` | ✅ **có** — `PARTNER_MENU` kết thúc bằng `MY_PAYSLIP_GROUP` (`role-config.ts:662`) | trang rỗng |

Nghĩa là chủ chi nhánh thấy một mục menu **luôn luôn rỗng**. Lệch với chính chú thích của
root menu. Không phải lỗi bảo mật, chỉ là UX + tài liệu.

### Kết luận cho ROLE-MAP

- Sửa bảng C2 dòng "Phiếu lương của chính mình": `CX` ❌, `CT` ❌, `PN` ❌ (route mở nhưng
  không có dữ liệu). Chốt ở `PayrollServiceImpl.java:289-295`.
- Route `SecurityConfig.java:271-273` mở cho chủ là đúng (không gây hại), nhưng không đồng
  nghĩa "có phiếu lương".

### Đề xuất

| Ưu tiên | Việc | File |
|---|---|---|
| P2 | Bỏ `MY_PAYSLIP_GROUP` khỏi `PARTNER_MENU` cho khớp root menu, hoặc ngược lại thêm vào root để nhất quán — chọn một | `role-config.ts:662` |
| P2 | Cập nhật ROLE-MAP C2 | `docs/ROLE-MAP.md` |

---

## H10. GATE_SCANNER xem được bảng thống kê quét / tra cứu thẻ không?

**Kết luận: CÓ — cả hai. C2 và E2 không mâu thuẫn, chúng nói về hai API khác nhau.
Nhưng "thống kê" mà GATE_SCANNER thấy rộng hơn tài liệu D12 mô tả.** 🟡

### Backend: ba API, hai mức

| API | GATE_SCANNER? | Chốt |
|---|:--:|---|
| `GET /api/moovpass/lookup` (tra cứu thẻ, không trừ lượt) | ✅ | `Endpoints.java:402-405` `SCANNER_READ_ROUTES` + `SecurityConfig.java:262`; controller ép `staffId` = chính mình (`MoovPassController.java:173-176`) |
| `GET /api/moovpass/scan-dashboard` (thống kê quét) | ✅ | như trên; controller kiểm `partnerId` thuộc node (`:188-191`) |
| `GET /api/moovpass/scan-history` (lịch sử quét phân trang, admin) | ❌ | `Endpoints.java:412-419` `MOOVPASS_ADMIN_ROUTES` → chỉ owner + RECEPTION (`SecurityConfig.java:265-266`); chú thích `Endpoints.java:399-401` nói rõ không mở cho GATE_SCANNER |
| `GET /api/moovpass/keys` (danh sách thẻ) | ❌ | cùng nhóm admin |

Vậy: **C2 đúng** (👁 = xem thống kê + tra cứu) và **E2 đúng** (không xem lịch sử quét
kiểu kiểm toán). Hai câu nói về hai route, tài liệu chỉ thiếu nói rõ điều đó.

### Điểm tài liệu D12 nói chưa đúng

D12 viết GATE_SCANNER *"xem bảng thống kê lượt quét và lịch sử quét trong ngày của
chính mình"*. Code không giới hạn "của chính mình" ở dashboard:

- `getScanDashboard` (`services/impl/MoovPassServiceImpl.java:304-350`): `staffId` là **tuỳ chọn**; không truyền
  → lấy toàn bộ log của node trong **30 ngày** (`findByPartnerIdAndDateRange`), trả 50 lượt
  quét mới nhất kèm `userName` (tên học viên/khách) và `staffName` (ai quét), tổng lượt,
  tỉ lệ sử dụng, biểu đồ theo ngày và **danh sách toàn bộ nhân viên quét**
  (`dto/response/MoovPassResponses.java:103-131`).
- Chỉ `/api/auth/checkin-history/today` mới ép "của chính mình" (`AuthController.java:319-325`,
  `requireSelfStaff`).
- App quét cổng gọi dashboard với `staffId` tuỳ chọn (`moovpark-staff-web/src/lib/api/repositories.ts:25-31`).

Nghĩa là nhân viên quét cổng — vai trò "chặt nhất hệ thống" — vẫn thấy được ai đến trung
tâm trong 30 ngày qua (tên + giờ) và hiệu suất quét của đồng nghiệp. Không phải rò rỉ chéo
tenant, nhưng là dữ liệu cá nhân vượt nhu cầu "quét cổng".

### Đề xuất

| Ưu tiên | Việc | File |
|---|---|---|
| P1 | Với caller có role `GATE_SCANNER`, `scan-dashboard` ép `staffId = context.staffId()` và giới hạn `fromDate` = hôm nay (hoặc 7 ngày); giữ nguyên cho owner/RECEPTION | `MoovPassController.java:181-198` |
| P2 | Sửa ROLE-MAP: C2 ghi rõ "👁 dashboard + lookup, không có scan-history/keys"; D12 bỏ chữ "của chính mình" cho dashboard | `docs/ROLE-MAP.md` |

Đoạn code mẫu cho P1:
```java
var context = callerContextService.resolve(user);
if (context.role() == StaffRole.GATE_SCANNER) {
    staffId = context.staffId();                 // chỉ thấy lượt quét của mình
    fromDate = LocalDate.now().minusDays(7);     // không phải 30 ngày toàn node
}
```

---

## H11. Còn endpoint nào nhận scope (`partnerId`, `centerId`…) từ client thay vì suy từ JWT?

**Kết luận: CÓ — 2 endpoint rò chéo tenant thật, 2 endpoint rò trong tenant, số còn lại
có chốt.** 🔴🔴 🟠🟠

### Cách quét

Quét toàn bộ `controllers/` (trừ `controllers/admin/` — SYSTEM_ADMIN) tìm tham số
`@RequestParam`/`@PathVariable` kiểu số tên `partnerId, tenantId, rootTenantId, centerId,
complexId, zoneId, branchId, rootPartnerId`: **150 hàm trong 32 controller**. Với mỗi chỗ,
đọc thân hàm + service để xem tham số đó có bị **so với JWT** trước khi dùng không.

Kết quả nhóm theo cách chốt:

| Cách chốt | Controller | Đánh giá |
|---|---|---|
| `callerContextService.ownsNode` / `requireInScope` / `requirePartnerInScope` | Partner, Dashboard, MoovPass (keys, scan-dashboard, scan-history qua service), Banner, Wallet, CourseData, Schedule, Assignment, EventCheckIn, EventRegistration (`assertPartnerInCallerScope`), Chat | ✅ fail-closed |
| `TemplateScopeResolver.resolve(user, fallback)` — chỉ dùng `fallback` khi principal không phải Partner/Staff/Teacher | Certificate, CertificateTemplate, Report, ReportTemplate, Academic | ✅ với người dùng tenant. F3 trong ROLE-MAP thực tế đã đóng: `TemplateScopeResolver.java:63-105` bỏ qua `fallback` cho Partner/Staff/Teacher |
| `tenantService.assertCanManageTenantPage` / `assertCanManageTenant` (`TenantServiceImpl.java:1007-1021,1030-1051`) — so `partnerId` với node của caller, `null` → từ chối | Faq, Blog, GalleryImage, Testimonial, SafetyPillar, Stat, AboutPage, FranchisePage, AiSuggestedQuestion | ✅ fail-closed |
| Route chỉ `SYSTEM_ADMIN` | KeyConfig (`/api/key-configs/**`, `Endpoints.java:145`) | ✅ |
| Chữ ký webhook / service-key | TuitionPaymentProvider webhooks, AiContext (`X-AI-Service-Key`) | ✅ theo thiết kế |
| Public GET | các `/api/public/**` | ✅ theo thiết kế |
| **Không chốt gì** | **PartnerController `center/sub-partners`** | 🔴 xem dưới |
| **Resolver riêng, fail-open cho nhân viên** | **NotificationController** | 🔴 xem dưới |
| **Resolver riêng, nâng nhân viên chi nhánh lên root** | **StatisticsController** | 🟠 xem dưới |

### 🔴 R1. `GET /api/partners/center/sub-partners?centerId=X` — liệt kê chi nhánh của bất kỳ trung tâm nào

- Controller: `controllers/PartnerController.java:456-460` — nhận `centerId`, gọi thẳng
  `partnerService.getChildPartnersWithStats(centerId)`. Không `@PreAuthorize`, không
  `requireInScope`.
- Service: `services/impl/PartnerServiceImpl.java:275-296` —
  `partnerRepository.findByParentId(parentId)` rồi map ra tên, **email, số điện thoại, địa
  chỉ**, gói dịch vụ, số học viên, số giáo viên, số thẻ, **danh sách quyền uỷ quyền**, toạ
  độ, tỉnh/quận. Không có tham số caller.
- Route: `/api/partners/center/**` thuộc `CHAIN_MANAGEMENT_ROUTES` (`Endpoints.java:162-165`)
  → mở cho `COMPLEX, CENTER, PARTNER, ACADEMIC, RECEPTION` (`SecurityConfig.java:181-182`).
  Chú thích ngay trên đó (`:179-180`) nói *"service đã scope theo centerId/rootTenant"* —
  **không đúng với code**.
- **Ai lợi dụng:** bất kỳ lễ tân/học vụ/chủ của tenant A. **Cách:** đổi `centerId` thành
  id của tenant B (id là số tăng dần, đoán được). **Hậu quả:** lộ danh bạ chi nhánh + quy mô
  + cấu hình uỷ quyền của đối thủ.

### 🔴 R2. `GET /api/notifications` và `/api/notifications/all` — nhân viên đọc thông báo của tenant khác

- `controllers/NotificationController.java:186-200` (`page`) và `:171-183` (`listLegacy`):
  `rootTenantId = resolveRootTenantId(user, partnerId)`.
- `resolveRootTenantId` (`:72-102`) thử Partner → Teacher → Parent. **Nhân viên (Staff)
  không khớp nhánh nào → trả `fallback` = `partnerId` client gửi** (`:102`). Cùng lỗi với
  H3 (`send`), nhưng ở đây là **đọc chéo tenant**.
- `resolveBranchId` (`:113-119`) cũng trả `null` cho nhân viên → không lọc theo chi nhánh.
- Route `/api/notifications/**` mở cho `RECEPTION, SALES, ACADEMIC` (`@PreAuthorize` tại `:172,188`).
- **Ai lợi dụng:** lễ tân/kinh doanh/học vụ của tenant A. **Cách:** gọi
  `GET /api/notifications?partnerId=<root B>`. **Hậu quả:** đọc toàn bộ thông báo nội bộ
  (tên lớp, nội dung gửi phụ huynh, sự kiện) của tenant B.

### 🟠 R3. `StatisticsController` — nhân viên chi nhánh thấy số liệu toàn trung tâm, lễ tân thấy doanh thu

`controllers/StatisticsController.java:50-78` — resolver riêng:
- Staff → lấy `staff.partnerId`, **nếu có `parentId` thì nâng lên `parentId`** (`:57-59`).
  Chú thích nói guard này "chỉ defensive cho legacy data" — nhưng sau branch delegation,
  nhân viên gắn chi nhánh là bình thường. Hệ quả: lễ tân chi nhánh X gọi
  `/api/statistics/partner/dashboard-kpi` → nhận KPI của **cả trung tâm**, trong khi chủ
  chi nhánh X (Partner path, `:75-77`) chỉ nhận KPI của X.
- `/api/statistics/center/revenue` (`:167-183`) trả `CenterRevenueReport` (tổng doanh thu,
  phí nền tảng, doanh thu ròng, breakdown theo chi nhánh —
  `dto/response/StatisticsResponses.java:216-225`). Route `CHAIN_MANAGEMENT_ROUTES` mở cho
  **`ACADEMIC`, `RECEPTION`** (`SecurityConfig.java:181-182`). Bảng C2 ROLE-MAP ghi "Báo cáo
  doanh thu: chỉ chủ" dựa trên `/api/partner/revenue` — đúng với route đó, nhưng đường thứ
  hai này mở rộng hơn. Không chéo tenant, nhưng là **lễ tân đọc được doanh thu toàn chuỗi**.

### Các chỗ "nhìn như rò" nhưng đã chốt (ghi lại để khỏi kiểm lại)

| Endpoint | Vì sao ổn |
|---|---|
| `/api/app/schedules?partnerId` (Schedule `:336-356`) | Teacher → ép về `teacher.rootTenantId`; staff → `assertPartnerInScope` + `assertTeacherInScope` (`:479-488`) |
| `/api/event-registrations/by-partner/{partnerId}` | `assertPartnerInCallerScope` (`EventRegistrationServiceImpl.java:444-462`) |
| `/api/event-check-in/history?partnerId` | `ownsNode` trong service |
| `/api/moovpass/scan-history?partnerId` | `ownsNode` trong `MoovPassServiceImpl.getScanHistory` |
| `/api/partner/bank-accounts/pending/{branchId}/approve` | `findChild(rootPartnerId, branchId)` (`BankAccountServiceImpl.java:291-292`) |
| `/api/app/reports/by-parent` body `partnerId` | chỉ dùng làm fallback sau khi đã kiểm parent sở hữu từng `studentId` (`ReportController.java:256-265`) |
| `/api/app/teacher/apply` body `partnerId` | giáo viên xin vào trung tâm bất kỳ — đúng nghiệp vụ |

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | `getChildPartnersWithStats`: thêm `@AuthenticationPrincipal User`, `requireInScope(user, centerId)` **và** chỉ cho root owner (`context.isRootOwner()`); bỏ `ACADEMIC/RECEPTION` khỏi `CHAIN_MANAGEMENT_ROUTES` nếu không có nhu cầu | `PartnerController.java:456-460`, `SecurityConfig.java:181-182` |
| P0 | `NotificationController`: thay `resolveRootTenantId`/`resolveBranchId` bằng `CallerContextService` cho mọi endpoint web (`send`, `page`, `listLegacy`, `listClasses`, `markAllRead`, `getUnreadCount`); giữ nhánh Teacher/Parent riêng cho `/api/app/**` | `NotificationController.java:72-119` |
| P1 | `StatisticsController.resolveRootTenantId`: staff → `staff.partnerId` **không nâng lên parent**; hoặc dùng `CallerContextService.resolve(user).partnerId()` | `StatisticsController.java:55-60` |
| P1 | Tách `/api/statistics/center/revenue` khỏi `CHAIN_MANAGEMENT_ROUTES`, đưa vào `REVENUE_ROUTES` (chỉ chủ) | `Endpoints.java:162-165,342-344` |
| P1 | Sửa chú thích sai tại `SecurityConfig.java:179-180` | — |

Đoạn code mẫu cho P0 (R1):
```java
@GetMapping("/center/sub-partners")
public ResponseEntity<List<ChildPartnerSummary>> getChildPartnersWithStats(
        @RequestParam Integer centerId, @AuthenticationPrincipal User user) {
    var ctx = callerContextService.resolve(user);
    if (!ctx.isRootNode() || !ctx.partnerId().equals(centerId)) {
        throw new ForbiddenException("Chỉ chủ trung tâm mới xem được danh sách chi nhánh của mình.");
    }
    return ResponseEntity.ok(partnerService.getChildPartnersWithStats(centerId));
}
```

---

## H12. Còn nhánh fail-open nào khác? (`catch → null`, `null → lấy tất cả`, mặc định cho phép)

**Kết luận: CÓ. Một mặc định lớn ở tầng route, ba resolver fail-open, và F4 nặng hơn
ROLE-MAP mô tả.** 🔴🔴🔴 🟠

### Cách quét

1. `grep` mọi `catch (Exception|RuntimeException|Throwable)` trong `controllers/`, `services/`,
   `security/` mà nhánh catch trả `null / true / false / List.of() / Optional.empty()`
   → 27 chỗ; đọc từng chỗ, loại bỏ những chỗ không thuộc phân quyền (parse ngày, render PDF,
   JSON…). Còn lại 3 chỗ liên quan quyền, ghi dưới.
2. `grep` `== null) return true`, `.orElse(true)`, `.orElse(fallback)` → 8 chỗ; 3 chỗ liên
   quan quyền.
3. Đối chiếu mọi `@RequestMapping` trong `controllers/` với `Endpoints.java` +
   `SecurityConfig.java` để tìm endpoint **không nằm trong nhóm route nào** và **không có
   `@PreAuthorize`** → rơi vào `anyRequest().authenticated()` (`SecurityConfig.java:278`).

### FO-1. 🔴 Mặc định "đăng nhập là được" — `anyRequest().authenticated()`

`SecurityConfig.java:277-278`: mọi đường không khai báo → chỉ cần **có token**. Token của
`PARENT`, `TEACHER`, `GATE_SCANNER` (app) đều qua. Chính `Endpoints.java:505-525` đã liệt kê
các controller "sống nhờ" mặc định này, với lời hứa "scope-based trong service". Kiểm tra
lời hứa đó cho từng controller có endpoint không `@PreAuthorize`:

| Controller | Endpoint không khai báo | Service có tự chốt scope không? |
|---|---|---|
| `TranslationReviewController` | tất cả 8 | ❌ **xem FO-2** |
| `CertificateController` | `GET /api/certificates`, `/all`, `/search` | ❌ **xem FO-3** |
| `ReportController` | `GET /api/reports`, `/page` | ❌ **xem FO-3** |
| `NotificationController` | (có `@PreAuthorize` nhưng resolver riêng) | ❌ xem H11-R2 |
| `PaymentController` | `POST /api/payments/checkout/*` | ⚠️ `getPartnerId(user)` (`:335-337`) lấy partner của nhân viên → **mọi nhân viên** (kể cả HR, GATE_SCANNER qua token app) mở được phiên thanh toán nâng gói cho tenant; service `initSubscriptionCheckout` (`services/payment/impl/PaymentServiceImpl.java:59`) không kiểm chủ. ROLE-MAP C2 ghi "mua gói: chỉ CENTER" dựa trên `SubscriptionController:97,107` — đường `/api/payments` không có chốt đó. 🟠 |
| `AiAdminController` | 12 | ✅ `CallerContextService.resolve` → PARENT/TEACHER không có Partner/Staff → 404 (`:40-48`) |
| `SubscriptionController` | `GET plans/plan-usage/addons`, `POST top-up/preview` | ✅ đọc theo `getPartnerId(user)`; ghi có `@PreAuthorize` |
| `SupportChatController` | 2 | ✅ tự kiểm SYSTEM_ADMIN (`:94-96`) |
| `ChatController` `/api/messages*` | 3 | ✅ `ownsNode` + membership |
| `AcademyController` | 14 | ✅ theo thiết kế: mọi tài khoản học Academy (`Endpoints.java:155`) |
| `TrainingMaterialController` GET | 3 | ✅ theo thiết kế (`Endpoints.java:511`) |

### FO-2. 🔴 F4 xác nhận — và mở cho cả PARENT/TEACHER

`controllers/TranslationReviewController.java:169-175`:
```java
private Integer resolvePartnerId(User user) {
    try { return partnerService.findByUserId(user.getId()).id(); }
    catch (Exception e) { return null; }
}
```
`scopePartnerId` (`:151-156`) trả `null` cho SYSTEM_ADMIN **và cho bất kỳ ai không có
Partner/Staff** (phụ huynh, giáo viên → `findByUserId` ném `ResourceNotFound` → `null`).
Service (`services/impl/TranslationReviewServiceImpl.java:46-58`) hiểu `null` = *"SYSTEM_ADMIN
view all"* → `reviewRepository.findAll()`.

Route `/api/translation-reviews/**` không nằm trong nhóm nào (`Endpoints.java:517` tự ghi
nhận là "[C] chỉ JWT authenticated") → `anyRequest().authenticated()`.

- **Ai lợi dụng:** phụ huynh hoặc giáo viên bất kỳ (token app). **Cách:**
  `GET /api/translation-reviews` không tham số. **Hậu quả:** đọc toàn bộ hàng chờ duyệt
  bản dịch của **mọi tenant** — tên chương trình, mô tả khoá học, FAQ, nội dung nội bộ
  chưa công bố. `ensureSameTenant` (`:161-167`) chỉ bảo vệ endpoint theo `{id}`, không bảo
  vệ danh sách.

### FO-3. 🔴 `TemplateScopeResolver` — principal lạ → `fallback` + `allBranches=true`

`services/TemplateScopeResolver.java:104-105`:
```java
// 4. Unknown principal → fallback (JWT rootTenantId), xem all-branches.
return new Scope(fallbackPartnerId, null, true);
```
"Unknown principal" bao gồm **PARENT** (không phải Partner, Staff, Teacher). Kết hợp với
`GET /api/certificates?partnerId=X` (`CertificateController.java:80-91`, không `@PreAuthorize`,
`Endpoints.java:394` ghi rõ "parent đọc được") → phụ huynh truyền `partnerId` bất kỳ → nhận
**toàn bộ chứng chỉ của tenant đó**: tên học viên, tên chứng chỉ, ảnh
(`CertificateServiceImpl.java:75-95` không lọc theo phụ huynh). App gia đình dùng đúng
endpoint có scope (`/api/app/certificates/for-student`,
`moovpark-family-web/src/lib/api/repositories.ts:486`), nhưng endpoint web vẫn mở.

Đây là phần còn sót của **F3** trong ROLE-MAP: với người dùng tenant (Partner/Staff/Teacher)
resolver đã đóng (H11), nhưng với phụ huynh thì chưa.

**Cùng lỗi, nặng hơn — báo cáo học viên:** `ReportController.java:92-98` (`GET /api/reports`)
và `:100-108` (`GET /api/reports/page`) không có `@PreAuthorize`, không nằm trong nhóm route
nào, dùng cùng `resolveRootTenantId` → phụ huynh truyền `partnerId` bất kỳ → **danh sách
báo cáo/đánh giá của mọi học viên tenant đó**. `Endpoints.java:394,523` ghi "GET: parent đọc"
như một chủ đích, nhưng "đọc" ở đây là đọc toàn tenant, không phải đọc của con mình.
(`CertificateTemplateController` thì an toàn: `/api/certificate-templates/**` nằm trong
`STAFF_ONLY_ROUTES`, `Endpoints.java:441`.)

### FO-4. 🟠 Hai resolver `.orElse(fallback)` khác

| Chỗ | Fail-open với ai | Đã ghi ở |
|---|---|---|
| `NotificationController.java:72-102` | mọi nhân viên (Staff) | H3, H11-R2 |
| `StatisticsController.java:50-78` | chỉ principal không phải Staff/Partner — nhưng mọi endpoint ở đây đều có `@PreAuthorize` staff/owner (`:81,90,…`) nên thực tế không mở; điểm yếu là **nâng nhân viên chi nhánh lên root** (`:57-59`) | H11-R3 |

### Những chỗ "nhìn như fail-open" nhưng không phải

| Chỗ | Vì sao ổn |
|---|---|
| `CallerContextService.ownsNode(ctx, null) → true` (`:64`) | `null` nghĩa là "dùng node của mình", caller sau đó thay bằng `ctx.partnerId()` (`MoovPassController.java:226`) |
| `CallerContextService.staffInScope(ctx, null) → true` (`:80`) | `null` = gỡ gán, không phải "mọi staff" |
| `InvestmentAccessGuard.forbidden(user == null) → true` (`:38`) | `true` = **cấm** — fail-closed |
| `TenantServiceImpl.assertCanManageTenant*` caller `null` → so sánh `partnerId.equals(null)` = false → ném lỗi (`:1014-1021`) | fail-closed |
| `TrialReadOnlyFilter.extractPartnerId` catch → `null` (`:119-122`) | `null` → bỏ qua **khoá trial**, không phải bỏ qua xác thực; JWT filter đã chặn 401 trước |
| `AuditLogFilter` catch → bỏ qua ghi log (`:77-81`) | không phải authz; nhưng nghĩa là request lỗi token không được ghi vết |
| `AffiliateServiceImpl.java:434` `cap == null → true` | `cap` là hạn mức hoa hồng, không phải quyền |

### Đề xuất sửa

| Ưu tiên | Việc | File |
|---|---|---|
| P0 | `TranslationReviewController.scopePartnerId`: chỉ trả `null` khi **đúng là** SYSTEM_ADMIN; mọi trường hợp `resolvePartnerId == null` khác → `ForbiddenException`. Bỏ `try/catch` nuốt lỗi | `TranslationReviewController.java:151-175` |
| P0 | `TemplateScopeResolver` nhánh 4: ném `ForbiddenException` thay vì `Scope(fallback, null, true)`; SYSTEM_ADMIN (nếu cần) xử lý tường minh bằng kiểm role | `TemplateScopeResolver.java:104-105` |
| P0 | Thêm `/api/translation-reviews/**`, `/api/certificates` (GET web) và `/api/reports`, `/api/reports/page` vào nhóm route staff (+TEACHER cho reports); phụ huynh chỉ đi `/api/app/**` | `Endpoints.java`, `ReportController.java:92-108` |
| P1 | Đổi mặc định: `anyRequest().denyAll()` (hoặc `hasAnyRole(STAFF_ROLES)`) và liệt kê tường minh các route app/parent/teacher. Chạy contract test để không sót | `SecurityConfig.java:278` |
| P1 | `/api/payments/checkout/**` → `@PreAuthorize("hasAnyRole('CENTER','COMPLEX')")` cho khớp `SubscriptionController` | `PaymentController.java:71-82` và các checkout khác |
| P1 | Quy tắc code review: cấm `catch (Exception) { return null; }` trong bất kỳ hàm nào có tên `resolve*`/`scope*`/`require*`; chốt bằng ArchUnit hoặc lint | toàn repo |

Đoạn code mẫu cho P0 (`TranslationReviewController`):
```java
private Integer scopePartnerId(User user) {
    if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) return null;   // duy nhất nghĩa "xem tất cả"
    return partnerService.findByUserId(user.getId()).id();              // không có → 404, không nuốt
}
```
và trong `TemplateScopeResolver`:
```java
// 4. Không phải Partner/Staff/Teacher → không có phạm vi hợp lệ. Không đoán.
throw new ForbiddenException("Tài khoản này không thuộc trung tâm nào để xem mẫu/chứng chỉ.");
```

---

## Bảng theo dõi tổng hợp

| Mã | Nội dung | Mức | Kết luận ngắn | Đã sửa |
|---|---|---|---|:--:|
| N1 / H1 | Lễ tân ôm trọn vòng đời tiền mặt | 🟠 +🔴 | ĐÚNG, rộng hơn: tạo + duyệt + thu + thẻ tự sinh. `status` đơn nhận từ client (SALES cũng đi vòng được); số tiền gõ tay; nhật ký không ghi body | ☐ |
| N2 / H2 | Lễ tân vừa nạp buổi vừa quét | 🟠 | ĐÚNG. Quét có log theo staff; nạp **miễn phí** không log, không guard; `sessions` lúc confirm không trần | ☐ |
| N3 / H3 | Uỷ quyền bị vô hiệu bằng tài khoản nhân viên | 🔴 | SAI về "9/11": 8/11 ràng buộc nhân viên. Đi vòng: `MANAGE_STUDENTS` (cố ý), `MANAGE_NOTIFICATIONS` (lỗi — học vụ chi nhánh broadcast toàn tenant). `MANAGE_REPORTS` chỉ chặn mẫu | ☐ |
| N4 / H4 | Sửa giá không duyệt, đổi STK phải duyệt | 🟠 | ĐÚNG. Cổng thanh toán online cũng không cần duyệt. Nặng hơn: giảm giá tới 0đ từng đơn, lễ tân làm được, không bắt buộc lý do | ☐ |
| N5 / H5 | HR leo thang quyền | 🔴 | ĐÚNG. HR tạo/sửa được ACCOUNTANT, HR khác; đổi email + reset mật khẩu để chiếm tài khoản có sẵn | ☐ |
| N6 / H6 | ACADEMIC và HR cùng sở hữu giáo viên | 🟡 +🟠 | ĐÚNG. Quyền y hệt. Khoá giáo viên: lịch giữ nguyên, mất đăng nhập, không cảnh báo; xếp lịch cho người đã khoá vẫn được | ☐ |
| N7 / H7 | SALES đi vòng bằng import Excel | 🟠 | ĐÚNG. Và `bulk-assign` còn dễ hơn — vào lớp không đơn, không tiền, không thẻ | ☐ |
| N8 / H8 | ACCOUNTANT, HR rơi vào đâu sau login | ✅ / 🟡 | Có trang mặc định riêng, chống vòng lặp. Kế toán thấy tên học viên trong khoản phải thu nhưng không tra ngược được hồ sơ | ☐ |
| N9 / H9 | Chủ trung tâm có phiếu lương? | 🟡 | KHÔNG — E3 đúng, C2 sai. `PARTNER_MENU` vẫn hiện mục luôn rỗng | ☐ |
| N9 / H10 | GATE_SCANNER xem thống kê quét? | 🟡 | CÓ dashboard + lookup, KHÔNG scan-history/keys — C2 và E2 không mâu thuẫn. Dashboard không giới hạn "của chính mình" như D12 nói | ☐ |
| H11 | Scope từ client | 🔴🔴 🟠 | `center/sub-partners?centerId` không chốt (chéo tenant); `/api/notifications?partnerId` fail-open cho nhân viên (chéo tenant); Statistics nâng nhân viên chi nhánh lên root + lễ tân đọc doanh thu chuỗi | ☐ |
| H12 | Fail-open | 🔴🔴🔴 🟠 | `anyRequest().authenticated()` là mặc định; F4 mở cho cả PARENT/TEACHER; `TemplateScopeResolver` fallback → phụ huynh đọc chứng chỉ + báo cáo học viên của tenant bất kỳ; mọi nhân viên mở được checkout nâng gói | ☐ |
| F3 | (từ ROLE-MAP) | 🔴 | Đóng với Partner/Staff/Teacher; **còn mở với PARENT** (H12 FO-3) | ☐ |
| F4 | (từ ROLE-MAP) | 🔴 | Xác nhận, nặng hơn: mọi token app đọc được (H12 FO-2) | ☐ |

### Ba việc P0 nếu chỉ được làm ba

1. **Bịt đọc chéo tenant** — 5 endpoint: `center/sub-partners` (H11-R1), `/api/notifications*`
   (H11-R2), `/api/translation-reviews` (H12 FO-2), `GET /api/certificates` và `GET /api/reports*`
   với PARENT (H12 FO-3). Tất cả cùng một cách sửa: đi qua `CallerContextService`, không
   `fallback`, không `catch → null`.
2. **Chặn HR gán ACCOUNTANT/HR và đổi email người khác** (H5).
3. **Bỏ `status` khỏi DTO tạo đơn + trần giảm giá + bắt buộc lý do nạp miễn phí** (H1, H2, H4).

Gốc chung của phần lớn phát hiện: mỗi controller tự viết resolver phạm vi riêng
(`resolveRootTenantId`, `resolveBranchId`, `resolvePartnerId`, `scopePartnerId`, …) thay vì
dùng một `CallerContextService` fail-closed. Đây sẽ là nội dung chính của PHẦN 3–4.

---

# PHẦN 2 — TỰ TÌM THÊM

Bốn nhóm theo đề bài. Mỗi nhóm: phát hiện **mới** (chưa có ở Phần 1) ghi đầy đủ; phát hiện
đã có ở Phần 1 chỉ dẫn mã tham chiếu để khỏi lặp. Mức độ: 🔴 bảo mật · 🟠 nghiệp vụ · 🟡 nợ.

## 2.1. Kiêm nhiệm xung đột (Separation of Duties)

### S1. 🔴 Kế toán root tự ký lương, tự thêm thưởng, tự duyệt chi, tự đánh dấu đã chi — kể cả cho chính mình

`services/impl/PayrollServiceImpl.java:1237-1244` — `requireManager`:
```java
boolean allowed = ctx.isRootOwner() || (ctx.isRootNode() && ctx.role() == StaffRole.ACCOUNTANT);
```
Mọi bước của vòng đời lương đều chỉ cần `requireManagerWithPlan` (= `requireManager` + gói):

| Bước | Hàm | Dòng |
|---|---|---|
| Ký hợp đồng lương cứng cho bất kỳ ai | `setCompensation` | `:332-334` |
| Thêm dòng phụ cấp / thưởng / trừ | `addItem` | `:1021-1022` |
| Khoá kỳ | `lockPeriod` | `:1074-1075` |
| **Duyệt chi** | `approvePeriod` | `:1096-1098` |
| Đánh dấu đã chi | `markPaid` | `:1116-1117` |
| Ghi nhận đã chuyển tiền từng người | `recordPayout` | `:647` |

Không có dòng nào so `request.staffId()` với `ctx.staffId()`. Kế toán root có hồ sơ Staff
nên là chủ thể lương hợp lệ → **tự đặt lương cứng, tự thêm thưởng, tự duyệt, tự xác nhận
đã nhận**. Có `payroll_audit` ghi thao tác (`:127`), nhưng chỉ chủ trường/kế toán xem
được nhật ký đó (`controllers/PayrollController.java:162-163` cũng `[MANAGER]`) — người
kiểm tra là chính người bị kiểm tra.

- **Ai:** `ACCOUNTANT` gắn ở root. **Cách:** `POST /compensations` cho `staffId` của mình
  → `POST /periods/generate` → `POST /items` thưởng cho mình → `lock` → `approve` → `mark-paid`.
- **Hậu quả:** tiền lương chi sai, phát hiện chỉ khi chủ trường tự đọc `payroll_audit`.
- **Sửa (P0):** `approvePeriod` và `markPaid` chỉ `isRootOwner()`; `setCompensation`/`addItem`
  từ chối khi `subject.id() == ctx.staffId()`.

### S2. 🟠 Kế toán vừa "bấm đã nhận tiền" vừa "đối chiếu"

`FinanceSettings.DEFAULT_CONFIRM_ROLES = [RECEPTION, ACCOUNTANT]` (`models/FinanceSettings.java:24`).
Kế toán xác nhận chứng từ chuyển khoản (`ManualPaymentProofController.java:63-75`), xác nhận
hoá đơn (`PartnerRegistrationController.java:139-150`), rồi cũng chính kế toán xem sổ thu
(`/api/partner/collection/**`, `SecurityConfig.java:224-225`) và xuất VAT. Người ghi sổ và
người soát sổ là một. Chủ trường **có thể** tắt kế toán khỏi `confirmRoles`, nhưng mặc định
là bật. Cùng bản chất với H1 (lễ tân), khác ở chỗ đây là vai trò lẽ ra để soát.

### S3. 🟠 Lễ tân vừa xác nhận tiền vừa huỷ đơn đã xác nhận

`PATCH /api/partner/registrations/{id}/cancel` (`PartnerRegistrationController.java:129-137`)
mở cho `RECEPTION` (chỉ chặn SALES). `cancelConfirmed` thu hồi thẻ chưa quét, rút học viên
khỏi lớp; javadoc `:125-127` ghi *"Refund is NOT handled here — partner accounting decides
separately"*. Hoá đơn và sổ doanh thu giữ nguyên, **không có bản ghi hoàn tiền**. Lễ tân
thu tiền mặt → xác nhận → huỷ → trả tiền (hoặc không) ngoài hệ thống; sổ vẫn ghi doanh thu
đã thu, không ai biết đã hoàn hay chưa. Sửa: huỷ đơn `CONFIRMED` sinh bản ghi `refund_requests`
ở trạng thái chờ chủ trường/kế toán quyết.

### S4. 🟠 Cùng người tạo và duyệt — đã có ở Phần 1

| Vai trò | Tự tạo + tự duyệt | Tham chiếu |
|---|---|---|
| RECEPTION | tạo đơn → duyệt → xác nhận tiền → thẻ | H1 |
| RECEPTION | nạp buổi miễn phí → tự quét | H2 |
| RECEPTION | sinh khoản thu với giảm giá 100% rồi tự xác nhận | H4 |
| HR | tạo tài khoản → dùng tài khoản đó | H5 |
| ACADEMIC/HR | khoá giáo viên mà không ai đối chiếu lịch | H6 |

### S5. 🟡 Không có vai trò chỉ-đọc để kiểm toán

Không `UserRole` nào là "xem tất cả, không sửa gì". Muốn kiểm tra, chủ trường phải tự làm
hoặc cấp `ACCOUNTANT` (có quyền ghi tiền, xem S1/S2). Đã nêu ở P2 của
`ROLE-MAP-REVIEW`, xác nhận lại từ `models/enums/UserRole.java:6-21`.

## 2.2. Quy tắc tự phủ định (hai nơi nói ngược nhau về cùng một việc)

| # | Nơi A nói | Nơi B làm | Mức |
|---|---|---|---|
| C1 | **Kế toán chỉ chủ trường được cấp** — `JobApplicationServiceImpl.java:347-350`: hire ứng viên thành `ACCOUNTANT` ném lỗi nếu `!callerIsOwner` (*"Chỉ chủ trường mới được cấp quyền Kế toán"*) | `StaffServiceImpl.createStaff` (`:50-98`) và `updateStaff` (`:150-162`) **không có** kiểm tra đó — HR tạo/sửa thành ACCOUNTANT tự do (H5). Cùng một ý định, chốt ở một cửa, quên cửa còn lại | 🔴 |
| C2 | **Tạo nhân viên cần `MANAGE_STAFF`** — `StaffServiceImpl.java:52` | Hire qua tuyển dụng tạo Staff + User chỉ cần `MANAGE_RECRUITMENT` (`JobApplicationServiceImpl.java:444-445`), không hỏi `MANAGE_STAFF`. Chi nhánh bị tắt `MANAGE_STAFF` nhưng bật `MANAGE_RECRUITMENT` vẫn tạo được nhân viên | 🟠 |
| C3 | **Lễ tân/kinh doanh chỉ xem lớp và lịch** — `moovpark-web/src/libs/use-role-permissions.ts:40-47` (`VIEW_ONLY_MATRIX`) | `ClassController` (`/api/partner/classes`, nhóm `CORE_SCHOOL_ROUTES`, `SecurityConfig.java:214-215`) và `ScheduleController.java:54` cho `RECEPTION, SALES` đầy đủ POST/PUT/DELETE. Xác nhận **F2** | 🔴 |
| C4 | **Học vụ có menu Bảng giá** — `role-config.ts:736` (`ACADEMIC_MENU`), `role-routes.ts:623` | `TuitionPlanController.java:44` `@PreAuthorize` không có `ACADEMIC` → 403. Xác nhận **F1** | 🟠 |
| C5 | **Mua gói: chỉ CENTER/COMPLEX** — `SubscriptionController.java:97,107` | `PaymentController.java:71-82` `/api/payments/checkout/subscription` không `@PreAuthorize`, `getPartnerId(user)` nhận mọi nhân viên (H12 FO-1) | 🟠 |
| C6 | **Doanh thu: chỉ chủ** — `REVENUE_ROUTES` (`Endpoints.java:342-344`) | `/api/statistics/center/revenue` trong `CHAIN_MANAGEMENT_ROUTES` mở cho `ACADEMIC, RECEPTION` (H11-R3) | 🟠 |
| C7 | **Uỷ quyền chỉ ràng buộc 2 quyền với nhân viên** — `role-routes.ts:326-345` | Backend ràng buộc 8/11 (H3) → web ẩn thiếu menu, nhân viên chi nhánh bấm vào là 403 | 🟡 |
| C8 | **"Service đã scope theo centerId"** — chú thích `SecurityConfig.java:179-180` | `PartnerServiceImpl.getChildPartnersWithStats` (`:275-296`) không nhận caller (H11-R1) | 🔴 |
| C9 | **Chi nhánh gửi thông báo phải chọn lớp của mình** — `NotificationController.java:126-129,141-147` | Học vụ của chính chi nhánh đó không bị ràng (H3) | 🔴 |
| C10 | **GATE_SCANNER là nhân viên có lương** — `PayrollServiceImpl` sinh BASE cho mọi Staff active (`periods/generate`, `PayrollController.java:98-99`) | `PAYROLL_SELF_ROUTES` (`SecurityConfig.java:270-273`) không có `GATE_SCANNER`; app quét cổng không có màn phiếu lương → người này có lương nhưng không xem được phiếu ở đâu | 🟡 |
| C11 | **SALES bị tách khỏi tiền** — `FinanceSettings.java:15-16`, `PartnerRegistrationController.java:178-192` | SALES tạo đơn với `status: PAID` (H1a) và xếp lớp thẳng (H7) | 🟠 |
| C12 | **Bảng tóm tắt cuối `Endpoints.java`** (`:496-525`) tự nhận là nguồn tra cứu | Đã lỗi thời (F6 trong ROLE-MAP) và ở mục `[C]` mô tả `/api/translation-reviews` là "scope theo getEffectivePartnerId" — tên đó chỉ còn trong javadoc `TranslationReviewController.java:31`, hàm thật là `scopePartnerId` fail-open (H12 FO-2) | 🟡 |

## 2.3. Leo thang quyền

| # | Từ | Lên | Đường | Mức | Tham chiếu |
|---|---|---|---|---|---|
| E1 | HR | ACCOUNTANT / HR khác | `createStaff` không giới hạn `role` | 🔴 | H5 |
| E2 | HR | tài khoản kế toán **có sẵn** | đổi email → quên mật khẩu → link về hộp thư HR | 🔴 | H5 |
| E3 | HR | ACCOUNTANT | `updateStaff` đổi `role` của chính mình hoặc người khác | 🔴 | H5 |
| E4 | HR (hire) | HR khác, RECEPTION… | hire ứng viên — chỉ chặn ACCOUNTANT (`JobApplicationServiceImpl.java:347`), không chặn HR tạo HR | 🟠 | mới |
| E5 | Chủ chi nhánh không có `MANAGE_STAFF` | có nhân viên | hire qua `MANAGE_RECRUITMENT` (C2 ở trên) | 🟠 | mới |
| E6 | Nhân viên chi nhánh | quyền của chủ chi nhánh đã bị tắt | `MANAGE_STUDENTS`, `MANAGE_NOTIFICATIONS` không ràng nhân viên | 🔴 | H3 |
| E7 | Nhân viên bất kỳ | hành động của chủ: nâng gói dịch vụ | `/api/payments/checkout/*` | 🟠 | H12 |

**Không tìm thấy** đường leo lên `CENTER/COMPLEX/PARTNER` hay `SYSTEM_*` từ vai trò nhân viên:
`StaffRole` chỉ có 6 giá trị nhân viên (`models/enums/StaffRole.java:8-15`), tạo chi nhánh
cần `requireRootOwner` (`PartnerController.java:393-398`), tạo tenant chỉ `/api/partners/admin/**`
(`SYSTEM_ADMIN_ROUTES`, `Endpoints.java:146`). Trần leo thang = "mọi quyền nhân viên cộng lại".

## 2.4. Đường vòng (chặn cửa chính, đi được cửa khác)

### B1. 🔴 API lễ tân **cũ** `/api/reception/**` — cấp thẻ MoovPass không giá, không hạn mức, không uỷ quyền

`controllers/ReceptionController.java:21-26` — `@RequestMapping("/api/reception")`,
`@PreAuthorize CENTER/COMPLEX/PARTNER/RECEPTION`. Route nằm trong `REGISTRATION_RECEPTION_ROUTES`
(`Endpoints.java:238-246`). **Không file frontend nào còn gọi** (`grep "api/reception"` trong
`moovpark-web`, `moovpark-staff-web` = 0 kết quả) — API chết nhưng vẫn sống ở backend.

`POST /api/reception/moovpass/generate` → `ReceptionServiceImpl.generateMoovPassKey`
(`services/impl/ReceptionServiceImpl.java:158-203`):
```java
MoovPassKey passKey = MoovPassKey.builder()
        ...
        .remainingSessions(request.quantity())   // số buổi = client gửi
        .keyCode(key)
        .build();
moovPassKeyRepository.save(passKey);
```
So với đường chính `MoovPassKeyServiceImpl.generateKeys` (`:196-225`), đường cũ **thiếu toàn bộ**:
`DelegationGuard(MANAGE_MOOVPASS)`, `quotaValidator`, `guardKeyConfigExists` (bắt buộc có
bảng giá), `issuePrice`, ghi sổ doanh thu. Kết quả: thẻ hợp lệ, `quantity` buổi tuỳ ý, không
tiền, không dấu vết ngoài `audit_logs` (không body). Đây là phiên bản nặng hơn của H2.

`POST /api/reception/registrations/save` (`ReceptionController.java:79-88`) nhận thẳng
**entity JPA** `models.RegistrationRequest` (`import` tại `:6`) — tức client gửi được `id`,
`status`, mọi cột. `ReceptionServiceImpl.saveRequest` (`:219-238`) chỉ kiểm học viên/lớp
thuộc phạm vi rồi `registrationRepository.save(request)`. Gửi `id` của đơn có sẵn → JPA merge
**ghi đè** đơn đó (status, studentId, classId…). Mass-assignment trên entity.

- **Sửa (P0):** xoá `ReceptionController` + `ReceptionServiceImpl` (không ai dùng), hoặc ít
  nhất gỡ khỏi `REGISTRATION_RECEPTION_ROUTES` và trả 410.

### B2. 🟠 Đường duyệt đơn thứ hai trong `PartnerController`

`PATCH /api/partners/{partnerId}/registration-requests/{id}/approve|reject`
(`controllers/PartnerController.java:305-330`) — cùng `registrationService.approve/reject`
như đường chính, có `requireInScope`, có `@PreAuthorize` không SALES. Không phải lỗ hổng
mới, nhưng là **hai cửa cho một việc**: mọi chốt thêm sau này ở `PartnerRegistrationController`
(ví dụ `approved_by`, hai người ký — đề xuất H1) phải nhớ áp cả ở đây. Đề xuất gộp về một.

### B3. Các đường vòng đã có ở Phần 1

| Cửa chính bị chặn | Cửa khác đi được | Tham chiếu |
|---|---|---|
| SALES không duyệt đơn | `POST /api/partner/registrations` với `status: PAID` | H1a |
| Học viên vào lớp phải qua đơn + tiền | `bulk-assign`, import Excel cột Lớp | H7 |
| Chỉ chủ xem doanh thu | `/api/statistics/center/revenue` | H11-R3 |
| Chỉ chủ mua gói | `/api/payments/checkout/*` | H12 |
| Uỷ quyền tắt cho chi nhánh | đăng nhập bằng tài khoản nhân viên | H3 |
| Phụ huynh chỉ xem con mình | `GET /api/certificates?partnerId=`, `GET /api/reports/page?partnerId=` | H12 FO-3 |
| Nạp buổi có thu phải qua `finance_settings` | nạp với `amount = null` | H2 |

### B4. Đã kiểm và **không** thấy đường vòng

| Kênh | Kết quả |
|---|---|
| Webhook cổng thanh toán (`/webhook/payos/{partnerId}`, VNPAY, Stripe) | có `verifyWebhook` chữ ký trước khi áp thanh toán (`TuitionPaymentProviderController.java:153-165`); `partnerId` trên path chỉ để chọn credential |
| API public tạo lead, đăng ký sự kiện, gửi đánh giá | chỉ tạo bản ghi chờ, không vào lớp, không tiền |
| Job nền (`TuitionReconciliationJob`, `SubscriptionExpiryJob`) | chỉ đọc lại trạng thái từ cổng / hết hạn gói, không tạo quyền |
| Migration Center (`/api/partner/migration/**`) | `MigrationServiceImpl.requireRootAdmin` (ghi chú `Endpoints.java:187-188`) — chỉ chủ root |
| Đổi trạng thái tenant | chỉ `/api/partners/admin/{id}/status` (`PartnerController.java:447-452`, `SYSTEM_ADMIN_ROUTES`) |

## 2.5. Tổng hợp phát hiện mới của Phần 2

| Mã | Nội dung | Mức | Ưu tiên |
|---|---|---|---|
| S1 | Kế toán root tự ký lương / thưởng / duyệt / chi cho chính mình | 🔴 | P0 |
| B1 | `/api/reception/**` cũ: cấp thẻ không giá không hạn mức; save entity trần | 🔴 | P0 |
| C1 | "Chỉ chủ mới cấp Kế toán" chốt ở hire, quên ở createStaff/updateStaff | 🔴 | P0 (cùng H5) |
| S3 | Huỷ đơn đã thu tiền không sinh bản ghi hoàn tiền | 🟠 | P1 |
| C2 / E5 | Hire không hỏi `MANAGE_STAFF` | 🟠 | P1 |
| C3 | Lớp/lịch "chỉ xem" chỉ có ở web (F2 xác nhận) | 🔴 | P0 |
| C4 | Học vụ có menu bảng giá nhưng 403 (F1 xác nhận) | 🟠 | P2 |
| C10 | GATE_SCANNER có lương nhưng không xem được phiếu | 🟡 | P2 |
| C12 | Bảng tóm tắt `Endpoints.java` sai/lỗi thời | 🟡 | P2 |
| S2 | Kế toán vừa xác nhận tiền vừa soát sổ (mặc định) | 🟠 | P1 — đổi mặc định `confirmRoles = [RECEPTION]` |
| S5 | Không có vai trò kiểm toán chỉ-đọc | 🟡 | P2 |
| B2 | Hai cửa duyệt đơn | 🟡 | P2 |

Đoạn code mẫu cho S1 (`PayrollServiceImpl`):
```java
private CallerContext requireOwnerForApproval(User caller) {
    CallerContext ctx = requireManagerWithPlan(caller);
    if (!ctx.isRootOwner()) {
        throw new ForbiddenException("Duyệt chi và xác nhận đã chi chỉ dành cho chủ trường.");
    }
    return ctx;
}
private void rejectSelf(CallerContext ctx, Subject subject) {
    if (ctx.staffId() != null && subject.type() == PayrollSubjectType.STAFF
            && ctx.staffId().equals(subject.id())) {
        throw new ForbiddenException("Không được tự ký lương hoặc tự thêm dòng lương cho chính mình.");
    }
}
// approvePeriod, markPaid → requireOwnerForApproval; setCompensation, addItem → rejectSelf(ctx, subject)
```

Đoạn code mẫu cho C3 (backend chốt "chỉ xem" cho lớp/lịch):
```java
// ClassController & ScheduleController — mọi POST/PUT/PATCH/DELETE
@PreAuthorize("hasAnyRole('CENTER','COMPLEX','PARTNER','ACADEMIC')")
```

---

# PHẦN 3 — ĐÁNH GIÁ KIẾN TRÚC PHÂN QUYỀN

## 3.1. Có bao nhiêu nguồn sự thật về quyền?

Đếm được **bảy** nơi độc lập, phải tự đồng bộ bằng tay:

| # | Nguồn | Nội dung | Ai đọc nó |
|---|---|---|---|
| 1 | `models/enums/UserRole.java`, `StaffRole.java` | Danh sách vai trò | mọi thứ bên dưới |
| 2 | `security/Endpoints.java` + `security/SecurityConfig.java:161-278` | Nhóm route → danh sách role (gate 2) | Spring Security |
| 3 | `@PreAuthorize` rải trong controller | **198** chú thích, **21** file có liệt kê role cụ thể (gate 3) | Spring Security |
| 4 | Guard trong service: `DelegationGuard`, `FinanceSettings.CONFIGURABLE_ROLES`, `PayrollServiceImpl.requireManager`, `TuitionPlanController.assertCanManagePricing`, `assertCanSettlePayments`, `StudentAccessContext`… | Quy tắc "role X được làm việc Y" viết bằng `if` (gate 4) | từng service |
| 5 | `security/TokenClaimsBuilder.java` | Claim JWT: `role`, `staffRole`, `partnerId`, `isRootNode`, `delegatedCaps`, `rootType`, `planName` | frontend |
| 6 | `moovpark-web/src/libs/role-config.ts` (menu), `role-routes.ts` (route + capability + default route), `use-role-permissions.ts` (view-only), `jwt-utils.ts` (map claim → role web), `types/auth.types.ts` | Quyền theo cách web hiểu | web quản trị |
| 7 | CSDL: `CHECK` constraint trên `user_roles` (Hibernate sinh), `staffs.role`, `partners.delegated_capabilities`, `partners.finance_settings` | Ràng buộc dữ liệu + trạng thái uỷ quyền | Postgres |

Ngoài ra `moovpark-center-web` (8 file) và `moovpark-staff-web` (1 file) cũng có tên vai trò.

**Cái giá khi thêm một vai trò mới** (ví dụ `AUDITOR` chỉ đọc), đếm từ code:

| Phải sửa | Số file | Dẫn chứng |
|---|---|---|
| Enum backend | 2 | `UserRole.java`, `StaffRole.java` |
| Ánh xạ StaffRole → UserRole (viết tay 2 lần) | 2 | `StaffServiceImpl.java:266-275`, `JobApplicationServiceImpl.java:603-612` |
| Route group + SecurityConfig | 2 | `Endpoints.java`, `SecurityConfig.java` |
| `@PreAuthorize` có liệt kê role | 21 | `grep -l "@PreAuthorize(.*RECEPTION"` |
| Guard/logic trong service, DTO, email | ~25 | tổng 52 file backend chứa tên role, trừ enum và các nhóm trên |
| Claim JWT | 1 | `TokenClaimsBuilder.java:72-100` |
| Migration Postgres cho `CHECK` `user_roles` | 1 | tiền lệ: `V20260611_01`, `V20260721_02` — mỗi lần thêm role đều phải có migration này, quên là insert bị từ chối |
| Web quản trị | 5 | `auth.types.ts`, `jwt-utils.ts`, `role-config.ts`, `role-routes.ts`, `use-role-permissions.ts` (+ i18n) |
| Các app khác | ≤ 9 | center-web 8, staff-web 1 |
| **Tổng** | **≈ 65–70 file** | không có compiler nào báo khi sót một chỗ |

Lịch sử đã chứng minh: thêm `ACCOUNTANT` (06/2026) và `SYSTEM_SALES` (07/2026) mỗi lần đều
cần một migration vá `CHECK`; thêm `HR` bị sót khỏi `ChatController` (F5); nhánh chi nhánh
bị sót khỏi `StatisticsController` (H11-R3).

## 3.2. Có bao nhiêu bộ giải quyết phạm vi dữ liệu? Mặc định của từng bộ

Quét định nghĩa hàm `resolve*/scope*/require*InScope/assertCanManage*` trong `controllers/`
và `services/`: **34 hàm** ở **24 file**. Gom theo "nguồn sự thật" chúng dựa vào:

| Nhóm | Hàm | Khi không xác định được người gọi | Đánh giá |
|---|---|---|---|
| **A. `CallerContextService`** (`services/CallerContextService.java:30-56`) | `resolve` → Staff → Partner → **ném 404** | fail-closed | ✅ đây là bộ đúng |
| A' — dùng lại A | `PartnerController.requireInScope`, `MoovPassController.requirePartnerInScope`, `EventController.requirePartnerInScope`, `ScheduleController.assertPartnerInScope`, `CourseDataController.assertPartnerInScope`, `AssignmentController.assertPartnerInScope`, `BannerController.assertWritable`, `WalletController.assertWalletWritable`, `EventRegistrationServiceImpl.callerScope/resolveRequestedScope/assertPartnerInCallerScope`, `AiAdminController`, `PayrollServiceImpl`, `LeadServiceImpl` | fail-closed | ✅ |
| **B. `TemplateScopeResolver`** (`services/TemplateScopeResolver.java:63-105`) — dùng bởi `CertificateController`, `CertificateTemplateController`, `ReportController`, `ReportTemplateController`, `AcademicController` | Partner/Staff/Teacher: đúng. **Principal lạ → `Scope(fallback, null, allBranches=true)`** | **fail-open** với PARENT (H12 FO-3) | 🔴 |
| **C. `ZoneScopeResolver`** (`services/ZoneScopeResolver.java:41-80`) — `TuitionPlanController` | `loadCallerPartner` → không có → ném | fail-closed | ✅ nhưng là bản sao thu nhỏ của A |
| **D. `PartnerScopeResolver`** (`services/PartnerScopeResolver.java:35-48`) | nhận `partnerId` đã tin, chỉ mở rộng ra cây con; `null → List.of()` | fail-closed (không tự xác thực caller — phụ thuộc người gọi) | ✅ nếu caller dùng A trước |
| **E. Resolver tự viết trong controller** — `NotificationController.resolveRootTenantId/resolveBranchId` (`:72-119`), `StatisticsController.resolveRootTenantId` (`:50-78`), `TranslationReviewController.resolvePartnerId/scopePartnerId` (`:151-175`), `PartnerDataDeletionRequestController.resolveRootTenantId` (`:90-94`), `ScheduleController.resolveAppTeacherPartner` (`:479-488`), `StudentController.getAccessContext` (`:232-238`) | Notification: **`.orElse(fallback)`** → client. Statistics: `.orElse(fallback)` + nâng zone staff lên root. TranslationReview: **`catch → null` = xem tất cả**. DataDeletion: `findByUserId` ném → closed. Schedule: closed. Student: cố ý bỏ qua uỷ quyền với nhân viên | **3/6 fail-open** | 🔴 |
| **F. Resolver trong service, không dùng A** — `StudentServiceImpl.resolveScope` (`:80`), `StudentImportServiceImpl.resolveScope` (`:530`), `ReceptionServiceImpl.resolveScope` (`:51`), `RegistrationServiceImpl.resolveRootTenantId` (`:820`), `ClassImportServiceImpl.resolveRootTenantId` (`:359`) | nhận `partnerId` đã tin từ controller; tự leo cây | fail-closed nhưng **5 bản chép** cùng logic "zone → parent" | 🟡 |
| **G. `TenantServiceImpl.assertCanManageTenant/Page`** (`:1007-1051`) | tự tra `SecurityContextHolder`, `null` → so sánh sai → ném | fail-closed | ✅ nhưng lại một cách nữa |
| **H. `ChatMembershipService.rootIdForUser`** (`:561-569`) — dùng bởi `BannerController.assertReadable` | Staff → Owner → Parent → Teacher → **`null`**; caller phải tự kiểm `null` | fail-open nếu caller quên (Banner có kiểm) | 🟡 |
| **I. `PlanQuotaValidator.loadContext`**, `TrialReadOnlyFilter` | leo lên root để tính hạn mức; token lỗi → `null` → **bỏ qua khoá trial** | fail-open **có chủ đích** (không phải authz) | ⚠️ ghi nhận |

Tóm lại: **1 bộ đúng (A) + 8 kiểu khác**, trong đó **2 kiểu fail-open thật (B, E)** và
phần lớn còn lại là bản chép của A với các mức chất lượng khác nhau. Mọi lỗi 🔴 chéo tenant
ở Phần 1–2 đều nằm ở B hoặc E.

## 3.3. Chỗ nào lưu cùng một thông tin ở hai nơi, phải ghi đồng thời?

| # | Nơi 1 | Nơi 2 | Ai giữ đồng bộ | Khi lệch |
|---|---|---|---|---|
| D1 | `staffs.role` (StaffRole, hiển thị) | `user_roles.roles` (UserRole, Spring Security) | `StaffServiceImpl.updateStaff:150-162` ghi cả hai trong một transaction; `JobApplicationServiceImpl` ghi riêng; đã từng lệch → `V20260828_01__sync_staff_and_user_roles.sql` (22 dòng vá dữ liệu) | web hiện menu mới, API trả 403 (chính lý do có migration đó) |
| D2 | `teachers.is_active` | `users.is_active` | `TeacherManagementServiceImpl.syncUserActiveStatus:579-585` | khoá giáo viên nhưng vẫn đăng nhập (hoặc ngược lại) |
| D3 | `staffs.is_active` | `users.is_active` | **không ai** — `StaffServiceImpl.toggleStatus:179-186` chỉ set `staff.active`; đăng nhập web kiểm `staff.isActive` (`AuthServiceImpl.java:185`) nhưng `JwtAuthenticationFilter` **không kiểm** (`:83-95` chỉ so username + hạn) | nhân viên bị khoá vẫn dùng token cũ tới **24h** (`JwtService.java:45`), không có endpoint refresh/revoke |
| D4 | `partners.delegated_capabilities` (DB) | claim `delegatedCaps` trong JWT (`TokenClaimsBuilder.java:88`) | backend đọc DB mỗi request (`DelegationGuard`), web đọc JWT | tắt uỷ quyền → web vẫn hiện menu tới khi đăng nhập lại; ngược lại bật rồi web chưa thấy. Chỉ là UX, backend đúng |
| D5 | `staffs.partner_id` (DB) | claim `partnerId`, `isRootNode` trong JWT | như D4 | chuyển nhân viên sang chi nhánh khác → web vẫn dùng scope cũ tới khi đăng nhập lại; backend (`CallerContextService`) đúng |
| D6 | `users.email` | `staffs.email_fallback` (nhân sự không tài khoản) | `Staff.getEmail()` chọn theo `user != null` (`models/Staff.java:83-85`) | thiết kế có chủ đích, ổn |
| D7 | `teachers.root_tenant_id` (denormalized) | cây `partners.parent_id` | migration V20260514 + `TeacherManagementServiceImpl` | chuyển giáo viên sang tenant khác phải nhớ cập nhật; chưa thấy lệch |
| D8 | `partners.bank_accounts` | `partners.pending_bank_accounts` | luồng duyệt (`BankAccountServiceImpl`) | thiết kế có chủ đích |

Hai cặp đáng lo: **D1** (đã lệch một lần, vẫn còn hai nơi) và **D3** (khoá nhân viên không
có hiệu lực tức thì; kết hợp H5 — HR khoá kế toán, kế toán vẫn làm việc cả ngày).

## 3.4. Test hiện có phủ được bao nhiêu phần của phân quyền?

**Backend** (`moovpark-backend/src/test`, 75 file test, chỉ 2 file dùng Spring context):

| File | Số `@Test` | Phủ gì |
|---|---|---|
| `controllers/RoleAuthorizationInvariantTest.java` | 10 | Đọc **annotation bằng reflection**: `ReportTemplateController` ghi phải có `@PreAuthorize` đúng chuỗi; `LEAD_ROUTES` không nằm trong `STAFF_ROUTES`; vài nhóm route nhạy cảm không lọt vào nhóm rộng. **Không gửi request nào**, không kiểm `SecurityConfig` thật |
| `services/impl/StudentServiceImplAccessTest.java` | 2 | `StudentAccessContext` bỏ qua uỷ quyền với nhân viên — tức là **pin hành vi E6/H3** như mong muốn |
| `services/impl/MoovPassAuthorizationScopeTest.java` | 2 | scope MoovPass |
| `services/impl/EventRegistrationServiceImplScopeTest.java` | 4 | `assertPartnerInCallerScope` |
| `services/impl/LeadServiceImplScopeTest.java` | 7 | scope lead |
| `services/impl/FinanceSettingsServiceImplTest.java` | 6 | `confirmRoles` |
| `services/impl/StaffServiceImplRoleSyncTest.java` | 1 | D1 — `staffs.role` ↔ `user_roles` |
| `services/AppIdentityGuardTest.java` | 2 | app identity |

Tổng **34 test** cho phân quyền, tất cả là unit test với mock. **Không có test nào**:
- gọi qua `SecurityConfig` thật (`MockMvc` + `springSecurity()`) → toàn bộ tầng route
  (`Endpoints.java`, thứ tự `requestMatchers`, `anyRequest().authenticated()`) **không có test**;
- cho `DelegationGuard` với từng capability (H3 không thể bắt được);
- cho `TemplateScopeResolver` nhánh "unknown principal" (H12 FO-3);
- cho `NotificationController`, `StatisticsController`, `TranslationReviewController`,
  `PartnerController.getChildPartnersWithStats` (H11, H12 — **0 test**);
- cho `PayrollServiceImpl.requireManager` (S1), `StaffServiceImpl.createStaff` giới hạn role (H5);
- kiểu "ma trận": *mọi endpoint × mọi role → 200/403 như bảng khai báo*.

**Web:** `scripts/verify-role-permissions.ts` (chạy `npm run verify:role-permissions`) so
menu ↔ route **trong cùng frontend** và pin vài regression. Không so với backend → F1, C7
không bắt được.

**Kết luận:** test phủ khoảng **10 điểm lẻ** ở tầng service; **0%** ở tầng route và **0%**
kiểu contract. Mọi phát hiện 🔴 của vòng này đều nằm ở vùng không có test.

---

# PHẦN 4 — ĐỀ XUẤT NÂNG CẤP

## 4.1. Bảng ưu tiên

Công sức: S ≤ 1 ngày · M ≤ 1 tuần · L > 1 tuần. Code mẫu: mục có "→ H*/S*" đã có sẵn ở
phần tương ứng; mục mới có code ngay dưới bảng.

### P0 — rò rỉ dữ liệu / tiền, sửa ngay

| # | Việc | Vấn đề nó giải quyết | File | CS | Rủi ro khi làm |
|---|---|---|---|---|---|
| P0-1 | `NotificationController` bỏ resolver riêng, dùng `CallerContextService` | H3 (broadcast toàn tenant), H11-R2 (đọc chéo tenant) | `controllers/NotificationController.java:72-119` | S | Teacher/Parent dùng `/api/app/notifications` — giữ nhánh riêng cho 2 role này; test tay app trước khi merge |
| P0-2 | `center/sub-partners` kiểm `isRootOwner && partnerId == centerId` | H11-R1 | `PartnerController.java:456-460` | S | web `partner-management.service.ts:10` gọi với `centerId` = chính mình → không vỡ |
| P0-3 | `TranslationReviewController.scopePartnerId` bỏ `catch → null`; chỉ SYSTEM_ADMIN mới `null` | H12 FO-2 (F4) | `TranslationReviewController.java:151-175` | S | không |
| P0-4 | `TemplateScopeResolver` nhánh 4 ném `Forbidden` | H12 FO-3 (F3 với PARENT) | `services/TemplateScopeResolver.java:104-105` | S | SYSTEM_ADMIN đang dùng đường này? → thêm nhánh tường minh `if roles.contains(SYSTEM_ADMIN)` |
| P0-5 | `GET /api/reports`, `/api/reports/page`, `GET /api/certificates*` đưa vào nhóm route staff+TEACHER | H12 FO-3 | `Endpoints.java`, `ReportController.java:92-108` | S | family-web đã dùng `/api/app/**` — kiểm `moovpark-family-web/src/lib/api/repositories.ts` không còn gọi đường web |
| P0-6 | Xoá `ReceptionController` + `ReceptionServiceImpl` (0 client) | B1 | `controllers/ReceptionController.java`, `services/impl/ReceptionServiceImpl.java`, `Endpoints.java:241` | S | nếu có client ngoài repo → trả 410 một sprint rồi xoá |
| P0-7 | HR: danh sách role được gán (`HR_ASSIGNABLE`), cấm tự sửa mình, đổi email phải xác minh | H5, C1 | `StaffServiceImpl.java:50,128,139`, `JobApplicationServiceImpl.java:347` | M | HR đang tạo kế toán hợp lệ? → chuyển việc đó cho chủ trường; thông báo trước |
| P0-8 | Kế toán không tự ký/thưởng/duyệt/chi cho mình; `approve`+`markPaid` chỉ chủ | S1 | `PayrollServiceImpl.java:332,1021,1096,1116` | S | trung tâm không có chủ "online" thường xuyên → cho phép cấu hình `payrollApproverRoles` giống `finance_settings` |
| P0-9 | Bỏ `status` khỏi DTO tạo đơn; ép `PENDING` | H1a, C11 | `dto/request/RegistrationRequest.java:11`, `RegistrationServiceImpl.java:231` | S | web có gửi `status`? (`grep status` trong form đăng ký) — nếu có, bỏ ở FE cùng lúc |
| P0-10 | Nạp buổi miễn phí: qua `assertCanConfirmPayments` + bắt buộc lý do; bảng `moov_pass_session_adjustments`; trần `sessions` lúc confirm | H2 | `MoovPassKeyController.java:102-105`, `MoovPassKeyServiceImpl.java:452`, migration mới | M | không |
| P0-11 | Trần giảm giá + bắt buộc lý do | H4 | `TuitionChargeServiceImpl.java:118-123`, `MoovPassTopUpServiceImpl.java:284-289`, `FinanceSettings.java` | S | chọn trần mặc định (đề xuất 20%) — chủ trường chỉnh được |
| P0-12 | `bulk-assign` + import cột Lớp: chặn SALES/RECEPTION | H7 | `StudentController.java:213-220,165-176` | S | lễ tân đang xếp lớp bằng bulk-assign? → đi qua đơn |
| P0-13 | `ClassController`, `ScheduleController` ghi: bỏ RECEPTION/SALES | C3 (F2) | 2 controller, `Endpoints.java:181-189` | S | web đã view-only nên không đổi UX |
| P0-14 | `ReportController` ghi báo cáo gọi `assertDelegated(MANAGE_REPORTS)` | H3 | `ReportController.java:161-204` | S | không |

### P1 — nợ kỹ thuật sẽ tiếp tục đẻ lỗi

| # | Việc | Vấn đề | File | CS | Rủi ro |
|---|---|---|---|---|---|
| P1-1 | `anyRequest().denyAll()`; liệt kê tường minh app/parent/teacher routes | H12 FO-1 | `SecurityConfig.java:278`, `Endpoints.java` | M | chắc chắn sót vài route lúc đầu → làm sau khi có contract test (P1-2), bật ở staging trước |
| P1-2 | **Contract test** ma trận endpoint × role (xem 4.2) | 3.4 | `src/test/.../security/` mới | M | thời gian CI tăng ~1–2 phút |
| P1-3 | Xoá resolver E/F; mọi controller đi qua `CallerContextService`; ArchUnit cấm `partnerRepository.findByUserId` trong `controllers/` | 3.2 | 24 file | L | hồi quy nhiều chỗ → làm theo lô, mỗi lô có contract test chạy trước/sau |
| P1-4 | `JwtAuthenticationFilter` kiểm `userDetails.isEnabled()` và `staff.isActive`; `toggleStatus` staff sync `users.is_active` | D3 | `JwtAuthenticationFilter.java:83-95`, `StaffServiceImpl.java:179-186` | S | thêm 1 query/request (đã có `loadUserByUsername`, chỉ thêm staff) |
| P1-5 | `MANAGE_STUDENTS` quyết định rõ (áp nhân viên hay ghi là ngoại lệ); web `STAFF_SCOPED_CAPABILITIES` = 8 | H3, C7 | `StudentController.java:237`, `role-routes.ts:342-345` | S | nếu áp nhân viên: chi nhánh chưa được uỷ quyền mất màn học viên → root phải bật trước |
| P1-6 | `/api/statistics/center/revenue` → `REVENUE_ROUTES`; Statistics không nâng zone staff lên root | H11-R3, C6 | `Endpoints.java`, `StatisticsController.java:55-60` | S | dashboard lễ tân đang dùng số root? kiểm `statistics.service.ts` |
| P1-7 | `/api/payments/checkout/**` chỉ chủ | C5 | `PaymentController.java` | S | không |
| P1-8 | Hire kiểm `MANAGE_STAFF`; HR không hire HR | C2, E4, E5 | `JobApplicationServiceImpl.java:322-350` | S | không |
| P1-9 | Huỷ đơn `CONFIRMED` sinh `refund_request` chờ duyệt | S3 | `RegistrationServiceImpl.cancelConfirmed` + migration | M | không |
| P1-10 | `AuditLogFilter` ghi body cho route tài chính + ghi cả `reset-password` không JWT | H1, H5 | `security/AuditLogFilter.java` | S | dung lượng log; mask mật khẩu/ảnh |
| P1-11 | Khoá giáo viên kiểm lịch tương lai; xếp lịch từ chối giáo viên inactive | H6 | `TeacherManagementServiceImpl.java:157-168`, `ScheduleServiceImpl.java:83` | S | không |
| P1-12 | Mặc định `confirmRoles = [RECEPTION]`; kế toán chỉ soát | S2 | `FinanceSettings.java:24` | S | trung tâm nhỏ chỉ có kế toán thu tiền → họ tự bật lại |
| P1-13 | GATE_SCANNER xem phiếu lương trên staff-web; dashboard quét giới hạn "của mình" | C10, H10 | `SecurityConfig.java:271-273`, `MoovPassController.java:181-198`, staff-web | S | không |

### P2 — nâng cấp kiến trúc, làm khi có nhịp

| # | Việc | Vấn đề | CS |
|---|---|---|---|
| P2-1 | Một nguồn sự thật cho phân quyền (4.2) | 3.1, G1 | L |
| P2-2 | Bỏ `staffs.role`, suy từ `user_roles` (hoặc ngược lại) | D1 | M |
| P2-3 | Vai trò `AUDITOR` chỉ đọc + uỷ quyền tạm thời có hạn (`delegations` bảng riêng: from, to, capability, expires_at) | S5, P2 của review | M |
| P2-4 | Dual control cho: xoá tenant, đổi bảng giá gói, đổi STK root, duyệt chi lương | SYSTEM_ADMIN/chủ một mình | M |
| P2-5 | Endpoint đọc hồ sơ rút gọn cho kế toán | H8 | S |
| P2-6 | Cập nhật `docs/ROLE-MAP.md` C2/D6/D12/E4 và xoá bảng tóm tắt cuối `Endpoints.java` (thay bằng file sinh tự động) | H9, H10, C12, F6 | S |

### Code mẫu cho các mục P0/P1 chưa có ở phần trước

**P0-4 — `TemplateScopeResolver`**
```java
// 4. Không phải Partner/Staff/Teacher → không có phạm vi. SYSTEM_ADMIN đi cửa riêng.
if (user.getRoles().contains(UserRole.SYSTEM_ADMIN)) {
    return new Scope(fallbackPartnerId, null, true);
}
throw new ForbiddenException("Tài khoản này không thuộc trung tâm nào.");
```

**P0-5 — `Endpoints.java`**
```java
/** Báo cáo + chứng chỉ bản web: nhân sự tenant và giáo viên. Phụ huynh đi /api/app/**. */
public static final String[] REPORT_CERT_WEB_ROUTES = {
        "/api/reports", "/api/reports/page", "/api/reports/*",
        "/api/certificates", "/api/certificates/all", "/api/certificates/search",
};
// SecurityConfig, đặt TRƯỚC anyRequest():
.requestMatchers(Endpoints.REPORT_CERT_WEB_ROUTES)
        .hasAnyRole("CENTER","COMPLEX","PARTNER","ACADEMIC","TEACHER")
```

**P1-1 — `SecurityConfig`**
```java
// Mọi route không khai báo → từ chối. Không còn "đăng nhập là được".
.anyRequest().denyAll())
```
Kèm route app tường minh: `MOBILE_APP_ROUTES` đã có; bổ sung `/api/academy/**`
(`authenticated`), `/api/training-materials/**` GET, `/api/support/chat/**`.

**P1-4 — `JwtAuthenticationFilter`**
```java
UserDetails userDetails = userDetailsService.loadUserByUsername(username);
if (jwtService.isTokenValid(jwt, userDetails) && userDetails.isEnabled()
        && staffRepository.findByUserId(((User) userDetails).getId())
                .map(Staff::isActive).orElse(true)) {
    ...
}
```

**P1-3 — ArchUnit**
```java
@ArchTest
static final ArchRule controllersMustNotResolveScopeThemselves =
    noClasses().that().resideInAPackage("..controllers..")
        .should().callMethod(PartnerRepository.class, "findByUserId", Integer.class)
        .orShould().callMethod(StaffRepository.class, "findByUserId", Integer.class)
        .because("Phạm vi dữ liệu chỉ được suy từ CallerContextService (fail-closed).");
```

## 4.2. Phương án "một nguồn sự thật cho phân quyền"

### Khai ở đâu

Một file khai báo ở backend, dạng dữ liệu (không phải code rải), ví dụ
`src/main/resources/authz/permissions.yaml`:

```yaml
roles:
  RECEPTION:
    permissions: [student.read, student.write, registration.read, registration.write,
                  registration.approve, payment.confirm, moovpass.issue, moovpass.topup,
                  moovpass.scan, class.read, schedule.read, tuition_plan.read, ...]
  ACADEMIC:
    permissions: [class.write, schedule.write, program.write, teacher.write, report.write, ...]
  AUDITOR:
    permissions: [ "*.read" ]

capabilities:                      # uỷ quyền chi nhánh: permission nào cần root bật
  MANAGE_STUDENTS:   [student.write]
  MANAGE_MOOVPASS:   [moovpass.*]
  MANAGE_REPORTS:    [report.write, report_template.write]
  ...

separation_of_duties:              # hai permission không được cùng một người dùng trên một bản ghi
  - [registration.create, payment.confirm]
  - [payroll.item.write, payroll.approve]

routes:                            # endpoint → permission (thay Endpoints.java + @PreAuthorize)
  "POST /api/partner/registrations":            registration.write
  "PATCH /api/partner/registrations/*/approve": registration.approve
  "POST /api/partner/registrations/confirm-invoice": payment.confirm
  "GET /api/partners/center/sub-partners":      branch.read     # scope: root_owner
  ...
menus:                             # màn hình web → permission cần có
  "/admin/students":  student.read
  "/admin/reports":   report.read
```

Backend:
- Một `PermissionRegistry` nạp YAML lúc khởi động, sinh `GrantedAuthority` =
  permission (không còn `ROLE_RECEPTION` trong `@PreAuthorize`).
- Một `AuthorizationFilter` duy nhất map `method + path` → permission → kiểm
  `authorities` + `DelegationGuard` (capability) + `CallerContext` (scope). `Endpoints.java`,
  `SecurityConfig` route rules và 198 `@PreAuthorize` được thay bằng bảng `routes`.
- `CallerContextService` là **resolver duy nhất**; `TemplateScopeResolver`,
  `ZoneScopeResolver` trở thành hàm tiện ích nhận `CallerContext` làm đầu vào, không tự
  tra user nữa.
- Kiểm SoD ở tầng service bằng annotation `@RequiresDifferentActor(from = "createdBy")`.

### Sinh ra frontend thế nào

- Bước build backend chạy `AuthzExportTask` → `authz.generated.json` gồm: `roles→permissions`,
  `capabilities→permissions`, `menus→permission`, `defaultRoute`. Publish thành package nội
  bộ (hoặc copy vào `moovpark-web/src/generated/authz.json` qua CI).
- Web: `role-config.ts`/`role-routes.ts` chỉ còn phần **trình bày** (icon, label). Phần
  "ai thấy gì" đọc từ JSON: `hasRouteAccess(pathname) = user.permissions ⊇ menus[pathname]`.
- JWT mang `permissions` đã tính sẵn cho persona (đã trừ capability chưa bật, đã xét
  root/branch) → hết chuyện D4/D5 phải suy ở web, hết `STAFF_SCOPED_CAPABILITIES`.

### Test tự động kiểm ra sao

1. **Contract test sinh từ bảng `routes`** (P1-2): với mỗi route × mỗi role (14 role + 4
   persona chi nhánh/root × có/không capability), dựng `MockMvc` với `springSecurity()`,
   gửi request tối thiểu, so mã trả về với kỳ vọng suy từ YAML. Route có trong controller
   mà không có trong YAML → test **fail** (bắt route mồ côi như `/api/reception/**`,
   `center/sub-partners`).
2. **Test scope chéo tenant**: hai tenant seed, mỗi endpoint đọc gọi với `partnerId` của
   tenant kia → phải 403/404. Sinh tự động từ danh sách tham số `partnerId|centerId|…`
   (chính script quét ở H11).
3. **Test SoD**: từ bảng `separation_of_duties`, tạo bản ghi bằng user A, thử bước hai
   bằng cùng A → 403.
4. **Web**: `verify-role-permissions.ts` đổi thành so `menus` trong JSON với route thật
   trong `app/admin/**` — không còn hai danh sách tay.
5. **ArchUnit**: controller không gọi repository tra user; service không tự đọc
   `SecurityContextHolder`.

### Lộ trình chuyển đổi không làm sập hệ thống

| Giai đoạn | Việc | Điều kiện qua |
|---|---|---|
| 0 (tuần 1) | Vá P0 bằng cách hiện tại (14 mục, toàn S/M). Viết contract test **cho hành vi hiện tại** — mục đích là chụp ảnh, không phải sửa | test xanh trên `main` |
| 1 (tuần 2–3) | Tạo `permissions.yaml` **mô tả lại đúng** những gì đang có (role → permission, route → permission). Chạy contract test từ YAML **song song** với test chụp ảnh → hai bộ phải cho cùng kết quả. Chỗ lệch = lỗi có sẵn, quyết định từng cái | hai bộ test trùng nhau 100% |
| 2 (tuần 4–5) | `AuthorizationFilter` mới chạy ở chế độ **shadow**: tính quyết định, so với quyết định của Spring Security cũ, chỉ log khi khác nhau. Không chặn gì | 1 tuần production không có log lệch |
| 3 (tuần 6) | Bật filter mới, đặt `anyRequest().denyAll()`. Giữ `@PreAuthorize` cũ thêm một sprint như lưới đôi | contract test xanh, không tăng 403 bất thường trong `audit_logs` |
| 4 (tuần 7–8) | Xoá `@PreAuthorize` và `Endpoints.java` nhóm route; gộp resolver về `CallerContextService` theo từng lô controller (mỗi lô có test chéo tenant chạy trước/sau) | ArchUnit xanh |
| 5 (tuần 9) | Sinh `authz.generated.json`, web đọc JSON; xoá `ROLE_ALLOWED_ROUTES`, `STAFF_SCOPED_CAPABILITIES`; JWT mang `permissions` | `verify-role-permissions` mới xanh; đăng nhập lại toàn bộ (token cũ không có claim) |
| 6 (sau) | Thêm `AUDITOR`, uỷ quyền tạm thời, dual control — lúc này chỉ là thêm dòng YAML + một service | — |

Nguyên tắc xuyên suốt: **không giai đoạn nào vừa đổi cơ chế vừa đổi hành vi**. Giai đoạn
1–3 giữ nguyên hành vi (kể cả lỗi chưa vá), chỉ đổi cách quyết định; sửa hành vi là commit
riêng, mỗi commit đổi một dòng YAML và một dòng test kỳ vọng.
