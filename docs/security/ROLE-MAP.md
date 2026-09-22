# Bản đồ phân quyền MoovPark

**Ngày lập:** 19/09/2026 · **Nguồn:** đọc trực tiếp mã nguồn trong `D:\moovpark`

> **Đọc tài liệu này thế nào**
> Mỗi khẳng định đều kèm đường dẫn file (và số dòng nếu có) để bạn hoặc lập trình viên
> kiểm chứng lại. Chỗ nào mã nguồn không nói rõ, tài liệu ghi
> "⚠️ Chưa xác định được từ code" chứ không đoán.
>
> **Thuật ngữ tối thiểu**
> - **Role (vai trò):** nhãn gắn vào tài khoản, quyết định vào được màn hình/API nào.
> - **Tenant (đơn vị thuê):** một trung tâm/tổ hợp khách hàng của MoovPark.
> - **Root / Chi nhánh:** "root" là trung tâm mẹ, "chi nhánh" là cơ sở con trực thuộc.
> - **Endpoint (API):** một địa chỉ mà phần mềm gọi để lấy/ghi dữ liệu, ví dụ `/api/partner/students`.
> - **JWT (token):** tấm vé điện tử cấp lúc đăng nhập, bên trong có ghi sẵn vai trò và tenant.

---

## 0. Hệ thống hiểu "quyền" theo 3 trục

Quyền của một người trong MoovPark **không** chỉ là vai trò. Nó là kết hợp của ba thứ:

| Trục | Câu hỏi nó trả lời | Khai báo ở đâu |
|---|---|---|
| **1. Vai trò (role)** | Bạn là ai? | `models/enums/UserRole.java:6-21` (14 vai trò) và `models/enums/StaffRole.java:8-15` (6 loại nhân viên) |
| **2. Phạm vi (scope)** | Bạn được nhìn dữ liệu của ai? | `services/CallerContext.java:22-50`, `services/CallerContextService.java:30-56` |
| **3. Uỷ quyền (capability)** | Trung tâm mẹ mở thêm gì cho chi nhánh? | `models/enums/DelegatedCapability.java:18-64` (11 quyền) |

### Trục 2 — Phạm vi: bốn "chân dung" người dùng trong một trung tâm

`services/CallerContext.java:11-15` mô tả rất gọn: hai trục nhân nhau ra bốn chân dung.

| | Ở **trung tâm mẹ** (`isRootNode = true`) | Ở **chi nhánh** (`isRootNode = false`) |
|---|---|---|
| **Là chủ** (`isOwner = true`) | Chủ trung tâm — thấy toàn cây | Chủ chi nhánh — chỉ thấy chi nhánh mình |
| **Là nhân viên** (`isOwner = false`) | Nhân viên cấp trung tâm | Nhân viên cấp chi nhánh |

Cùng một vai trò "Lễ tân" nhưng đứng ở chi nhánh sẽ thấy ít dữ liệu hơn lễ tân đứng ở
trung tâm mẹ. Mọi truy vấn dữ liệu đều lọc theo `partnerId` của người gọi và các con của nó
(`CallerContext.java:17-20`).

### Trục 3 — Uỷ quyền: 11 quyền trung tâm mẹ có thể "mở" cho chi nhánh

Nguồn: `models/enums/DelegatedCapability.java`. Trung tâm mẹ **luôn có đủ** 11 quyền này;
danh sách chỉ có ý nghĩa với chi nhánh con (`services/DelegationGuard.java:43-58`).

| Mã | Tên tiếng Việt trong code | Mở ra màn hình nào (frontend) |
|---|---|---|
| `MANAGE_STAFF` | Quản lý nhân viên | `/admin/staff` |
| `MANAGE_MOOVPASS` | Quản lý MoovPass | `/admin/moovpass`, `/admin/scan` |
| `MANAGE_CERTIFICATES` | Cấp chứng chỉ | `/admin/certificates` |
| `MANAGE_CERTIFICATE_TEMPLATES` | Quản lý mẫu chứng chỉ | (không có route riêng — chỉ mở nút thao tác) |
| `MANAGE_REPORTS` | Quản lý báo cáo | `/admin/reports` |
| `MANAGE_STUDENTS` | Quản lý học viên | `/admin/students` |
| `MANAGE_BANK_ACCOUNTS` | Quản lý tài khoản ngân hàng | `/admin/bank-accounts` |
| `MANAGE_PAYMENT_PROVIDER` | Kết nối cổng thanh toán | `/admin/payment-provider` |
| `MANAGE_RECRUITMENT` | Quản lý tuyển dụng | `/admin/recruitment` |
| `PREPARE_BRANCH_PAYROLL` | Chuẩn bị dữ liệu lương chi nhánh | `/admin/payroll-prepare` |
| `MANAGE_NOTIFICATIONS` | Quản lý thông báo | `/admin/notifications` |

Bảng ánh xạ quyền → màn hình: `moovpark-web/src/libs/role-routes.ts:278-293`.

### Bốn cổng chặn nối tiếp nhau

Một yêu cầu (request) phải qua đủ bốn cổng mới chạm được dữ liệu:

1. **Cổng đăng nhập** — kênh nào được cấp token cho vai trò nào (`services/impl/AuthServiceImpl.java:42-235`).
2. **Cổng đường dẫn** — chặn theo địa chỉ API, khai báo tập trung tại
   `security/SecurityConfig.java:161-278` + `security/Endpoints.java`.
3. **Cổng từng hàm** — chú thích `@PreAuthorize` trên từng API, dùng khi các hàm trong
   cùng một nhóm có quyền khác nhau (ví dụ `controllers/NotificationController.java:45` vs `:130` vs `:323`).
4. **Cổng nghiệp vụ** — kiểm tra sâu trong tầng service: đúng tenant không, đã được uỷ quyền
   chưa, có đúng là con mình không… (`DelegationGuard`, `TemplateScopeResolver`, `InvestmentAccessGuard`,
   `FinanceSettingsServiceImpl`…).

> Phần ẩn/hiện menu trên web **chỉ là trải nghiệm người dùng**, không phải bảo mật.
> Chốt thật luôn nằm ở backend — điều này được ghi rõ trong `role-routes.ts:129` và
> `services/DelegationGuard.java:21-24`.

### Năm "cổng đăng nhập" tách biệt hoàn toàn

`security/SecurityConfig.java` dựng **4 dây chuyền bảo mật riêng**, mỗi dây tra cứu tài khoản
ở một bảng khác nhau — nghĩa là 4 nhóm người dùng này không dùng chung kho tài khoản:

| Dây chuyền | Đường dẫn | Bảng tài khoản | Vai trò | File |
|---|---|---|---|---|
| Portal nhà đầu tư | `/api/portal/**` | `investments` | `INVESTOR` | `SecurityConfig.java:43-68`, `config/AppConfig.java:160-169` |
| Đối tác giới thiệu | `/api/affiliate/**` | `affiliate_accounts` | `AFFILIATE` | `SecurityConfig.java:82-104`, `AppConfig.java:171-197` |
| Ứng viên tuyển dụng | `/api/talent/**` | `talent_profiles` | `TALENT` | `SecurityConfig.java:116-138`, `AppConfig.java:199-220` |
| Toàn bộ phần còn lại | mọi đường khác | `users` | 14 vai trò `UserRole` | `SecurityConfig.java:140-293` |

---

## A. Sơ đồ cây phân cấp vai trò

```mermaid
graph TD
    subgraph SYS["NỀN TẢNG MOOVPARK — nhân sự của chính MoovPark"]
        SA["SYSTEM_ADMIN<br/>Quản trị viên hệ thống<br/>toàn quyền nền tảng"]
        SAC["SYSTEM_ACCOUNTANT<br/>Kế toán hệ thống<br/>hoá đơn + doanh thu nền tảng"]
        SS["SYSTEM_SALES<br/>Sales hệ thống<br/>hồ sơ nhượng quyền"]
        SA --> SAC
        SA --> SS
    end

    subgraph TENANT["KHÁCH HÀNG — mỗi trung tâm là một cây riêng"]
        CX["COMPLEX<br/>Chủ tổ hợp<br/>root, có trang web riêng"]
        CT["CENTER<br/>Chủ trung tâm<br/>root, không có trang web riêng"]
        PN["PARTNER<br/>Chủ chi nhánh / khu<br/>bắt buộc có cha"]

        CX --> PN
        CT --> PN

        RC["RECEPTION — Lễ tân"]
        AC["ACADEMIC — Học vụ"]
        SL["SALES — Kinh doanh"]
        AT["ACCOUNTANT — Kế toán"]
        HR["HR — Nhân sự"]
        GS["GATE_SCANNER — Nhân viên quét cổng"]

        CX --> RC
        CX --> AC
        CX --> SL
        CX --> AT
        CX --> HR
        CX --> GS
        CT --> RC
        CT --> AC
        CT --> SL
        CT --> AT
        CT --> HR
        CT --> GS
        PN -.->|"chỉ khi root uỷ quyền<br/>MANAGE_STAFF"| RC
    end

    subgraph APP["NGƯỜI DÙNG ỨNG DỤNG — chỉ đăng nhập app/PWA"]
        TC["TEACHER — Giáo viên"]
        PR["PARENT — Phụ huynh"]
    end

    CX --> TC
    CT --> TC
    TC --> PR

    subgraph EXT["CỔNG RIÊNG — kho tài khoản tách biệt"]
        IV["INVESTOR<br/>Nhà đầu tư / bên xin nhượng quyền"]
        AF["AFFILIATE<br/>KOL giới thiệu khách"]
        TL["TALENT<br/>Ứng viên xin việc"]
    end

    SA -.->|"duyệt hồ sơ"| IV
    SS -.->|"phụ trách theo quốc gia"| IV
    SA -.->|"duyệt + chi hoa hồng"| AF
    HR -.->|"nhận hồ sơ, phỏng vấn, tuyển"| TL

    classDef sys fill:#1e3a8a,stroke:#1e40af,color:#fff
    classDef root fill:#065f46,stroke:#047857,color:#fff
    classDef staff fill:#78350f,stroke:#92400e,color:#fff
    classDef app fill:#581c87,stroke:#6b21a8,color:#fff
    classDef ext fill:#7f1d1d,stroke:#991b1b,color:#fff
    class SA,SAC,SS sys
    class CX,CT,PN root
    class RC,AC,SL,AT,HR,GS staff
    class TC,PR app
    class IV,AF,TL ext
```

**Cách đọc sơ đồ**

- Mũi tên liền = quan hệ quản lý trực tiếp (bên trên tạo/khoá/sửa tài khoản bên dưới).
- Mũi tên đứt = quan hệ xử lý nghiệp vụ, không phải quản lý tài khoản.
- `PARTNER` (chi nhánh) **bắt buộc** có cha là `CENTER` hoặc `COMPLEX`
  (`libs/role-config.ts:553-558`; backend `models/enums/PartnerType.java:6-11`).
- `GATE_SCANNER` là nhân viên của trung tâm nhưng **không đăng nhập được web quản trị** —
  xem cảnh báo ở mục F và `services/impl/AuthServiceImpl.java:189-192`.
- `TEACHER → PARENT`: giáo viên không "quản lý" phụ huynh, nhưng là người chấm điểm,
  điểm danh, viết nhận xét cho con của họ.

**Ba loại tenant** (`models/enums/PartnerType.java`): `CENTER`, `COMPLEX`, `PARTNER`, `MOOVPASS`.
Riêng `MOOVPASS` chỉ là *phân loại đối tác*, khi tạo tài khoản vẫn được gán vai trò
`UserRole.PARTNER` (`services/impl/PartnerServiceImpl.java:1011-1025`).

---

## B. Sơ đồ cây: Vai trò → nhóm chức năng → chức năng chi tiết

> Tách làm 4 sơ đồ theo nhóm người dùng. Gộp 17 vai trò vào một sơ đồ sẽ không đọc nổi.

### B1. Nhân sự nền tảng MoovPark

```mermaid
mindmap
  root(("Nội bộ MoovPark"))
    SYSTEM_ADMIN
      ["Khách hàng"]
        ["Tổ hợp / Complex"]
        ["Trung tâm / Center"]
        ["Chi nhánh / Partner"]
        ["Kho giáo viên toàn hệ thống"]
      ["Phễu mở rộng"]
        ["Hồ sơ xin nhượng quyền"]
        ["Lịch hẹn gặp"]
        ["Lead từ trang tuyển dụng"]
      ["Nhân sự nền tảng"]
        ["Tạo kế toán hệ thống"]
        ["Tạo sales hệ thống"]
        ["Phân lãnh thổ theo quốc gia"]
      ["Hệ thống"]
        ["Cấu hình khoá MoovPass"]
        ["Hộp thư hỗ trợ trung tâm"]
        ["Nhật ký thao tác toàn hệ thống"]
        ["Duyệt bản dịch"]
        ["Soạn khoá học Academy"]
        ["Kho tri thức Moov AI toàn cầu"]
      ["Giá và tiền"]
        ["Doanh thu nền tảng"]
        ["Bảng giá gói dịch vụ"]
        ["Mã khuyến mãi"]
        ["Chương trình giới thiệu"]
        ["Phí nhượng quyền"]
        ["Hạn mức từng gói"]
        ["Hoá đơn gói dịch vụ"]
    SYSTEM_ACCOUNTANT
      ["Tài chính"]
        ["Hoá đơn gói dịch vụ"]
        ["Doanh thu nền tảng"]
      ["Đầu tư"]
        ["Xem hồ sơ nhượng quyền"]
        ["Duyệt tài chính, thu tiền"]
    SYSTEM_SALES
      ["Đầu tư"]
        ["Xem hồ sơ nhượng quyền"]
        ["Đàm phán, khởi tạo tenant"]
```

### B2. Chủ trung tâm và chủ chi nhánh

```mermaid
mindmap
  root(("Chủ tenant"))
    COMPLEX_va_CENTER
      ["Quản lý chuỗi"]
        ["Chi nhánh / Khu"]
        ["Kho giáo viên"]
        ["Học viên"]
        ["Nhân viên"]
        ["Tuyển dụng"]
      ["Dịch vụ dùng chung"]
        ["MoovPass: cấu hình thẻ, lịch sử quét"]
        ["Hộp thư: đơn khách, tư vấn, đăng ký sự kiện"]
        ["Sự kiện"]
        ["Banner quảng cáo"]
        ["Moov AI: kho tri thức, thống kê"]
        ["Academy nội bộ"]
      ["Thống kê"]
        ["Báo cáo và đánh giá học viên"]
        ["Báo cáo điểm danh"]
        ["Đánh giá từ phụ huynh"]
        ["Chứng chỉ"]
      ["Tài chính"]
        ["Khoản phải thu"]
        ["Giao dịch"]
        ["Hoá đơn"]
        ["Tài khoản ngân hàng"]
        ["Cổng thanh toán online"]
        ["Doanh thu"]
        ["Bảng lương toàn trung tâm"]
      ["Hệ thống"]
        ["Trang public + tên miền: chỉ COMPLEX"]
        ["Thông báo"]
        ["Yêu cầu xoá dữ liệu"]
        ["Chuyển dữ liệu từ phần mềm cũ"]
        ["Gói dịch vụ: chỉ CENTER thường"]
        ["Cài đặt"]
    PARTNER_chi_nhanh
      ["Vận hành"]
        ["Phân công giáo viên vào lớp"]
        ["Chương trình, khoá học, lớp, lịch"]
        ["Đơn đăng ký nhập học"]
        ["Bảng giá học phí"]
        ["Sự kiện"]
        ["Nhân viên: cần uỷ quyền"]
        ["Học viên: cần uỷ quyền"]
        ["Tuyển dụng: cần uỷ quyền"]
      ["Tài chính"]
        ["Khoản phải thu, giao dịch, hoá đơn"]
        ["Tài khoản ngân hàng: cần uỷ quyền"]
        ["Cổng thanh toán: cần uỷ quyền"]
        ["Đề xuất lương: cần uỷ quyền"]
      ["Thống kê"]
        ["Điểm danh, đánh giá, chứng chỉ"]
        ["Báo cáo: cần uỷ quyền"]
      ["Hệ thống"]
        ["Thông báo: cần uỷ quyền"]
        ["Duyệt bản dịch, Cài đặt"]
```

### B3. Nhân viên trung tâm

```mermaid
mindmap
  root(("Nhân viên trung tâm"))
    RECEPTION_Le_tan
      ["Quầy"]
        ["MoovPass: cấp thẻ, in, nạp buổi, lịch sử"]
        ["Học viên"]
        ["Đơn đăng ký nhập học"]
        ["Hộp thư: đơn khách, đăng ký sự kiện"]
        ["Quét vé sự kiện"]
      ["Học vụ - chỉ xem"]
        ["Lớp học"]
        ["Lịch học"]
        ["Bảng giá học phí"]
      ["Thu tiền"]
        ["Khoản phải thu"]
        ["Xác nhận chuyển khoản tay"]
      ["Phiếu lương của tôi"]
    ACADEMIC_Hoc_vu
      ["Học vụ"]
        ["Học viên"]
        ["Kho giáo viên + phân công vào chi nhánh"]
        ["Chương trình, khoá học"]
        ["Lớp học, lịch học"]
        ["Chứng chỉ"]
      ["Thống kê"]
        ["Báo cáo và đánh giá"]
        ["Điểm danh"]
        ["Đánh giá từ phụ huynh"]
        ["Gửi thông báo"]
      ["Phiếu lương của tôi"]
    SALES_Kinh_doanh
      ["Tuyển sinh"]
        ["Phễu tư vấn - lead"]
        ["Học viên"]
        ["Đơn đăng ký nhập học"]
        ["Lớp và lịch - chỉ xem"]
        ["Bảng giá - chỉ xem"]
      ["KHÔNG được xác nhận tiền"]
      ["Phiếu lương của tôi"]
    ACCOUNTANT_Ke_toan
      ["Tài chính"]
        ["Khoản phải thu"]
        ["Giao dịch, đối chiếu chuyển khoản"]
        ["Hoá đơn + xuất VAT"]
        ["Lịch sử mua gói dịch vụ"]
        ["Bảng lương: nếu ở trung tâm mẹ"]
        ["Đề xuất lương: nếu ở chi nhánh"]
      ["Phiếu lương của tôi"]
    HR_Nhan_su
      ["Con người"]
        ["Tuyển dụng: tin, ứng viên, phỏng vấn"]
        ["Kho giáo viên"]
        ["Nhân viên"]
      ["Phiếu lương của tôi"]
    GATE_SCANNER_Quet_cong
      ["Chỉ dùng app riêng"]
        ["Quét MoovPass tại cổng"]
        ["Tra cứu thẻ - không trừ lượt"]
        ["Bảng thống kê lượt quét"]
        ["Lịch sử quét trong ngày"]
        ["Quét vé sự kiện"]
```

### B4. Người dùng ứng dụng và cổng riêng

```mermaid
mindmap
  root(("Ứng dụng và cổng riêng"))
    TEACHER_Giao_vien
      ["Lớp của tôi"]
        ["Danh sách lớp, học viên"]
        ["Điểm danh"]
        ["Bài tập: giao, chấm điểm"]
        ["Bài giảng"]
        ["Lịch dạy"]
      ["Đánh giá"]
        ["Viết báo cáo tiến độ học viên"]
        ["Nháp nhận xét bằng Moov AI"]
        ["Đánh giá học viên"]
      ["Lớp học trực tuyến"]
        ["Tạo và kết thúc phòng"]
      ["Khác"]
        ["Chat với phụ huynh và trường"]
        ["Phiếu lương của tôi"]
        ["Ví cá nhân"]
    PARENT_Phu_huynh
      ["Theo dõi con"]
        ["Lịch học, điểm danh"]
        ["Bài tập, kết quả"]
        ["Báo cáo tiến độ, chứng chỉ"]
        ["Xin nghỉ phép"]
      ["Tiền"]
        ["Khoản học phí phải đóng"]
        ["Thanh toán online"]
        ["Gửi ảnh chuyển khoản"]
        ["Xin nạp thêm buổi MoovPass"]
        ["Ví và thẻ MoovPass"]
      ["Tương tác"]
        ["Chat với giáo viên và trường"]
        ["Đánh giá giáo viên, khoá học"]
        ["Vào lớp trực tuyến"]
        ["Yêu cầu xoá dữ liệu"]
    INVESTOR_Nha_dau_tu
      ["Hồ sơ nhượng quyền của tôi"]
      ["Đặt lịch gặp"]
      ["Ký hợp đồng điện tử"]
      ["Tài liệu, phiên bản, bình luận"]
      ["Mô phỏng ROI"]
      ["Lộ trình và mốc thời gian"]
    AFFILIATE_KOL
      ["Bảng điều khiển giới thiệu"]
      ["Hồ sơ nhận chi, tài khoản ngân hàng"]
      ["Nộp chứng từ KYC"]
    TALENT_Ung_vien
      ["Hồ sơ và CV"]
      ["Nộp đơn ứng tuyển"]
      ["Tin đã lưu"]
      ["Lịch phỏng vấn + vào phòng"]
```

---

## C. Bảng ma trận quyền

**Ký hiệu:** ✅ toàn quyền (xem + tạo/sửa/xoá) · 👁 chỉ xem · ⚠️ có điều kiện (xem cột ghi chú) · ❌ không có

> Ma trận chia làm 3 bảng theo nhóm người dùng. Gộp 17 vai trò vào một bảng sẽ không đọc được.
> Cột "Chốt ở đâu" ghi nơi quyền được quyết định thật sự trong mã nguồn.

### C1. Nhân sự nền tảng MoovPark

| Chức năng | SYSTEM_ADMIN | SYSTEM_ACCOUNTANT | SYSTEM_SALES | Chốt ở đâu |
|---|:--:|:--:|:--:|---|
| Quản lý Complex / Center / Partner | ✅ | ❌ | ❌ | `Endpoints.java:144-158` (`/api/partners/admin/**`) |
| Kho giáo viên toàn hệ thống | ✅ | ❌ | ❌ | `Endpoints.java:148` (`/api/partner/teachers/admin/**`) |
| Cấu hình khoá MoovPass (key-configs) | ✅ | ❌ | ❌ | `Endpoints.java:145` |
| Thống kê toàn hệ thống | ✅ | ❌ | ❌ | `Endpoints.java:147` (`/api/statistics/admin/**`) |
| Hồ sơ nhượng quyền — xem | ✅ | ⚠️ theo lãnh thổ | ⚠️ theo lãnh thổ | `AdminInvestmentQueryController.java:48`, `services/portal/InvestmentAccessGuard.java:37-58` |
| Hồ sơ nhượng quyền — sửa, chuyển trạng thái | ✅ | ❌ | ⚠️ theo lãnh thổ | `AdminInvestmentController.java:55` |
| Hồ sơ nhượng quyền — gán người phụ trách | ✅ | ❌ | ❌ | `AdminInvestmentController.java:465-473` |
| Nghiệp vụ tài chính hồ sơ (duyệt, thu tiền) | ✅ | ✅ | ❌ | `AdminInvestmentFinanceController.java:38` |
| Hoá đơn gói dịch vụ toàn hệ thống | ✅ | ✅ | ❌ | `AdminInvoiceController.java:50` |
| Doanh thu nền tảng | ✅ | ✅ | ❌ | `AdminRevenueController.java:34` |
| Bảng giá gói dịch vụ | ✅ | ❌ | ❌ | `AdminPricingController.java:45` |
| Hạn mức từng gói (plan limits) | ✅ | ❌ | ❌ | `AdminPlanLimitController.java:42` |
| Mã khuyến mãi | ✅ | ❌ | ❌ | `AdminPromoController.java:38` |
| Phí nhượng quyền (royalty) | ✅ | ❌ | ❌ | `AdminRoyaltyController.java:44` |
| Chương trình giới thiệu (affiliate) | ✅ | ❌ | ❌ | `AdminAffiliateController.java:63` |
| Phân lãnh thổ cho sales / kế toán | ✅ | ❌ | ❌ | `AdminStaffTerritoryController.java:28` |
| Tạo tài khoản kế toán / sales hệ thống | ✅ | ❌ | ❌ | `AdminSystemAccountantController.java:27`, `AdminSystemSalesController.java:27` |
| Lịch hẹn gặp | ✅ | ❌ | ❌ | `AdminBookingController.java:33` |
| Nhật ký thao tác toàn hệ thống | ✅ | ❌ | ❌ | `AdminAuditLogController.java:29` |
| Soạn khoá học Academy | ✅ | ❌ | ❌ | `AcademyAdminController.java:38`, `Endpoints.java:155` |
| Kho tri thức Moov AI toàn cầu | ✅ | ❌ | ❌ | `Endpoints.java:157` (`/api/system/ai/**`) |
| Duyệt bản dịch — thao tác quản trị | ✅ | ❌ | ❌ | `TranslationController.java:109,247` |
| Tài liệu đào tạo — soạn | ✅ | ❌ | ❌ | `TrainingMaterialController.java:36-57` |
| Lead "trung tâm muốn đăng tin tuyển dụng" | ✅ | ❌ | ❌ | `Endpoints.java:149` (`/api/admin/talent/**`) |
| Trả lời hộp thư hỗ trợ trung tâm | ✅ | ❌ | ❌ | `services/ChatMembershipService.java:286-290`, `SecurityConfig.java:253-256` |

### C2. Chủ trung tâm và nhân viên trung tâm

Cột: **CX**=COMPLEX · **CT**=CENTER · **PN**=PARTNER (chi nhánh) · **RC**=Lễ tân · **AC**=Học vụ ·
**SL**=Kinh doanh · **AT**=Kế toán · **HR**=Nhân sự · **GS**=Quét cổng

| Chức năng | CX | CT | PN | RC | AC | SL | AT | HR | GS | Chốt ở đâu |
|---|:--:|:--:|:--:|:--:|:--:|:--:|:--:|:--:|:--:|---|
| Trang tổng quan `/admin` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | `role-routes.ts:493-640` |
| Danh sách chi nhánh / khu | ✅ | ✅ | ❌ | 👁 | 👁 | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:181-182`; tạo/sửa cần chủ root `PartnerController.java:393-398` |
| Uỷ quyền tính năng cho chi nhánh | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `DelegationGuard.java:43-58` |
| Học viên | ✅ | ✅ | ⚠️¹ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | `Endpoints.java:181-189`; ¹`StudentServiceImpl.java:58-63` |
| Lớp học | ✅ | ✅ | ✅ | 👁² | ✅ | 👁² | ❌ | ❌ | ❌ | `Endpoints.java:181-189`; ²chỉ chặn ở web `use-role-permissions.ts:40-47` |
| Lịch học | ✅ | ✅ | ✅ | 👁² | ✅ | 👁² | ❌ | ❌ | ❌ | `ScheduleController.java:54` |
| Chương trình / khoá học | ✅ | ✅ | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `Endpoints.java:191-193` |
| Nhập học viên, lớp từ Excel | ✅ | ✅ | ⚠️¹ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | `Endpoints.java:184-185` |
| Chuyển dữ liệu từ phần mềm cũ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `MigrationController.java:37` + chốt chủ root trong service |
| Kho giáo viên — thêm, sửa, khoá | ✅ | ✅ | ❌ | ❌ | ✅ | ❌ | ❌ | ✅ | ❌ | `TeacherManagementController.java:77-171` |
| Phân công giáo viên vào khu | ❌³ | ❌³ | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:233` — ³chủ root không có route này |
| Nhân viên — tạo, sửa, khoá | ✅ | ✅ | ⚠️⁴ | ❌ | ❌ | ❌ | ❌ | ✅ | ❌ | `PartnerController.java:244-295`; ⁴cần `MANAGE_STAFF` |
| Tuyển dụng — tin, ứng viên, phỏng vấn | ✅ | ✅ | ⚠️⁵ | ❌ | ❌ | ❌ | ❌ | ✅ | ❌ | `SecurityConfig.java:200-201`; ⁵cần `MANAGE_RECRUITMENT` |
| Phễu tư vấn tuyển sinh (lead) | ✅ | ✅ | ✅ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ | `SecurityConfig.java:204-205` |
| Đơn đăng ký nhập học — xem | ✅ | ✅ | ✅ | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | `Endpoints.java:239-246` |
| Đơn đăng ký — duyệt, thu tiền | ✅ | ✅ | ✅ | ⚠️⁶ | ❌ | ❌⁷ | ⚠️⁶ | ❌ | ❌ | ⁷`PartnerRegistrationController.java:187-192`; ⁶`FinanceSettings.java:19-33` |
| Bảng giá học phí — xem | ✅ | ✅ | ✅ | 👁 | ❌⁸ | 👁 | ❌ | ❌ | ❌ | `TuitionPlanController.java:44` — ⁸xem cảnh báo **F1** |
| Bảng giá học phí — sửa | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `TuitionPlanController.java:135-142` |
| MoovPass — cấp thẻ, in, nạp, lịch sử | ✅ | ✅ | ⚠️⁹ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:265-266`; ⁹cần `MANAGE_MOOVPASS` |
| MoovPass — bảng thống kê quét, tra cứu thẻ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | 👁 | `SecurityConfig.java:262` + `Endpoints.java:252-253` |
| Quét thẻ tại cổng (check-in) | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ | `AuthController.java:250,319,348,375` |
| Sự kiện — tạo, sửa | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `EventController.java:26` |
| Sự kiện — xem danh sách | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | `EventController.java:36` |
| Quét vé vào sự kiện | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ✅ | `EventCheckInController.java:36` |
| Hộp thư — đơn khách, đăng ký sự kiện | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:209-210` |
| Khoản phải thu và giao dịch | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ✅ | ❌ | ❌ | `SecurityConfig.java:224-225` |
| Xác nhận chuyển khoản tay | ✅ | ✅ | ✅ | ⚠️⁶ | ❌ | ❌ | ⚠️⁶ | ❌ | ❌ | `SecurityConfig.java:222-223` + `FinanceSettingsServiceImpl.java:66-82` |
| Cấu hình "ai được xác nhận tiền" | ✅ | ✅ | ❌ | 👁 | 👁 | 👁 | 👁 | 👁 | ❌ | `SecurityConfig.java:226-227`; ghi chỉ root `FinanceSettingsServiceImpl.java:46-53` |
| Hoá đơn học phí | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | `SecurityConfig.java:234-235` |
| Yêu cầu xuất hoá đơn VAT | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | `SecurityConfig.java:212-213` |
| Tài khoản ngân hàng | ✅ | ✅ | ⚠️¹⁰ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | `SecurityConfig.java:218-219`; ¹⁰`BankAccountServiceImpl.java:51,96,113,182` |
| Duyệt thay đổi STK của chi nhánh | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `BankAccountController.java:78-95` |
| Cổng thanh toán online | ✅ | ✅ | ⚠️¹¹ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `TuitionPaymentProviderController.java:69-118`; ¹¹cần `MANAGE_PAYMENT_PROVIDER` |
| Báo cáo doanh thu | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:236` |
| Bảng lương toàn trung tâm | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ⚠️¹² | ❌ | ❌ | `PayrollServiceImpl.java:1236-1244`; ¹²chỉ kế toán gắn ở trung tâm mẹ |
| Đề xuất lương chi nhánh gửi lên | ❌ | ❌ | ⚠️¹³ | ❌ | ❌ | ❌ | ⚠️¹³ | ❌ | ❌ | `PayrollController.java:302-329`; ¹³cần `PREPARE_BRANCH_PAYROLL` |
| Phiếu lương của chính mình | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | `SecurityConfig.java:271-273` |
| Báo cáo, đánh giá học viên | ✅ | ✅ | ⚠️¹⁴ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `ReportController.java:125-202`; ¹⁴cần `MANAGE_REPORTS` |
| Mẫu báo cáo | ✅ | ✅ | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `ReportTemplateController.java:60-122` |
| Chứng chỉ — cấp, xoá | ✅ | ✅ | ⚠️¹⁵ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `CertificateController.java:113-177`; ¹⁵cần `MANAGE_CERTIFICATES` |
| Mẫu chứng chỉ | ✅ | ✅ | ⚠️¹⁶ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `CertificateTemplateController.java:63-87`; ¹⁶cần `MANAGE_CERTIFICATE_TEMPLATES` |
| Báo cáo điểm danh | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | `SecurityConfig.java:189-191` |
| Đánh giá của phụ huynh — xem | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | `ReviewController.java:112` |
| Gửi thông báo | ✅ | ✅ | ⚠️¹⁷ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | `NotificationController.java:130`; ¹⁷cần `MANAGE_NOTIFICATIONS`, bắt buộc nhắm theo lớp |
| Trang public tenant, tên miền riêng | ✅ | ⚠️¹⁸ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:220-221` + `TenantServiceImpl.java:1030-1051`; ¹⁸chỉ CENTER gói Hyper License |
| Banner quảng cáo | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `BannerController.java:69-92` |
| Bản đồ tổ hợp (tenant map) | ⚠️¹⁹ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `Endpoints.java:438`; ¹⁹chỉ mẫu FLAGSHIP — `role-config.ts:163-178` |
| Moov AI — kho tri thức, thống kê, credit | ✅ | ✅ | ✅²⁰ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `AiAdminController.java:44-48` — ²⁰chủ chi nhánh cũng tính là "chủ" |
| Moov AI — xem lịch sử chat | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | `AiAdminController.java:103-114` |
| Academy nội bộ (đào tạo nhân sự) | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `AcademyTenantController.java:38` |
| Kết nối Facebook, Instagram, Zalo | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `Endpoints.java:283-285` (chốt chủ root trong `SocialConnectionService`) |
| Chỉ tiêu KPI, bảng xếp hạng | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `Endpoints.java:266-267` + `KpiServiceImpl.java:145,391` |
| Mẫu tin nhắn trả lời | ✅ | ✅ | ✅ | 👁 | 👁 | 👁 | 👁 | 👁 | ❌ | `Endpoints.java:268-270` (sửa: chỉ chủ trường) |
| Chat nội bộ và chat với phụ huynh | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌²¹ | ❌ | `ChatController.java:114` — ²¹HR không có trong danh sách |
| Nhật ký thao tác của tenant | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:237` |
| Duyệt yêu cầu xoá dữ liệu học sinh | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:238` |
| Gói dịch vụ — mua, nâng cấp | ❌²² | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SubscriptionController.java:97,107` — ²²COMPLEX được cấp phát, không tự mua (`role-routes.ts:164-170`) |
| Gói dịch vụ — xem lịch sử mua, xuất VAT | ✅ | ✅ | ✅ | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ | `SubscriptionController.java:127,138` |
| Đào tạo bắt buộc (onboarding) | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:239` |
| Tải file lên | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | `UploadController.java:32` |
| Đăng nhập web quản trị | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ❌ | `AuthServiceImpl.java:189-192` |

### C3. Người dùng ứng dụng và ba cổng riêng

| Chức năng | TEACHER | PARENT | INVESTOR | AFFILIATE | TALENT | Chốt ở đâu |
|---|:--:|:--:|:--:|:--:|:--:|---|
| Đăng nhập web quản trị `/admin` | ❌ | ❌ | ❌ | ❌ | ❌ | `libs/jwt-utils.ts:80-95` — trả `null` nên bị đá về trang đăng nhập |
| Toàn bộ API ứng dụng `/api/app/**` | ✅ | ✅ | ❌ | ❌ | ❌ | `SecurityConfig.java:258` |
| Đăng ký thiết bị nhận thông báo đẩy | ✅ | ✅ | ❌ | ❌ | ❌ | `SecurityConfig.java:240` |
| Điểm danh — ghi | ✅ | ❌ | ❌ | ❌ | ❌ | `AttendanceController.java:62-88,206-325` |
| Điểm danh — xem của con mình | ❌ | ✅ | ❌ | ❌ | ❌ | `AttendanceController.java:115,158,184` |
| Bài tập — giao, chấm điểm | ✅ | ❌ | ❌ | ❌ | ❌ | `AssignmentController.java:191-287` |
| Bài tập — nộp, xem điểm | ❌ | ✅ | ❌ | ❌ | ❌ | `AssignmentController.java:111,134,170` |
| Báo cáo tiến độ — soạn | ✅ | ❌ | ❌ | ❌ | ❌ | `ReportController.java:125-202` |
| Báo cáo, chứng chỉ của con — xem | ❌ | ✅ | ❌ | ❌ | ❌ | `ReportController.java:112`, `CertificateController.java:205-221` |
| Lớp trực tuyến — mở, kết thúc | ✅ | ❌ | ❌ | ❌ | ❌ | `HybeLiveController.java:88,216` |
| Lớp trực tuyến — vào, chat | ✅ | ✅ | ❌ | ❌ | ❌ | `HybeLiveController.java:122-199` |
| Đánh giá giáo viên, khoá học | ❌ | ✅ | ❌ | ❌ | ❌ | `ReviewController.java:54,72` |
| Đánh giá học viên | ✅ | ❌ | ❌ | ❌ | ❌ | `ReviewController.java:88,100` |
| Học phí — xem, trả online, gửi ảnh chuyển khoản | ❌ | ✅ | ❌ | ❌ | ❌ | `AppTuitionChargeController.java:36-55`, `AppManualPaymentProofController.java:41-85` |
| Xin nạp thêm buổi MoovPass | ❌ | ✅ | ❌ | ❌ | ❌ | `AppMoovPassTopUpController.java:37-75` |
| Yêu cầu xoá dữ liệu con mình | ❌ | ✅ | ❌ | ❌ | ❌ | `AppDataDeletionRequestController.java:35,43` |
| Phiếu lương của tôi | ✅ | ❌ | ❌ | ❌ | ❌ | `SecurityConfig.java:271-273` |
| Chat với trường | ✅ | ✅ | ❌ | ❌ | ❌ | `SecurityConfig.java:253-256` |
| Hồ sơ nhượng quyền của tôi, ROI, ký hợp đồng | ❌ | ❌ | ✅ | ❌ | ❌ | `SecurityConfig.java:43-68` |
| Bảng điều khiển giới thiệu, chứng từ KYC | ❌ | ❌ | ❌ | ✅ | ❌ | `AffiliateSelfController.java:68-183` |
| Hồ sơ, CV, nộp đơn, lịch phỏng vấn | ❌ | ❌ | ❌ | ❌ | ✅ | `TalentSelfController.java:57-249` |

---

## D. Chi tiết từng vai trò

### D1. `SYSTEM_ADMIN` — Quản trị viên hệ thống MoovPark

**Khai báo:** `models/enums/UserRole.java:7` · `types/auth.types.ts:3`

**Là ai:** nhân viên của chính công ty MoovPark, quản trị toàn bộ nền tảng. Đây là vai trò
duy nhất nhìn xuyên qua mọi trung tâm khách hàng.

**Làm được gì**

- Tạo, sửa, khoá tài khoản Complex / Center / Partner của khách hàng.
- Xem kho giáo viên và thống kê xuyên toàn hệ thống.
- Đặt bảng giá gói dịch vụ, hạn mức từng gói, mã khuyến mãi, tỷ lệ hoa hồng giới thiệu, phí nhượng quyền.
- Duyệt hồ sơ xin nhượng quyền, gán người phụ trách, khởi tạo tenant mới.
- Tạo tài khoản kế toán hệ thống và sales hệ thống, phân lãnh thổ theo quốc gia cho họ.
- Soạn khoá học trên Academy và kho tri thức Moov AI dùng chung.
- Trả lời hộp thư hỗ trợ của các trung tâm.
- Đọc nhật ký thao tác toàn hệ thống.

**Đường dẫn và API**

| Màn hình (web) | API | Khai báo quyền |
|---|---|---|
| `/admin` | `/api/statistics/admin/**` | `Endpoints.java:147` |
| `/admin/complexes`, `/admin/centers`, `/admin/partners` | `/api/partners/admin/**` | `Endpoints.java:146` |
| `/admin/teachers` | `/api/partner/teachers/admin/**` | `Endpoints.java:148` |
| `/admin/keys` | `/api/key-configs/**` | `Endpoints.java:145` |
| `/admin/investments` | `/api/admin/investments/**` | `AdminInvestmentController.java:55` |
| `/admin/bookings` | `/api/admin/bookings` | `AdminBookingController.java:33` |
| `/admin/system/pricing` | `/api/admin/subscription` | `AdminPricingController.java:45` |
| `/admin/system/plan-limits` | `/api/admin/plan-limits` | `AdminPlanLimitController.java:42` |
| `/admin/system/promo-codes` | `/api/admin/subscription/promo-codes` | `AdminPromoController.java:38` |
| `/admin/system/affiliate` | `/api/admin/affiliate` | `AdminAffiliateController.java:63` |
| `/admin/system/royalty` | `/api/admin/royalty` | `AdminRoyaltyController.java:44` |
| `/admin/system/revenue` | `/api/admin/revenue` | `AdminRevenueController.java:34` |
| `/admin/system/invoices` | `/api/admin/subscription/invoices` | `AdminInvoiceController.java:50` |
| `/admin/system/accountants`, `/admin/system/sales` | `/api/admin/system-accountants`, `/api/admin/system-sales` | `AdminSystemAccountantController.java:27`, `AdminSystemSalesController.java:27` |
| `/admin/system/staff-territories` | `/api/admin/staff-territories` | `AdminStaffTerritoryController.java:28` |
| `/admin/system/audit-log` | `/api/admin/system/audit-logs` | `AdminAuditLogController.java:29` |
| `/admin/system/talent-leads` | `/api/admin/talent/**` | `Endpoints.java:149` |
| `/admin/system/ai-knowledge` | `/api/system/ai/**` | `Endpoints.java:157` |
| `/admin/academy` | `/api/academy/admin/**` | `Endpoints.java:155` |
| `/admin/translation-review` | `/api/translate` (thao tác quản trị) | `TranslationController.java:109,247` |
| `/admin/system/support-inbox` | `/api/support/chat`, `/api/app/chat/rooms/**` | `ChatMembershipService.java:286-290` |

Menu: `libs/role-config.ts:261-353` · Danh sách route cho phép: `libs/role-routes.ts:494-518`

**Quan hệ cấp bậc**

- Quản lý: toàn bộ tenant (Complex / Center / Partner) và hai vai trò nền tảng bên dưới.
- Bị ai quản lý: không ai — đây là đỉnh của cây.

**Ràng buộc đặc biệt**

- Chỉ được coi là `SYSTEM_ADMIN` thật khi tài khoản **không** đồng thời là Partner hay Staff.
  Nếu có, hệ thống sẽ ưu tiên hồ sơ tenant. `security/TokenClaimsBuilder.java:32-44`
- Không tự động thấy nội dung trang public của tenant nào (đó là dữ liệu của tenant, gác bởi
  `TENANT_CONTENT_ROUTES` chỉ cho `CENTER`/`COMPLEX` — `SecurityConfig.java:220-221`).

---

### D2. `SYSTEM_ACCOUNTANT` — Kế toán hệ thống MoovPark

**Khai báo:** `UserRole.java:8` · `types/auth.types.ts:5`

**Là ai:** kế toán của MoovPark, lo hoá đơn gói dịch vụ bán cho các trung tâm và phần tài chính
của hồ sơ nhượng quyền. Không đụng tới dữ liệu vận hành của trung tâm nào.

**Làm được gì**

- Xem và đánh dấu đã xuất hoá đơn gói dịch vụ toàn hệ thống.
- Xem báo cáo dòng tiền nền tảng.
- Duyệt tài chính, ký đối, ghi nhận thu tiền cho hồ sơ nhượng quyền — **chỉ trong lãnh thổ được giao**.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/system/invoices` | `/api/admin/subscription/invoices` | `AdminInvoiceController.java:50` |
| `/admin/system/revenue` | `/api/admin/revenue` | `AdminRevenueController.java:34` |
| `/admin/investments` (đọc) | `/api/admin/investments` (GET) | `AdminInvestmentQueryController.java:48` |
| `/admin/investments` (tài chính) | `/api/admin/investments/**` | `AdminInvestmentFinanceController.java:38` |

Menu: `libs/role-config.ts:830-853` · Route cho phép: `libs/role-routes.ts:513-521`

**Quan hệ cấp bậc:** do `SYSTEM_ADMIN` tạo và phân lãnh thổ. Không quản lý ai.

**Ràng buộc đặc biệt**

- **Chỉ thấy hồ sơ có quốc gia nằm trong lãnh thổ được gán cho đúng vai trò kế toán.**
  `services/portal/InvestmentAccessGuard.java:53-56` — kế toán Việt Nam không tự nhiên
  thấy hồ sơ Thái Lan chỉ vì có sales Thái Lan phụ trách.
- Route được liệt kê **tường minh**, cố tình không mở cả `/admin/system` để không vô tình
  vào được bảng giá / hạn mức gói của `SYSTEM_ADMIN` (`libs/role-routes.ts:514-518`).
- Vào thẳng `/admin/system/invoices` sau khi đăng nhập, không có trang tổng quan
  (`libs/role-routes.ts:367`).

---

### D3. `SYSTEM_SALES` — Sales hệ thống MoovPark

**Khai báo:** `UserRole.java:9` · `types/auth.types.ts:7`

**Là ai:** nhân viên kinh doanh của MoovPark, đi bán nhượng quyền. **Khác hẳn** vai trò
`SALES` bên dưới (đó là nhân viên tuyển sinh của một trung tâm).

**Làm được gì:** xem, đàm phán, chuyển trạng thái hồ sơ nhượng quyền và khởi tạo tenant mới
cho hồ sơ mình phụ trách.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/investments` | `/api/admin/investments/**` | `AdminInvestmentController.java:55`, `AdminInvestmentQueryController.java:48` |

Menu: `libs/role-config.ts:855-866` (đúng 1 mục) · Route cho phép: `libs/role-routes.ts:522-525`

**Quan hệ cấp bậc:** do `SYSTEM_ADMIN` tạo và phân lãnh thổ. Không quản lý ai.

**Ràng buộc đặc biệt**

- Chỉ thao tác được hồ sơ mà mình là người phụ trách (`assignedSalesId`) **hoặc** hồ sơ có
  quốc gia thuộc lãnh thổ của mình — `InvestmentAccessGuard.java:48-52`.
- **Không được tự gán người phụ trách** cho hồ sơ; việc đó chỉ `SYSTEM_ADMIN` làm
  (`AdminInvestmentController.java:465-473`).
- Không đụng tới hoá đơn, bảng giá, hạn mức gói.

---

### D4. `COMPLEX` — Chủ tổ hợp (Hyper Licensing)

**Khai báo:** `UserRole.java:11` · `PartnerType.java:9` · `types/auth.types.ts:23`

**Là ai:** chủ một tổ hợp lớn nhiều khu, có trang web công khai riêng (subdomain), bán vé,
tổ chức sự kiện. Là gốc (root) của cây tenant — không có ai bên trên trong cây.

**Làm được gì:** mọi thứ trong phạm vi tổ hợp của mình — xem bảng C2 cột **CX**.
Điểm khác biệt so với `CENTER`: có trang public riêng, bản đồ tổ hợp, và quản lý các "khu" (zone).

**Đường dẫn và API tiêu biểu**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/partners` (gọi là "Zones") | `/api/partners/center/**` | `Endpoints.java:162-165` |
| `/admin/tenant-page`, `/admin/tenant-content` | `/api/faqs`, `/api/testimonials`, `/api/gallery-images`, `/api/stats`, `/api/safety-pillars`, `/api/about-page`, `/api/blog` | `Endpoints.java:201-212` + `TenantServiceImpl.java:1030-1051` |
| `/admin/tenant-map` | `/api/partner/tenant-map` | `Endpoints.java:438` |
| `/admin/events`, `/admin/inbox` | `/api/events`, `/api/admin/guest-orders`, `/api/event-registrations` | `EventController.java:26`, `Endpoints.java:311-314` |
| `/admin/payroll` | `/api/partner/payroll/**` | `PayrollServiceImpl.java:1236-1244` |
| `/admin/migration` | `/api/partner/migration/**` | `MigrationController.java:37` |

Menu: `libs/role-config.ts:538-541` · Route cho phép: `libs/role-routes.ts:391-489` (`ROOT_ALLOWED_ROUTES`)

**Quan hệ cấp bậc**

- Quản lý: các khu con (`PARTNER`), toàn bộ nhân viên, giáo viên, học viên trong cây.
- Bị ai quản lý: `SYSTEM_ADMIN` (tạo tài khoản, đặt gói, khoá).

**Ràng buộc đặc biệt**

- **Không tự mua gói dịch vụ** — COMPLEX được MoovPark cấp phát, nên menu Subscription bị ẩn
  (`libs/role-routes.ts:164-170`, `role-config.ts:541`).
- **Không có màn "Phân công giáo viên vào khu"** — đó là việc của chủ khu hoặc học vụ
  (`SecurityConfig.java:233`).
- Bản đồ tổ hợp chỉ hiện khi mẫu giao diện là `FLAGSHIP` (`role-config.ts:163-178`,
  `models/enums/ComplexModel.java:11-19`).
- Không có hồ sơ nhân viên nên **không có phiếu lương của chính mình**
  (ghi chú trong `role-config.ts:523-526`).

---

### D5. `CENTER` — Chủ trung tâm

**Khai báo:** `UserRole.java:10` · `PartnerType.java:7` · `types/auth.types.ts:9`

**Là ai:** chủ một chuỗi trung tâm nhỏ, tự mua gói dịch vụ của MoovPark. Cũng là gốc cây
tenant, nhưng **không có trang web công khai riêng**.

**Làm được gì:** xem bảng C2 cột **CT**. Bằng `COMPLEX` trừ các mục trang public.

**Đường dẫn và API tiêu biểu**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/partners` (gọi là "Partners") | `/api/partners/center/**` | `Endpoints.java:162-165` |
| `/admin/subscription` | `/api/subscription/**` | `SubscriptionController.java:97,107` |
| `/admin/me/onboarding` | `/api/me/onboarding/**` | `Endpoints.java:357-359` — **chỉ CENTER** |
| `/admin/payroll`, `/admin/revenue`, `/admin/invoices` | `/api/partner/payroll`, `/api/partner/revenue`, `/api/partner/invoices` | `SecurityConfig.java:234-236` |

Menu: `libs/role-config.ts:532` · Route cho phép: `libs/role-routes.ts:486-489` (`CENTER_ALLOWED_ROUTES`
= `ROOT_ALLOWED_ROUTES` trừ nhóm trang public)

**Quan hệ cấp bậc:** giống `COMPLEX`.

**Ràng buộc đặc biệt**

- **Không có trang public / tên miền riêng / FAQ / thư viện ảnh** — trừ khi mua gói
  **Hyper License**, lúc đó được nâng quyền ngang COMPLEX (`libs/role-routes.ts:199-252`,
  backend `TenantServiceImpl.java:1030-1036`).
- Là vai trò **duy nhất** có mục đào tạo bắt buộc (onboarding) — `Endpoints.java:357-359`.
- Nếu là Center dùng thử ("Pioneer 1-Year Free") đã hết hạn, **mọi thao tác ghi bị khoá**,
  chỉ còn xem và xuất file; riêng đăng nhập và thanh toán vẫn mở để tự gỡ khoá
  (`security/TrialReadOnlyFilter.java:23-62`).

---

### D6. `PARTNER` — Chủ chi nhánh / chủ khu

**Khai báo:** `UserRole.java:12` · `PartnerType.java:8` · `types/auth.types.ts:11`

**Là ai:** người điều hành một cơ sở con. **Bắt buộc có cha** là `CENTER` hoặc `COMPLEX`.
Đây là vai trò chịu ảnh hưởng mạnh nhất của cơ chế uỷ quyền.

**Làm được gì (mặc định, không cần uỷ quyền)**

- Chương trình, khoá học, lớp học, lịch học của chi nhánh.
- Phân công giáo viên (lấy từ kho của trung tâm mẹ) vào chi nhánh mình.
- Đơn đăng ký nhập học, bảng giá học phí.
- Sự kiện, hộp thư, khoản phải thu, giao dịch, hoá đơn, doanh thu.
- Điểm danh, đánh giá của phụ huynh, chứng chỉ (xem), duyệt bản dịch, cài đặt.
- Quản trị Moov AI của trung tâm (chủ chi nhánh cũng tính là "chủ" — `AiAdminController.java:44-48`).

**Chỉ có khi trung tâm mẹ bật uỷ quyền**

| Cần quyền | Mở ra |
|---|---|
| `MANAGE_STAFF` | `/admin/staff` — tự tạo, sửa, khoá nhân viên chi nhánh |
| `MANAGE_STUDENTS` | `/admin/students` — quản học viên "nhà" của chi nhánh |
| `MANAGE_MOOVPASS` | `/admin/moovpass`, `/admin/scan` |
| `MANAGE_CERTIFICATES` | `/admin/certificates` — cấp, thu hồi chứng chỉ |
| `MANAGE_CERTIFICATE_TEMPLATES` | nút tạo/sửa mẫu chứng chỉ riêng (không có route riêng) |
| `MANAGE_REPORTS` | `/admin/reports` |
| `MANAGE_BANK_ACCOUNTS` | `/admin/bank-accounts` — khai số tài khoản riêng |
| `MANAGE_PAYMENT_PROVIDER` | `/admin/payment-provider` — kết nối cổng thanh toán riêng |
| `MANAGE_RECRUITMENT` | `/admin/recruitment` |
| `PREPARE_BRANCH_PAYROLL` | `/admin/payroll-prepare` — đề xuất phụ cấp, thưởng, trừ |
| `MANAGE_NOTIFICATIONS` | `/admin/notifications` — **bắt buộc nhắm theo lớp của chi nhánh** |

Bảng ánh xạ: `libs/role-routes.ts:278-293` · Chốt thật: `services/DelegationGuard.java:43-58`

Menu: `libs/role-config.ts:553-666` · Route cho phép: `libs/role-routes.ts:530-589`

**Quan hệ cấp bậc**

- Quản lý: nhân viên gắn vào chi nhánh mình (nếu được uỷ quyền `MANAGE_STAFF`).
- Bị ai quản lý: `CENTER` hoặc `COMPLEX` là cha trực tiếp.

**Ràng buộc đặc biệt**

- **Không có kho giáo viên** — chỉ phân công giáo viên của trung tâm mẹ vào chi nhánh
  (`libs/role-routes.ts:532-534`).
- **Không có bảng lương toàn trung tâm** — chỉ gửi đề xuất lên cho trung tâm mẹ duyệt
  (`PayrollServiceImpl.java:1236-1244`).
- **Không có trang public, không mua gói dịch vụ, không chỉ tiêu KPI.**
- Nếu trung tâm mẹ chưa kết nối cổng thanh toán riêng cho chi nhánh, chi nhánh **vẫn thu tiền
  online được** nhưng tiền về tài khoản của trung tâm mẹ
  (`models/enums/DelegatedCapability.java:50-53`).
- Chỉ uỷ quyền `MANAGE_MOOVPASS` và `MANAGE_BANK_ACCOUNTS` mới ràng buộc cả nhân viên chi nhánh;
  các quyền còn lại chỉ ràng buộc tài khoản chủ chi nhánh
  (`libs/role-routes.ts:326-355`, `services/StudentAccessContext.java:4-9`).

---

### D7. `RECEPTION` — Lễ tân

**Khai báo:** `UserRole.java:13` · `StaffRole.java:9` · `types/auth.types.ts:13`

**Là ai:** người trực quầy. Tiếp khách, ghi danh học viên, cấp và quét thẻ MoovPass,
thu tiền tại chỗ.

**Làm được gì**

- Cấp thẻ MoovPass, in thẻ, duyệt yêu cầu nạp buổi của phụ huynh, xem lịch sử quét.
- Tạo và sửa hồ sơ học viên.
- Xử lý đơn đăng ký nhập học, xác nhận đã nhận tiền.
- Xem đơn khách vãng lai và đăng ký sự kiện trong hộp thư; quét vé vào sự kiện.
- Xem khoản phải thu, xác nhận chuyển khoản tay.
- **Chỉ xem** lớp học, lịch học, bảng giá học phí.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin` | `/api/statistics/partner/**` | `SecurityConfig.java:189-191` |
| `/admin/moovpass`, `/admin/scan` | `/api/partner/moovpass-keys`, `/api/partner/moovpass-topup-requests`, `/api/reception/moovpass`, `/api/moovpass/keys`, `/api/moovpass/scan-history` | `Endpoints.java:412-419` + `SecurityConfig.java:265-266` |
| (quét thẻ tại cổng) | `/api/auth/checkin`, `/api/auth/checkin-history` | `AuthController.java:250,319,348,375` |
| `/admin/students` | `/api/partner/students/**` | `Endpoints.java:181-189` |
| `/admin/registrations` | `/api/partner/registrations/**`, `/api/reception/**` | `Endpoints.java:239-246` |
| `/admin/tuition-plans` | `/api/partner/tuition-plans` (chỉ đọc) | `TuitionPlanController.java:44,135-142` |
| `/admin/inbox` | `/api/admin/guest-orders`, `/api/event-registrations` | `SecurityConfig.java:209-210` |
| `/admin/receivables`, `/admin/transactions` | `/api/partner/collection/**`, `/api/partner/manual-payment-proofs` | `SecurityConfig.java:222-225` |
| `/admin/my-payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |

Menu: `libs/role-config.ts:668-711` · Route cho phép: `libs/role-routes.ts:590-610`

**Quan hệ cấp bậc:** do chủ trung tâm, chủ chi nhánh (có `MANAGE_STAFF`) hoặc HR tạo ra
(`PartnerController.java:259-269`). Không quản lý ai.

**Ràng buộc đặc biệt**

- **Không sửa được bảng giá học phí** — `TuitionPlanController.java:135-142` chặn thẳng
  vai trò `RECEPTION` và `SALES`.
- Quyền "bấm đã nhận tiền" có thể bị chủ trung tâm **tắt** trong cấu hình tài chính
  (`models/FinanceSettings.java:19-33`; mặc định bật cho Lễ tân và Kế toán).
- Chỉ xem, không tạo/sửa lớp và lịch — nhưng ràng buộc này **hiện chỉ có ở giao diện web**
  (`libs/use-role-permissions.ts:40-47`), xem cảnh báo **F2**.
- Lễ tân của một trung tâm dạng `CENTER` thường sẽ không thấy Hộp thư (không có nguồn dữ liệu)
  — `libs/role-routes.ts:62-64`.

---

### D8. `ACADEMIC` — Học vụ

**Khai báo:** `UserRole.java:14` · `StaffRole.java:10` · `types/auth.types.ts:15`

**Là ai:** người phụ trách chuyên môn — chương trình, khoá học, lớp, lịch, giáo viên,
theo dõi chuyên cần và kết quả học tập.

**Làm được gì**

- Quản lý chương trình, khoá học, lớp học, lịch học.
- Quản lý kho giáo viên (thêm, sửa, khoá) và phân công giáo viên vào từng chi nhánh.
- Quản lý học viên.
- Cấp chứng chỉ, quản lý mẫu chứng chỉ, mẫu báo cáo.
- Soạn và duyệt báo cáo/đánh giá học viên; xem báo cáo điểm danh; xem đánh giá của phụ huynh.
- **Gửi thông báo** cho phụ huynh và giáo viên.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/programs`, `/admin/courses` | `/api/course-data/**` | `Endpoints.java:191-193` (`CURRICULUM_ROUTES`) |
| `/admin/classes` | `/api/partner/classes/**` | `Endpoints.java:181-189` |
| `/admin/schedules` | `/api/schedules/**` | `ScheduleController.java:54` |
| `/admin/teachers` | `/api/partner/teachers/**` | `TeacherManagementController.java:77-171` |
| `/admin/teacher-assignments` | `/api/partner/teacher-assignments/**` | `SecurityConfig.java:233` |
| `/admin/students` | `/api/partner/students/**` | `Endpoints.java:181-189` |
| `/admin/certificates` | `/api/certificates`, `/api/certificate-templates` | `CertificateController.java:113-177`, `CertificateTemplateController.java:63-87` |
| `/admin/reports` | `/api/reports/**`, `/api/report-templates/**` | `ReportController.java:125-202`, `ReportTemplateController.java:60-122` |
| `/admin/attendance` | `/api/statistics/partner/attendance` | `SecurityConfig.java:189-191` |
| `/admin/reviews` | `/api/reviews/by-partner` | `ReviewController.java:112` |
| `/admin/notifications` | `/api/notifications/**` | `NotificationController.java:130` |
| `/admin/my-payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |

Menu: `libs/role-config.ts:713-758` · Route cho phép: `libs/role-routes.ts:611-630`

**Quan hệ cấp bậc:** do chủ trung tâm hoặc HR tạo. Không quản lý tài khoản của ai, nhưng
là người phân công giáo viên.

**Ràng buộc đặc biệt**

- Khi phân công giáo viên, **phải chọn chi nhánh trước** ở thanh chọn khu; backend kiểm tra
  chi nhánh đó đúng là con của trung tâm mẹ (`role-config.ts:724-727`).
- Nếu học vụ được gắn vào một chi nhánh (chứ không phải trung tâm mẹ), phạm vi dữ liệu tự thu
  hẹp còn chi nhánh đó + mẫu dùng chung của trung tâm
  (`services/TemplateScopeResolver.java:74-89`).
- **Không xem được bảng giá học phí ở backend** dù menu có hiện — xem cảnh báo **F1**.
- Không đụng tới tiền: không hoá đơn, không khoản phải thu, không tài khoản ngân hàng.

---

### D9. `SALES` — Kinh doanh / Tuyển sinh

**Khai báo:** `UserRole.java:15` · `StaffRole.java:11` · `types/auth.types.ts:17`

**Là ai:** nhân viên tuyển sinh của một trung tâm, chăm phễu phụ huynh quan tâm cho tới khi
ghi danh. **Khác hẳn** `SYSTEM_SALES` (bán nhượng quyền cho MoovPark).

**Làm được gì**

- Quản lý phễu tư vấn (lead): nhận, phân loại, ghi nhật ký gọi/nhắn, hẹn theo dõi.
- Tạo hồ sơ học viên và đơn đăng ký nhập học khi chốt được.
- **Chỉ xem** lớp, lịch, bảng giá để tư vấn.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin`, `/admin/inbox`, `/admin/consultations` | `/api/partner/leads/**` | `SecurityConfig.java:204-205` |
| `/admin/students` | `/api/partner/students/**` | `Endpoints.java:181-189` |
| `/admin/registrations` | `/api/partner/registrations/**` | `Endpoints.java:239-246` |
| `/admin/classes`, `/admin/schedules`, `/admin/tuition-plans` | tương ứng, chỉ đọc | `use-role-permissions.ts:46` |
| `/admin/my-payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |

Menu: `libs/role-config.ts:760-790` · Route cho phép: `libs/role-routes.ts:631-641`
Ngoài web quản trị, SALES còn là **vai trò duy nhất** được vào ứng dụng `moovpark-center-web`
(`moovpark-center-web/src/libs/http/auth.ts:93`).

**Quan hệ cấp bậc:** do chủ trung tâm hoặc HR tạo. Không quản lý ai.

**Ràng buộc đặc biệt — tách vai để chống gian lận**

- **Tuyệt đối không được duyệt đơn, xác nhận tiền, huỷ đơn đã xác nhận.** Chốt cứng tại
  `controllers/PartnerRegistrationController.java:187-192` với lý do ghi rõ là
  "separation of duties" (tách vai trò người bán và người thu tiền).
- Cũng bị loại khỏi danh sách vai trò có thể được cấp quyền xác nhận thanh toán
  (`models/FinanceSettings.java:21`, `FinanceSettingsServiceImpl.java:71`).
- Không sửa bảng giá (`TuitionPlanController.java:135-142`).
- Bảng xếp hạng và đặt chỉ tiêu KPI chỉ chủ trường xem (`KpiServiceImpl.java:145,391`).

---

### D10. `ACCOUNTANT` — Kế toán trung tâm

**Khai báo:** `UserRole.java:16` · `StaffRole.java:12` · `types/auth.types.ts:19`

**Là ai:** kế toán của một trung tâm hoặc chi nhánh. Lo hoá đơn học phí, đối chiếu sao kê,
xuất hoá đơn VAT và bảng lương.

**Làm được gì**

- Xem khoản phải thu và toàn bộ giao dịch; đối chiếu chuyển khoản tay.
- Xem hoá đơn học phí; lập yêu cầu xuất hoá đơn VAT.
- Xem lịch sử mua gói dịch vụ của trung tâm.
- Khai báo và sửa tài khoản ngân hàng nhận tiền.
- **Nếu gắn ở trung tâm mẹ:** quản lý toàn bộ vòng đời bảng lương — tạo kỳ, nhập phụ cấp,
  khoá kỳ, duyệt chi, đánh dấu đã chi.
- **Nếu gắn ở chi nhánh:** gửi đề xuất phụ cấp/thưởng/trừ lên trung tâm mẹ duyệt.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/receivables`, `/admin/transactions` | `/api/partner/collection/**`, `/api/partner/manual-payment-proofs` | `SecurityConfig.java:222-225` |
| `/admin/invoices` | `/api/partner/invoices/**` | `SecurityConfig.java:234-235` |
| `/admin/vat-invoice-requests` | `/api/admin/vat-invoice-requests/**` | `SecurityConfig.java:212-213` |
| `/admin/subscription` | `/api/subscription/invoices` | `SubscriptionController.java:127,138` |
| `/admin/bank-accounts` | `/api/partner/bank-accounts/**` | `SecurityConfig.java:218-219` |
| `/admin/payroll` (chỉ khi ở trung tâm mẹ) | `/api/partner/payroll/**` | `PayrollServiceImpl.java:1236-1244` |
| `/admin/payroll-prepare` (chỉ khi ở chi nhánh) | `/api/partner/payroll/branch-proposals` | `PayrollController.java:302-329` |
| `/admin/my-payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |

Menu: `libs/role-config.ts:792-811` · Route cho phép: `libs/role-routes.ts:526-539`
Lọc theo vị trí gắn tài khoản: `libs/role-config.ts:148-162` (`filterMenuByAccountantScope`)

**Quan hệ cấp bậc:** do chủ trung tâm hoặc HR tạo. Không quản lý ai, nhưng là người **duyệt chi**
bảng lương nếu gắn ở trung tâm mẹ.

**Ràng buộc đặc biệt**

- **Không có trang tổng quan** — vào thẳng `/admin/invoices` sau khi đăng nhập. Lý do ghi trong
  `role-config.ts:786-790`: dashboard vẽ chỉ số của vai trò khác nên với kế toán luôn trống.
- Hai màn lương loại trừ nhau theo vị trí gắn tài khoản: kế toán ở trung tâm mẹ thấy
  `/admin/payroll`, kế toán ở chi nhánh thấy `/admin/payroll-prepare`, không bao giờ cả hai
  (`libs/role-routes.ts:680-687`).
- Kế toán chi nhánh chịu **toàn bộ** ràng buộc uỷ quyền như chủ chi nhánh
  (`libs/role-routes.ts:361-364`).
- Không thấy học viên, giáo viên, chương trình, lớp — không phải việc của kế toán
  (ghi chú `role-config.ts:783-785`).
- Quyền "bấm đã nhận tiền" có thể bị chủ trung tâm tắt (`models/FinanceSettings.java:19-33`).

---

### D11. `HR` — Nhân sự

**Khai báo:** `UserRole.java:17` · `StaffRole.java:13` · `types/auth.types.ts:21`

**Là ai:** người phụ trách tuyển dụng và hồ sơ nhân sự của trung tâm. **Khác `SALES`:**
HR tuyển *nhân viên*, SALES tuyển *học viên*.

**Làm được gì**

- Đăng tin tuyển dụng, quản lý bảng ứng viên (kanban), đặt lịch và mở phòng phỏng vấn,
  chuyển ứng viên thành nhân viên chính thức.
- Quản lý kho giáo viên (thêm, sửa, khoá).
- Quản lý nhân viên (tạo, sửa, khoá).

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/admin/recruitment` | `/api/partner/job-posts/**` (gồm applications, interviews) | `SecurityConfig.java:200-201` + `Endpoints.java:424-435` |
| `/admin/teachers` | `/api/partner/teachers/**` | `TeacherManagementController.java:77-171` |
| `/admin/staff` | `/api/partners/{partnerId}/staff/**` | `PartnerController.java:244-295` |
| `/admin/my-payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |

Menu: `libs/role-config.ts:813-828` (đúng 1 nhóm) · Route cho phép: `libs/role-routes.ts:540-547`

Khi tuyển ứng viên thành nhân viên, hệ thống tự ánh xạ loại nhân viên sang vai trò hệ thống:
`services/impl/JobApplicationServiceImpl.java:605-610`.

**Quan hệ cấp bậc**

- Quản lý: hồ sơ nhân viên và giáo viên trong phạm vi tenant của mình.
- Bị ai quản lý: chủ trung tâm (`CENTER`/`COMPLEX`).

**Ràng buộc đặc biệt**

- **Không có trang tổng quan**, vào thẳng `/admin/recruitment` (`libs/role-routes.ts:369`).
- Không đụng lớp, học viên, phễu tư vấn, KPI — phạm vi hẹp có chủ đích
  (ghi chú `role-config.ts:815-817`).
- **Không có trong danh sách được vào chat trường** (`ChatController.java:114`) — xem cảnh báo **F5**.

---

### D12. `GATE_SCANNER` — Nhân viên quét cổng

**Khai báo:** `UserRole.java:18` · `StaffRole.java:14`
**Không có** trong enum vai trò của web quản trị (`types/auth.types.ts:1-24`) — cố tình.

**Là ai:** người đứng ở cổng ra vào, quét thẻ MoovPass và vé sự kiện của khách.

**Làm được gì**

- Quét thẻ MoovPass để trừ lượt vào (`/api/auth/checkin`).
- Tra cứu thẻ **không trừ lượt** (`/api/moovpass/lookup`).
- Xem bảng thống kê lượt quét và lịch sử quét trong ngày của chính mình.
- Quét vé vào sự kiện.

**Đường dẫn và API**

| Ứng dụng | API | Khai báo quyền |
|---|---|---|
| `moovpark-staff-web` (PWA riêng) | `/api/moovpass/scan-dashboard` | `Endpoints.java:402-405` + `SecurityConfig.java:262` |
| " | `/api/moovpass/lookup` | như trên |
| " | `/api/auth/checkin`, `/api/auth/checkin-history`, `/api/auth/getListClass` | `AuthController.java:250,319,348,375` |
| " | `/api/event-check-in/scan` | `EventCheckInController.java:36` |

Danh sách endpoint dùng thật: `moovpark-staff-web/src/lib/api/repositories.ts:25-70`

**Quan hệ cấp bậc:** là nhân viên của một trung tâm hoặc chi nhánh, do chủ trung tâm/HR tạo.
Không quản lý ai.

**Ràng buộc đặc biệt — chặt nhất hệ thống**

- **Bị chặn đăng nhập web quản trị.** `services/impl/AuthServiceImpl.java:189-192` trả lỗi
  `RESTRICTED_ROLE` với thông điệp "Gate Scanner role is restricted to mobile app only".
  Web cũng tự chặn lần hai: `libs/jwt-utils.ts:87-89` trả `null` cho `GATE_SCANNER`.
- Đăng nhập qua `POST /api/auth/app/login` với `clientType: 'Staff'`
  (`moovpark-staff-web/src/lib/api/auth.ts:17-26`).
- **Không nằm trong nhóm `STAFF_ROLES`** (`Endpoints.java:177-178`) nên không chạm được bất kỳ
  API quản trị tenant nào — phải liệt kê riêng đúng những gì cần
  (`Endpoints.java:248-253`, `SCANNER_ROLES`).
- **Không được vào `/api/moovpass/keys` và `/api/moovpass/scan-history`** — đó là quản trị và
  kiểm toán, không phải việc quét cổng (ghi chú `Endpoints.java:399-401`).
- Ngoại lệ duy nhất: **được đăng nhập Academy** để học, dù bị chặn ở web quản trị
  (`AuthServiceImpl.java:245-250`).
- Bị chặn khỏi ứng dụng `moovpark-center-web` bằng thông báo riêng
  (`moovpark-center-web/src/libs/http/auth.ts:161-163`).

---

### D13. `TEACHER` — Giáo viên

**Khai báo:** `UserRole.java:19` · Không có trong enum vai trò web quản trị (cố tình —
`types/auth.types.ts:87`)

**Là ai:** giáo viên đứng lớp. Dùng ứng dụng riêng (`moovpark-teacher-web` / app di động),
không vào web quản trị.

**Làm được gì**

- Xem lớp mình dạy, danh sách học viên, lịch dạy, bài giảng.
- Điểm danh học viên.
- Giao bài tập và **chấm điểm** bài nộp.
- Soạn báo cáo tiến độ, đánh giá học viên; nháp nhận xét bằng Moov AI.
- Mở và kết thúc lớp học trực tuyến.
- Chat với phụ huynh và với trường.
- Xem phiếu lương của chính mình và ví cá nhân.

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/classes`, `/class` | `/api/app/teachers/**`, `/api/app/classes` | `AppTeacherController.java:55-282`, `SecurityConfig.java:258` |
| `/attendance` | `/api/app/attendance/**` | `AttendanceController.java:62-88,206-325` |
| `/assignments` | `/api/app/assignments/**` | `AssignmentController.java:191-287` |
| `/assignments` (chấm điểm) | `PATCH /api/app/assignments/submissions/{id}/grade` | `AssignmentController.java:287-300` |
| `/reports` | `/api/reports`, `/api/report-templates` (đọc) | `ReportController.java:125-202` |
| `/reviews` | `/api/app/reviews/target`, `/api/app/reviews/teacher/{id}` | `ReviewController.java:88,100` |
| `/live` | `/api/hybelive/**` | `HybeLiveController.java:88,122-216` |
| `/messages`, `/chat` | `/api/app/chat/**` | `SecurityConfig.java:253-256` |
| `/payslip` | `/api/partner/payroll/me/**` | `SecurityConfig.java:271-273` |
| `/wallet` | `/api/partners/{partnerId}/wallet` (đọc) | `WalletController.java:42-66` (ghi: chỉ chủ trường) |

Đăng nhập: `POST /api/auth/app/login` với `clientType: 'Teacher'`
(`moovpark-teacher-web/src/libs/http/auth.ts:25`)

**Quan hệ cấp bậc**

- Bị ai quản lý: chủ trung tâm, học vụ (`ACADEMIC`) và nhân sự (`HR`) — họ tạo, sửa, khoá
  hồ sơ giáo viên (`TeacherManagementController.java:77-171`).
- Được chủ khu hoặc học vụ phân công vào từng chi nhánh
  (`SecurityConfig.java:233`; bảng `teacher_zone_assignments`).

**Ràng buộc đặc biệt**

- **Chỉ chấm được bài của chính lớp mình dạy** — `AssignmentController.java:299-301` so sánh
  `teacherId` với `assignment.teacherId`.
- Giáo viên thuộc **kho của trung tâm mẹ**, nhưng chỉ nhìn thấy mẫu báo cáo/chứng chỉ của
  các chi nhánh mình **được phân công**, không phải toàn bộ tổ hợp
  (`services/TemplateScopeResolver.java:91-103`).
- Trong token, khoá `partnerId` mang giá trị **trung tâm gốc**, không phải chi nhánh
  (`security/TokenClaimsBuilder.java:144-146`).
- Bị chặn khỏi web quản trị ở tầng ánh xạ vai trò (`libs/jwt-utils.ts:91-94`).

---

### D14. `PARENT` — Phụ huynh

**Khai báo:** `UserRole.java:20` · Không có trong enum vai trò web quản trị (cố tình)

**Là ai:** phụ huynh của học viên. Dùng ứng dụng `moovpark-family-web` hoặc app di động.

**Làm được gì**

- Xem lịch học, điểm danh, bài tập và kết quả, báo cáo tiến độ, chứng chỉ **của con mình**.
- Xin nghỉ phép cho con.
- Xem khoản học phí phải đóng, thanh toán online, gửi ảnh chuyển khoản.
- Xin nạp thêm buổi vào thẻ MoovPass (chờ trung tâm duyệt rồi mới trả tiền).
- Xem ví và thẻ MoovPass.
- Chat với giáo viên và với trường; vào lớp học trực tuyến.
- Đánh giá giáo viên và khoá học.
- Gửi yêu cầu xoá dữ liệu của con (quyền được lãng quên).

**Đường dẫn và API**

| Màn hình | API | Khai báo quyền |
|---|---|---|
| `/home`, `/schedule` | `/api/app/parents/**`, `/api/app/classes` | `ParentController.java:56-97`, `AppClassController.java:41` |
| `/attendance` | `/api/app/attendance/**` | `AttendanceController.java:115,158,184` |
| `/assignments` | `/api/app/assignments/**` | `AssignmentController.java:111,134,170` |
| `/reports`, `/certificates` | `/api/reports/{id}`, `/api/app/certificates/for-student`, `/api/certificates/{id}/certificate.pdf` | `ReportController.java:112`, `CertificateController.java:205-221` |
| `/tuition-payments` | `/api/app/tuition-charges/**`, `/api/app/payment-intents` | `AppTuitionChargeController.java:36-55`, `AppPaymentIntentController.java:37` |
| (gửi ảnh chuyển khoản) | `/api/app/manual-payments/**` | `AppManualPaymentProofController.java:41-85` |
| `/cards-list`, `/wallet` | `/api/app/moovpass/**` | `AppMoovPassTopUpController.java:37-75`, `MoovPassController.java:91` |
| `/reviews` | `/api/app/reviews`, `/api/app/reviews/mine` | `ReviewController.java:54,72` |
| `/live-join` | `/api/hybelive/**` | `HybeLiveController.java:122-199` |
| `/chat` | `/api/app/chat/**` | `SecurityConfig.java:253-256` |
| `/privacy` | `/api/app/data-deletion-requests` | `AppDataDeletionRequestController.java:35,43` |
| (hỏi Moov AI) | `/api/app/ai-context/**` | `AiParentContextController.java:64,85` |

Đăng nhập: `POST /api/auth/app/login` với `clientType: 'Parent'`
(`moovpark-family-web/src/lib/api/auth.ts:41`)

**Quan hệ cấp bậc**

- Bị ai quản lý: nhân viên trung tâm (lễ tân, kinh doanh, học vụ) tạo và sửa hồ sơ học viên
  gắn với phụ huynh.
- Không quản lý ai. Là "khách hàng cuối" của hệ thống.

**Ràng buộc đặc biệt**

- **Chỉ xem được dữ liệu của chính con mình.** Ví dụ chứng chỉ:
  `CertificateController.java:210-215` so `parentId` với `student.parentId` rồi mới cho đọc.
- Yêu cầu nạp buổi MoovPass **không tự động thành công** — phải được lễ tân hoặc chủ trường
  duyệt, chốt số buổi và giá, rồi phụ huynh mới trả tiền được
  (`MoovPassTopUpRequestController.java:41-55`, `AppMoovPassTopUpController.java:73-74`).
- Yêu cầu xoá dữ liệu phải được chủ trung tâm duyệt; duyệt xong là **ẩn danh hoá ngay,
  không hoàn tác được** (ghi chú `libs/role-config.ts:508-510`).

---

### D15. `INVESTOR` — Nhà đầu tư / bên xin nhượng quyền

**Khai báo:** không nằm trong `UserRole`. Được cấp ngay lúc tra tài khoản:
`config/AppConfig.java:160-169` (`roles("INVESTOR")`), bảng `investments`.

**Là ai:** cá nhân hoặc doanh nghiệp đang xin mở nhượng quyền MoovPark. Đăng nhập qua
cổng riêng `portal.moovpark.com`.

**Làm được gì**

- Xem hồ sơ nhượng quyền của mình, lộ trình và các mốc thời gian.
- Đặt lịch gặp và vào phòng họp trực tuyến.
- Đọc tài liệu, xem các phiên bản, để lại bình luận, chấp nhận điều khoản.
- Ký hợp đồng điện tử (DocuSign), gửi yêu cầu đàm phán, tải lên bản hợp đồng giấy.
- Chạy mô phỏng hiệu quả đầu tư (ROI) và xuất PDF.

**Đường dẫn và API**

| Nhóm | API | File |
|---|---|---|
| Đăng nhập, quên mật khẩu | `POST /api/portal/auth/login`, `/forgot-password` | `portal/PortalAuthController.java:38,111` |
| Hồ sơ của tôi | `/api/portal/profile` | `portal/PortalProfileController.java:120-285` |
| Lộ trình, mốc thời gian | `/api/portal/journey`, `/api/portal/timeline` | `portal/PortalJourneyController.java`, `PortalTimelineController.java` |
| Đặt lịch gặp | `/api/portal/booking/**` | `portal/PortalBookingController.java:50-86` |
| Hợp đồng | `/api/portal/contract/**` | `portal/PortalContractController.java:53-178` |
| Tài liệu, phiên bản, bình luận | `/api/portal/document*`, `/api/portal/documents/**` | `portal/PortalDocument*Controller.java` |
| Ký điện tử | `/api/portal/docusign/**` | `portal/PortalDocusignController.java` |
| Mô phỏng ROI | `/api/portal/roi/**` | `portal/PortalRoiController.java:20-36` |
| Người hỗ trợ được giao | `/api/portal/success-manager` | `portal/PortalSuccessManagerController.java` |

**Quan hệ cấp bậc**

- Bị ai quản lý: `SYSTEM_SALES` (người phụ trách đàm phán), `SYSTEM_ACCOUNTANT` (duyệt tài chính,
  thu tiền), `SYSTEM_ADMIN` (toàn quyền).
- Sau khi hồ sơ được duyệt, tài khoản tenant (`CENTER`/`COMPLEX`) mới được khởi tạo — đó là
  một tài khoản **khác**, không phải tài khoản portal này.

**Ràng buộc đặc biệt**

- Dây chuyền bảo mật **riêng hoàn toàn**: `SecurityConfig.java:43-68`. Mọi đường dẫn
  `/api/portal/**` bắt buộc vai trò `INVESTOR`, trừ 5 đường công khai
  (`Endpoints.java:475-481`: đăng nhập, quên mật khẩu, đăng ký, token khách, webhook DocuSign).
- Token nhà đầu tư tra ở bảng `investments`, **không dùng chung bảng `users`** — lý do ghi rõ
  ở `AppConfig.java:143-152`: trước đây trùng email làm đăng nhập sai vai trò.

---

### D16. `AFFILIATE` — Đối tác giới thiệu (KOL)

**Khai báo:** không nằm trong `UserRole`. Cấp tại `config/AppConfig.java:171-197`, bảng
`affiliate_accounts`.

**Là ai:** người giới thiệu khách hàng cho MoovPark và nhận hoa hồng.

**Làm được gì**

- Xem bảng điều khiển: lượt nhấp, khách đã giới thiệu, hoa hồng.
- Cập nhật hồ sơ nhận chi (tên hiển thị, số điện thoại, ngân hàng, mã số thuế).
- Tải lên và nộp chứng từ KYC (căn cước, đăng ký kinh doanh, xác nhận ngân hàng).
- Đổi mật khẩu.

**Đường dẫn và API**

| Nhóm | API | File |
|---|---|---|
| Đăng nhập, quên mật khẩu | `/api/affiliate/auth/**` | `AffiliateAuthController.java:41` |
| Bảng điều khiển, hồ sơ | `GET/PATCH /api/affiliate/me` | `AffiliateSelfController.java:68,78` |
| Chứng từ KYC | `/api/affiliate/me/documents`, `/me/upload` | `AffiliateSelfController.java:122-158` |
| Đổi mật khẩu | `POST /api/affiliate/me/change-password` | `AffiliateSelfController.java:183` |
| Tự đăng ký (công khai) | `POST /api/public/affiliate/register` | `Endpoints.java:132-133` |
| Ghi nhận lượt nhấp (công khai) | `POST /api/public/affiliate/clicks` | `Endpoints.java:130-131` |

**Quan hệ cấp bậc:** do `SYSTEM_ADMIN` duyệt hồ sơ, đặt tỷ lệ hoa hồng và chi tiền
(`AdminAffiliateController.java:63`). Không quản lý ai.

**Ràng buộc đặc biệt**

- Dây chuyền bảo mật riêng: `SecurityConfig.java:82-104`.
- **Hồ sơ chưa duyệt / bị từ chối / bị đình chỉ không được cấp token** — chặn ngay tầng tra
  tài khoản để không có đường vòng nào lọt qua (`AppConfig.java:173-181`).
- Affiliate loại "đối tác" hoặc "nhà đầu tư" **không có mật khẩu riêng** (đăng nhập bằng tài
  khoản tenant/portal) — cũng bị lọc ở tầng này (`AppConfig.java:186-188`).
- Cổng tự phục vụ cũ dành cho tenant (`/api/partner/affiliate/**`) đã bị **đóng lại, chỉ
  `SYSTEM_ADMIN` vào được** (`Endpoints.java:150-153`).

---

### D17. `TALENT` — Ứng viên tuyển dụng

**Khai báo:** không nằm trong `UserRole`. Cấp tại `config/AppConfig.java:199-220`, bảng
`talent_profiles`.

**Là ai:** người tìm việc trên `talent.moovpark.com`.

**Làm được gì**

- Tạo và cập nhật hồ sơ, tải CV lên.
- Nộp đơn ứng tuyển vào tin tuyển dụng.
- Lưu / bỏ lưu tin.
- Xem lịch phỏng vấn và lấy vé vào phòng phỏng vấn trực tuyến.

**Đường dẫn và API**

| Nhóm | API | File |
|---|---|---|
| Đăng nhập bằng mã OTP | `/api/talent/auth/**` | `TalentAuthController.java:22`, `services/impl/TalentAuthServiceImpl.java:111-112` |
| Hồ sơ, CV | `GET/PUT /api/talent/me`, `POST /api/talent/me/cv` | `TalentSelfController.java:57-90` |
| Nộp đơn | `POST /api/talent/jobs/{slug}/apply` | `TalentSelfController.java:110-111` |
| Đơn của tôi, tin đã lưu | `/api/talent/me/applications`, `/me/saved-jobs` | `TalentSelfController.java:122-189` |
| Phỏng vấn | `/api/talent/me/interviews`, `/join-token` | `TalentSelfController.java:211-249` |
| Xem tin công khai | `GET /api/public/job-posts/**` | `Endpoints.java:24` |

**Quan hệ cấp bậc:** được `HR` của từng trung tâm xử lý hồ sơ, đặt lịch phỏng vấn và tuyển
(`SecurityConfig.java:200-201`). `SYSTEM_ADMIN` quản lý danh mục ngành nghề và lead từ trang
tuyển dụng (`AdminJobCategoryController.java:25`, `Endpoints.java:149`).

**Ràng buộc đặc biệt**

- Dây chuyền bảo mật riêng: `SecurityConfig.java:116-138`.
- **Đăng nhập bằng mã OTP gửi qua email**, không dùng mật khẩu — nên không có bộ so mật khẩu
  riêng, tài khoản chỉ dùng để xác thực lại token (`AppConfig.java:199-212`).
- Xem tin và danh mục ngành nghề **không cần đăng nhập**; chỉ **nộp hồ sơ** mới bắt buộc
  đăng nhập (`Endpoints.java:113-115`).

---

## E. Các luồng nghiệp vụ nhiều vai trò phối hợp

### E1. Từ "phụ huynh quan tâm" đến "học viên đã đóng tiền"

Đây là luồng có nhiều vai trò nhất, và cũng là nơi thể hiện rõ nguyên tắc **tách vai người bán
và người thu tiền**.

```mermaid
sequenceDiagram
    autonumber
    actor PH as Phụ huynh
    participant WEB as Trang web công khai<br/>của trung tâm
    participant SL as SALES<br/>Kinh doanh
    participant RC as RECEPTION<br/>Lễ tân
    participant AT as ACCOUNTANT<br/>Kế toán
    participant CT as CENTER hoặc COMPLEX<br/>Chủ trung tâm

    PH->>WEB: Điền form quan tâm
    WEB->>SL: Tạo lead mới<br/>POST /api/public/tenants/{slug}/leads
    Note over WEB,SL: Không cần đăng nhập<br/>PublicLeadController.java:57-58

    SL->>SL: Gọi, nhắn, ghi nhật ký, hẹn theo dõi<br/>/api/partner/leads/**
    Note over SL: SecurityConfig.java:204-205<br/>chỉ SALES và chủ trường

    SL->>RC: Chốt được, tạo đơn đăng ký<br/>POST /api/partner/registrations
    Note over SL: SALES tạo được đơn<br/>Endpoints.java:239-246

    SL--xSL: KHÔNG được tự duyệt đơn của mình
    Note over SL: PartnerRegistrationController.java:187-192<br/>separation of duties

    RC->>RC: Chọn gói học phí cho đơn<br/>GET /api/partner/tuition-plans
    Note over RC: Chỉ ĐỌC, sửa giá bị chặn<br/>TuitionPlanController.java:135-142

    PH->>RC: Chuyển khoản, đưa biên lai
    RC->>RC: Xác nhận đã nhận tiền<br/>POST /api/partner/registrations/confirm-invoice
    Note over RC: Qua 2 cổng: không phải SALES,<br/>và vai trò nằm trong finance_settings<br/>FinanceSettingsServiceImpl.java:66-82

    RC->>PH: Duyệt đơn, cấp thẻ MoovPass<br/>PATCH /api/partner/registrations/{id}/approve

    AT->>AT: Đối chiếu sao kê<br/>/api/partner/collection/**
    AT->>AT: Xuất hoá đơn VAT<br/>/api/admin/vat-invoice-requests
    Note over AT: SecurityConfig.java:212-213<br/>Lễ tân KHÔNG có quyền này

    CT->>CT: Xem doanh thu<br/>/api/partner/revenue
    Note over CT: SecurityConfig.java:236<br/>chỉ chủ trường và chủ chi nhánh
```

**Điểm cần nhớ**

- Ba vai trò chạm vào tiền ở ba khâu khác nhau: SALES **không** chạm, RECEPTION **xác nhận**,
  ACCOUNTANT **xuất hoá đơn**. Đây là thiết kế có chủ đích, không phải thiếu sót.
- Chủ trung tâm cấu hình lại được ai bấm "đã nhận tiền", nhưng **chỉ chọn giữa Lễ tân và Kế toán**
  (`models/FinanceSettings.java:21`).

---

### E2. Phụ huynh xin nạp thêm buổi vào thẻ MoovPass

Luồng này cho thấy nguyên tắc "xin trước, duyệt giữa, trả tiền sau".

```mermaid
sequenceDiagram
    autonumber
    actor PH as PARENT<br/>Phụ huynh
    participant APP as Ứng dụng gia đình
    participant RC as RECEPTION<br/>Lễ tân
    participant PAY as Cổng thanh toán<br/>PayOS, VNPAY, Stripe
    participant GS as GATE_SCANNER<br/>Quét cổng

    PH->>APP: Mở thẻ, xem báo giá tham khảo
    APP->>APP: GET /api/app/moovpass/cards/{keyId}/top-up-quote
    Note over APP: AppMoovPassTopUpController.java:35-36<br/>chỉ PARENT

    PH->>RC: Gửi yêu cầu nạp buổi<br/>POST /api/app/moovpass/cards/{keyId}/top-up-requests
    Note over PH,RC: Trạng thái PENDING, CHƯA trả tiền

    RC->>RC: Duyệt, chốt số buổi và giá<br/>POST /api/partner/moovpass-topup-requests/{id}/approve
    Note over RC: SecurityConfig.java:265-266<br/>chủ trường và Lễ tân<br/>Chi nhánh cần MANAGE_MOOVPASS

    alt Lễ tân từ chối
        RC-->>PH: Từ chối, phụ huynh xin lại được
        Note over RC: MoovPassTopUpRequestController.java:50-51
    else Lễ tân duyệt
        PH->>APP: Bấm thanh toán
        APP->>PAY: POST /api/app/moovpass/top-up-requests/{id}/payment-intent
        Note over APP: AppMoovPassTopUpController.java:73-74<br/>chỉ yêu cầu ĐÃ DUYỆT mới sinh được link
        PAY-->>APP: Trả tiền xong, cộng buổi vào thẻ
    end

    PH->>GS: Đưa thẻ tại cổng
    GS->>GS: Quét, trừ 1 lượt<br/>POST /api/auth/checkin
    Note over GS: AuthController.java:250<br/>chỉ RECEPTION và GATE_SCANNER
```

**Điểm cần nhớ**

- Phụ huynh **không thể tự nạp tiền rồi cộng buổi** — phải qua bước duyệt của trung tâm.
- Nhân viên quét cổng chỉ trừ lượt: **không** cấp thẻ, **không** nạp buổi, **không** xem lịch sử
  quét toàn trung tâm (`Endpoints.java:399-401`).

---

### E3. Lương chi nhánh: đề xuất từ dưới lên, duyệt chi từ trên xuống

```mermaid
sequenceDiagram
    autonumber
    participant BR as PARTNER hoặc ACCOUNTANT<br/>tại chi nhánh
    participant ROOT as CENTER, COMPLEX<br/>hoặc ACCOUNTANT tại trung tâm mẹ
    participant NV as Nhân viên và giáo viên

    Note over BR: Cần quyền uỷ quyền<br/>PREPARE_BRANCH_PAYROLL

    BR->>BR: Xem nhân sự chi nhánh<br/>GET /api/partner/payroll/branch-proposals/staff
    BR->>ROOT: Gửi đề xuất phụ cấp, thưởng, trừ<br/>POST /api/partner/payroll/branch-proposals
    Note over BR,ROOT: Trạng thái PENDING<br/>BranchPayrollProposal.java:25

    ROOT->>ROOT: Xem hàng chờ<br/>GET /api/partner/payroll/branch-proposals/pending

    alt Từ chối
        ROOT-->>BR: POST /api/partner/payroll/branch-proposals/{id}/reject
    else Duyệt
        ROOT->>ROOT: POST /api/partner/payroll/branch-proposals/{id}/approve
    end

    ROOT->>ROOT: Tạo kỳ lương tháng<br/>POST /api/partner/payroll/periods/generate
    Note over ROOT: PayrollServiceImpl.java:1236-1244<br/>chỉ chủ trường HOẶC kế toán gắn ở trung tâm mẹ

    ROOT->>ROOT: Khoá kỳ: DRAFT sang LOCKED
    ROOT->>ROOT: Duyệt chi: LOCKED sang APPROVED
    ROOT->>ROOT: Đánh dấu đã chi: APPROVED sang PAID

    NV->>NV: Xem phiếu lương của mình<br/>GET /api/partner/payroll/me/periods/{id}/payslip
    Note over NV: SecurityConfig.java:271-273<br/>mọi vai trò nhân sự và TEACHER<br/>chỉ thấy kỳ đã duyệt chi
```

**Điểm cần nhớ**

- Chi nhánh **chỉ đề xuất**, không tự chi. Trung tâm mẹ là bên duyệt và bên chi.
- Kế toán thấy bảng lương hay không **phụ thuộc vị trí gắn tài khoản**, không phụ thuộc vai trò:
  gắn ở trung tâm mẹ thì quản cả kỳ lương, gắn ở chi nhánh thì chỉ gửi đề xuất
  (`libs/role-config.ts:148-162`, `PayrollServiceImpl.java:1239`).
- Chủ trung tâm **không có phiếu lương của chính mình** vì không có hồ sơ nhân viên
  (ghi chú `libs/role-config.ts:523-526`).

---

### E4. Trung tâm mẹ uỷ quyền cho chi nhánh tự quản

```mermaid
sequenceDiagram
    autonumber
    participant ROOT as CENTER hoặc COMPLEX<br/>Chủ trung tâm
    participant BR as PARTNER<br/>Chủ chi nhánh
    participant STAFF as Nhân viên chi nhánh
    participant BE as Backend

    ROOT->>BE: Bật MANAGE_STAFF cho chi nhánh X
    Note over BE: Ghi vào cột partners.delegated_capabilities<br/>migration V20260606_01

    BR->>BE: Đăng nhập
    BE-->>BR: Token kèm danh sách quyền, claim delegatedCaps
    Note over BE: TokenClaimsBuilder.java:125-133

    BR->>BR: Menu Nhân viên hiện ra
    Note over BR: libs/role-config.ts:213-236<br/>filterMenuByCapabilities

    BR->>BE: Tạo nhân viên mới
    BE->>BE: Kiểm tra lần hai ở tầng nghiệp vụ
    Note over BE: DelegationGuard.java:43-58<br/>KHÔNG tin vào giao diện

    alt Chưa được uỷ quyền
        BE-->>BR: Từ chối: chi nhánh chưa được trung tâm uỷ quyền
    else Đã được uỷ quyền
        BE-->>BR: Tạo thành công
    end

    STAFF->>BE: Nhân viên chi nhánh mở màn Học viên
    Note over BE: Chỉ MANAGE_MOOVPASS và MANAGE_BANK_ACCOUNTS<br/>ràng buộc cả nhân viên chi nhánh.<br/>Các quyền khác chỉ ràng buộc chủ chi nhánh.<br/>StudentAccessContext.java:4-9<br/>libs/role-routes.ts:326-355
    BE-->>STAFF: Cho vào: lễ tân, kinh doanh vẫn làm việc theo vai trò
```

**Điểm cần nhớ**

- Uỷ quyền gắn vào **chi nhánh**, không gắn vào người. Bật cho chi nhánh X thì mọi tài khoản
  chủ ở X đều có.
- Giao diện ẩn menu chỉ để gọn mắt. **Chốt thật luôn ở backend** — `DelegationGuard`.
- Hai quyền `MANAGE_MOOVPASS` và `MANAGE_BANK_ACCOUNTS` chặn cả ở tầng **đọc**, nên chưa được
  uỷ quyền thì mọi người ở chi nhánh mở trang là báo lỗi. Chín quyền còn lại chỉ chặn tầng **ghi**.

---

## F. Cảnh báo phát hiện được

> Mỗi mục ghi rõ: thấy gì, ở đâu, hậu quả thực tế. Đây là ghi nhận từ đọc mã nguồn,
> **chưa chạy thử trên hệ thống đang hoạt động**.

### F1. Học vụ thấy menu "Bảng giá học phí" nhưng backend từ chối — 🔴 lỗi hiển thị

**Thấy gì:** giao diện web cho vai trò `ACADEMIC` cả mục menu lẫn quyền vào đường dẫn
`/admin/tuition-plans`, nhưng backend **không** có `ACADEMIC` trong danh sách cho phép.

| Bên | Khai báo | File |
|---|---|---|
| Frontend — menu | mục `tuitionPlans` trong `ACADEMIC_MENU` | `moovpark-web/src/libs/role-config.ts:733` |
| Frontend — route | `"/admin/tuition-plans"` trong `ROLE_ALLOWED_ROUTES[ACADEMIC]` | `moovpark-web/src/libs/role-routes.ts:620` |
| Backend — đường dẫn | `CENTER, COMPLEX, PARTNER, RECEPTION, SALES` — **không có ACADEMIC** | `security/SecurityConfig.java:228-229` |
| Backend — từng hàm | `hasAnyRole('CENTER','COMPLEX','PARTNER','RECEPTION','SALES')` | `controllers/TuitionPlanController.java:44` |

**Hậu quả:** học vụ bấm vào menu sẽ gặp lỗi 403 và không hiểu vì sao. Đây là lỗi *trải nghiệm*,
không phải lỗ hổng — backend đang chặn đúng.

**Cần quyết định:** bỏ mục menu khỏi `ACADEMIC_MENU`, hoặc thêm `ACADEMIC` vào cả hai chỗ của
backend nếu nghiệp vụ thực sự muốn học vụ đọc được bảng giá.

---

### F2. "Chỉ xem" của Lễ tân và Kinh doanh chỉ tồn tại ở giao diện — 🔴 thiếu chốt backend

**Thấy gì:** web khai báo `RECEPTION` và `SALES` chỉ được **xem** Lớp học, Lịch học, Bảng giá
(`moovpark-web/src/libs/use-role-permissions.ts:40-47`). Nhưng ở backend:

- **Bảng giá** *có* chốt thật: `TuitionPlanController.java:135-142` chặn cứng hai vai trò này. ✅
- **Lớp học** *không có* chốt: `controllers/ClassController.java` không có `@PreAuthorize` nào;
  `CORE_SCHOOL_ROUTES` (`security/Endpoints.java:181-189`) cho cả `RECEPTION` lẫn `SALES`;
  `services/impl/ClassServiceImpl.java` cũng không kiểm tra vai trò. ❌
- **Lịch học** *không có* chốt: `ScheduleController.java:54` cho cả `RECEPTION` và `SALES`. ❌

**Hậu quả:** lễ tân hoặc nhân viên kinh doanh gọi thẳng API (không qua giao diện) vẫn
**tạo, sửa, xoá được lớp học và lịch học**. Giao diện chỉ ẩn nút.

**Cần quyết định:** nếu "chỉ xem" là quy tắc nghiệp vụ thật, phải thêm chốt ở backend giống
cách bảng giá đã làm. Nếu chỉ là gợi ý giao diện, nên ghi rõ trong mã để người sau không
hiểu nhầm là đã có bảo vệ.

---

### F3. Danh sách chứng chỉ và báo cáo nhận `partnerId` từ phía người gọi — 🔴 rủi ro đọc chéo trung tâm

**Thấy gì:** các API danh sách dưới đây **không** khai báo vai trò nào, chỉ cần đăng nhập:

| API | File |
|---|---|
| `GET /api/certificates?partnerId=...` | `controllers/CertificateController.java:79-92` |
| `GET /api/certificates/all?partnerId=...` | `controllers/CertificateController.java:70-77` |
| `GET /api/certificates/search?partnerId=...` | `controllers/CertificateController.java:94-102` |
| `GET /api/reports?partnerId=...` | `controllers/ReportController.java:91-98` |
| `GET /api/reports/page?partnerId=...` | `controllers/ReportController.java:100-109` |

Cả hai controller đều gọi `resolveRootTenantId(user, partnerId)` →
`services/TemplateScopeResolver.java:63-107`. Hàm này dò lần lượt hồ sơ Partner → Staff → Teacher.
Người dùng **không thuộc ba loại đó** (ví dụ phụ huynh) rơi vào nhánh cuối, dòng 105-106:
*"Unknown principal → fallback (JWT rootTenantId), xem all-branches"* — và giá trị fallback
chính là tham số `partnerId` do phía gọi truyền lên.

Đồng thời, `/api/certificates` và `/api/reports` **không nằm trong** bất kỳ nhóm đường dẫn nào
của `SecurityConfig`. Ghi chú ở `security/Endpoints.java:441-446` nói rõ là cố tình "chừa lại"
để phụ huynh đọc được, nên chúng rơi vào `anyRequest().authenticated()` (`SecurityConfig.java:278`).

**Hậu quả:** một tài khoản phụ huynh hợp lệ có thể đổi `partnerId` trong địa chỉ API để đọc
danh sách chứng chỉ hoặc báo cáo của **trung tâm khác**.

**Lưu ý quan trọng:** hai API *chi tiết* đã được bảo vệ đúng —
`CertificateController.java:205-221` và `assertReportReadable` trong `ReportController` đều
kiểm tra phụ huynh có đúng là cha mẹ của học viên đó không. Vấn đề chỉ nằm ở **danh sách**.

**Cần quyết định:** chặn `PARENT`/`TEACHER` khỏi các API danh sách này, hoặc sửa
`TemplateScopeResolver` để nhánh cuối không tin vào `partnerId` từ phía gọi.

---

### F4. `/api/translation-reviews` mở dữ liệu mọi trung tâm cho người không phải chủ — 🔴 rủi ro đọc chéo trung tâm

**Thấy gì:** đường dẫn này chỉ yêu cầu đăng nhập — ghi chú `security/Endpoints.java:508-509`
xếp nó vào nhóm "[C] Chỉ JWT authenticated". Phạm vi dữ liệu tính tại
`controllers/TranslationReviewController.java:151-176`:

- `scopePartnerId(user)`: nếu là `SYSTEM_ADMIN` → trả `null` (xem tất cả); còn lại →
  `resolvePartnerId(user)`.
- `resolvePartnerId(user)`: gọi `partnerService.findByUserId(...)`, và **`catch (Exception) → return null`**.

Cột `Partner.userId` chỉ tồn tại với **tài khoản chủ** (Center/Complex/Partner). Nhân viên có
hồ sơ `Staff`, không có hồ sơ `Partner` — nên `findByUserId` không tìm thấy và trả `null`.

Ở tầng dịch vụ, `partnerId == null` nghĩa là lấy hết:
`services/impl/TranslationReviewServiceImpl.java:55-57` → `reviewRepository.findAll()`.

**Hậu quả:** mọi tài khoản không phải chủ trung tâm — lễ tân, học vụ, kinh doanh, kế toán,
nhân sự, và cả giáo viên / phụ huynh — gọi `GET /api/translation-reviews` sẽ nhận bản dịch
của **toàn bộ trung tâm trong hệ thống**, đúng bằng phạm vi của `SYSTEM_ADMIN`.

**Cần quyết định:** `resolvePartnerId` nên dò tiếp hồ sơ `Staff` như `CallerContextService`
đã làm (`services/CallerContextService.java:30-40`), và khi vẫn không ra thì **từ chối**
thay vì trả `null`.

---

### F5. Nhân sự (HR) bị bỏ sót khỏi danh sách chat trường — 🟡 nhỏ

`controllers/ChatController.java:114` liệt kê
`CENTER, COMPLEX, PARTNER, RECEPTION, SALES, ACADEMIC, ACCOUNTANT` — **thiếu `HR`**.
Trong khi đó `/api/partner/chat/**` (`security/Endpoints.java:268-270`) lại dùng nhóm
`STAFF_ROLES`, mà nhóm này **có** `HR` (`Endpoints.java:177-178`).

**Hậu quả:** HR vào được kênh phòng ban qua `SchoolChatController` nhưng gặp 403 ở một số API
chat khác. Menu của HR (`moovpark-web/src/libs/role-config.ts:813-828`) không có mục chat nên
hiện chưa ai gặp, nhưng hai danh sách đang lệch nhau.

---

### F6. Bảng tóm tắt phân quyền ở cuối `Endpoints.java` đã lỗi thời — 🟡 nhỏ

File `security/Endpoints.java:483-533` có một bảng tóm tắt viết bằng chú thích. Ít nhất hai chỗ
không còn đúng:

1. **Dòng 529** viết *"CÒN LẠI cần rà: `/api/app/assignments/.../grade` hiện TEACHER+PARENT qua
   path — nên siết TEACHER-only ở method"*. Việc này **đã làm rồi**:
   `controllers/AssignmentController.java:287` đã có `@PreAuthorize("hasRole('TEACHER')")`.
2. **Dòng 495** viết *"Staff group → STAFF_ROUTES → ClassController, StudentController,
   CourseDataController"*. Ba controller này đã chuyển sang `CORE_SCHOOL_ROUTES`
   (`Endpoints.java:181-189`) và `CURRICULUM_ROUTES` (`Endpoints.java:191-193`), với danh sách
   vai trò **hẹp hơn** `STAFF_ROLES`.

**Hậu quả:** người đọc mã nguồn tin vào bảng tóm tắt này sẽ hiểu sai quyền hiện tại.

---

### F7. `ProfileType` — enum khai báo nhưng không nơi nào dùng — 🟡 mã chết

`models/enums/ProfileType.java:6-10` khai báo `ACADEMIC`, `SALES`, `RECEPTION`.
Tìm toàn bộ mã nguồn Java: **không có chỗ nào tham chiếu tới nó** ngoài chính file khai báo.
Vai trò nhân viên thật sự nằm ở `StaffRole` (6 giá trị). Nên xoá để tránh nhầm lẫn giữa hai
bộ enum gần giống nhau.

---

### F8. `PartnerType.MOOVPASS` — khai báo nhưng không có đường tạo từ giao diện — 🟡 nhỏ

`models/enums/PartnerType.java:10` có giá trị `MOOVPASS`. Backend chấp nhận nó khi tham số
`userType = "moovpass"` (`services/impl/PartnerServiceImpl.java:1011-1016`), nhưng:

- Giao diện chỉ khai ba giá trị `"partner" | "center" | "complex"`
  (`moovpark-web/src/types/partner-management.types.ts:28`).
- `resolveUserRole` (`PartnerServiceImpl.java:1020-1025`) **không** có nhánh riêng cho
  `"moovpass"`, nên tài khoản loại này vẫn nhận vai trò `UserRole.PARTNER`.

**Kết luận:** `MOOVPASS` là *phân loại đối tác*, không phải một vai trò bảo mật. Nếu không còn
dùng thì bỏ; nếu còn dùng thì nên ghi rõ trong mã rằng đối tác kiểu này hành xử như `PARTNER`.

---

### F9. Ba vai trò cố tình vắng mặt ở web quản trị — ✅ đúng thiết kế, ghi lại để khỏi hiểu nhầm

Backend có 14 vai trò (`models/enums/UserRole.java`), frontend chỉ khai 11
(`moovpark-web/src/types/auth.types.ts:1-24`). Ba vai trò thiếu — `GATE_SCANNER`, `TEACHER`,
`PARENT` — **không phải bỏ sót**:

- Hàm ánh xạ trả `null` cho cả ba, và `null` nghĩa là bị đá về trang đăng nhập
  (`moovpark-web/src/libs/jwt-utils.ts:78-95`).
- `GATE_SCANNER` còn bị chặn thêm một lần ở backend (`services/impl/AuthServiceImpl.java:189-192`).
- Cả ba đều có ứng dụng riêng: `moovpark-staff-web`, `moovpark-teacher-web`, `moovpark-family-web`.

---

### F10. Ràng buộc dữ liệu đã đồng bộ với enum — ✅ không có vấn đề

`src/main/resources/db/migration/V20260803_05__update_role_checks_for_hr.sql`: ràng buộc `CHECK`
trên bảng `user_roles` liệt kê đúng 14 vai trò của `UserRole.java`, và `CHECK` trên bảng `staffs`
liệt kê đúng 6 giá trị của `StaffRole.java`.

`V20260828_01__sync_staff_and_user_roles.sql` đã vá dữ liệu cũ bị lệch giữa `staffs.role`
(vai trò nghiệp vụ, hiển thị trên giao diện) và `user_roles.roles` (vai trò bảo mật, Spring
Security dùng). Hai bảng này **bắt buộc đổi cùng lúc** — xem
`services/impl/StaffServiceImpl.java:150-166`. Nếu lệch, người dùng thấy menu mới nhưng mọi
API đều trả 403.

---

### F11. Điểm cần lưu ý khi vận hành (không phải lỗi)

- **Center dùng thử hết hạn bị khoá ghi toàn bộ.** `security/TrialReadOnlyFilter.java:23-62`
  chặn mọi `POST/PUT/PATCH/DELETE`, chỉ chừa `/api/auth/`, `/api/subscription/`, `/api/payments/`.
  Nếu một trung tâm báo "không lưu được gì", kiểm tra trạng thái gói trước khi nghi phân quyền.
- **Dịch vụ AI (`moovpark-ai-service`) không dùng vai trò người dùng.** Nó chỉ kiểm tra một
  khoá bí mật giữa hai máy chủ: `moovpark-ai-service/src/http/auth.ts:10-11`
  (`x-ai-service-key`). Phân quyền theo người dùng nằm ở backend Java
  (`controllers/AiAdminController.java:44-48`).
- **Ứng dụng `moovpark-center-web` hiện chỉ mở cho SALES.**
  `moovpark-center-web/src/libs/http/auth.ts:93` — `ALLOWED_STAFF_ROLES = ['SALES']`.
  Mã cho lễ tân và kế toán vẫn còn nguyên (`components/shell/ClientShell.tsx:200-217`), mở lại
  chỉ cần thêm một dòng vào mảng đó.
- **Có sẵn kiểm tra tự động cho phân quyền web.**
  `moovpark-web/scripts/verify-role-permissions.ts` đối chiếu menu với danh sách route và ghim
  lại các lỗi từng xảy ra. Chạy bằng `npm run verify:role-permissions`.

---

## G. Danh sách file đã dựa vào

Đường dẫn tính từ thư mục gốc `D:\moovpark`.
Viết tắt `.../` = `moovpark-backend/src/main/java/com/moovpark/moovparkbackend/`.

### G1. Backend — nơi khai báo vai trò

| File | Dùng để làm gì |
|---|---|
| `.../models/enums/UserRole.java` | 14 vai trò bảo mật |
| `.../models/enums/StaffRole.java` | 6 loại nhân viên trong trung tâm |
| `.../models/enums/DelegatedCapability.java` | 11 quyền trung tâm mẹ uỷ quyền cho chi nhánh |
| `.../models/enums/PartnerType.java` | 4 loại đối tác: CENTER, PARTNER, COMPLEX, MOOVPASS |
| `.../models/enums/ProfileType.java` | Enum không còn dùng — xem F7 |
| `.../models/enums/ComplexModel.java` | 3 mẫu giao diện tổ hợp: STANDARD, FLAGSHIP, RESORT |
| `.../models/User.java` | Tài khoản, tập vai trò, ánh xạ sang quyền Spring Security |
| `.../models/Staff.java`, `.../models/Partner.java` | Hồ sơ nhân viên và hồ sơ tenant |
| `.../models/FinanceSettings.java` | Cấu hình vai trò nào được xác nhận tiền |
| `.../models/BranchPayrollProposal.java` | Đề xuất lương từ chi nhánh lên trung tâm mẹ |
| `.../models/StaffTerritory.java`, `.../models/SuccessManager.java` | Phân lãnh thổ cho sales và kế toán hệ thống |

### G2. Backend — nơi chặn quyền

| File | Dùng để làm gì |
|---|---|
| `.../security/SecurityConfig.java` | 4 dây chuyền bảo mật, toàn bộ luật chặn theo đường dẫn |
| `.../security/Endpoints.java` | Danh sách đường dẫn gom theo nhóm quyền |
| `.../security/TokenClaimsBuilder.java` | Nội dung ghi vào token khi đăng nhập |
| `.../security/JwtAuthenticationFilter.java`, `.../security/JwtService.java` | Kiểm tra và giải mã token |
| `.../security/TrialReadOnlyFilter.java` | Khoá ghi cho Center dùng thử hết hạn |
| `.../security/AuditLogFilter.java` | Ghi nhật ký thao tác |
| `.../config/AppConfig.java` | Bộ tra tài khoản riêng cho investor, affiliate, talent |
| `.../config/DataSeeder.java` | Tài khoản khởi tạo ban đầu |

### G3. Backend — chốt quyền ở tầng nghiệp vụ

| File | Dùng để làm gì |
|---|---|
| `.../services/CallerContext.java`, `.../services/CallerContextService.java` | Bốn chân dung người gọi, phạm vi dữ liệu |
| `.../services/DelegationGuard.java` | Chốt uỷ quyền cho chi nhánh |
| `.../services/TemplateScopeResolver.java` | Phạm vi mẫu báo cáo và chứng chỉ — liên quan F3 |
| `.../services/PartnerScopeResolver.java`, `ZoneScopeResolver.java`, `AcademicScopeResolver.java` | Các bộ tính phạm vi khác |
| `.../services/StudentAccessContext.java` | Phân biệt chủ chi nhánh với nhân viên chi nhánh |
| `.../services/AcademyAudienceResolver.java` | Suy vai trò người học từ hồ sơ |
| `.../services/ChatMembershipService.java` | Luật vào phòng chat |
| `.../services/portal/InvestmentAccessGuard.java` | Lọc hồ sơ nhượng quyền theo lãnh thổ |
| `.../services/impl/AuthServiceImpl.java` | Luồng đăng nhập web, app, academy |
| `.../services/impl/StaffServiceImpl.java` | Tạo nhân viên, đồng bộ StaffRole với UserRole |
| `.../services/impl/JobApplicationServiceImpl.java` | Chuyển ứng viên thành nhân viên |
| `.../services/impl/FinanceSettingsServiceImpl.java` | Ai được xác nhận tiền |
| `.../services/impl/PayrollServiceImpl.java` | Ai quản lý bảng lương |
| `.../services/impl/StudentServiceImpl.java`, `StudentImportServiceImpl.java` | Uỷ quyền học viên |
| `.../services/impl/BankAccountServiceImpl.java` | Uỷ quyền tài khoản ngân hàng |
| `.../services/impl/TenantServiceImpl.java` | Ai được quản lý trang public |
| `.../services/impl/TranslationReviewServiceImpl.java` | Phạm vi bản dịch — liên quan F4 |
| `.../services/impl/KpiServiceImpl.java`, `LeadServiceImpl.java` | Chốt chủ trường cho KPI và phễu lead |
| `.../services/impl/PartnerServiceImpl.java` | Tạo tenant, ánh xạ loại đối tác sang vai trò |
| `.../services/impl/ClassServiceImpl.java` | Đã kiểm tra: không có chốt theo vai trò — liên quan F2 |

### G4. Backend — controller có khai báo quyền

Thư mục `.../controllers/` (110 file) cùng hai thư mục con `admin/` (16 file) và
`portal/` (15 file). Những file được trích dẫn trong tài liệu này:

`AcademicController` · `AcademyAdminController` · `AcademyTenantController` ·
`AiAdminController` · `AiParentContextController` · `AppClassController` ·
`AppDataDeletionRequestController` · `AppManualPaymentProofController` ·
`AppMoovPassTopUpController` · `AppPaymentIntentController` · `AppRegistrationController` ·
`AppTeacherController` · `AppTuitionChargeController` · `AssignmentController` ·
`AttendanceController` · `AttendanceReportController` · `AuthController` ·
`BankAccountController` · `BannerController` · `CertificateController` ·
`CertificateTemplateController` · `ChatController` · `ClassController` ·
`CollectionHubController` · `EventCheckInController` · `EventController` ·
`FinanceSettingsController` · `HybeLiveController` · `MigrationController` ·
`MoovPassController` · `MoovPassKeyController` · `MoovPassTopUpRequestController` ·
`NotificationController` · `ParentController` · `PartnerController` ·
`PartnerRegistrationController` · `PayrollController` · `PublicLeadController` ·
`ReceptionController` · `ReportController` · `ReportTemplateController` ·
`ReviewController` · `ScheduleController` · `StatisticsController` · `StudentController` ·
`SubscriptionController` · `SupportChatController` · `TeacherManagementController` ·
`TrainingMaterialController` · `TranslationController` · `TranslationReviewController` ·
`TuitionPaymentProviderController` · `TuitionPlanController` · `UploadController` ·
`VatInvoiceRequestController` · `WalletController` · `AffiliateAuthController` ·
`AffiliateSelfController` · `TalentAuthController` · `TalentSelfController`

`admin/AdminAffiliateController` · `admin/AdminAuditLogController` · `admin/AdminBookingController` ·
`admin/AdminInvestmentController` · `admin/AdminInvestmentFinanceController` ·
`admin/AdminInvestmentQueryController` · `admin/AdminInvoiceController` ·
`admin/AdminJobCategoryController` · `admin/AdminPlanLimitController` ·
`admin/AdminPricingController` · `admin/AdminPromoController` · `admin/AdminRevenueController` ·
`admin/AdminRoyaltyController` · `admin/AdminStaffTerritoryController` ·
`admin/AdminSystemAccountantController` · `admin/AdminSystemSalesController`

`portal/PortalAuthController` · `portal/PortalBookingController` · `portal/PortalContractController` ·
`portal/PortalDocumentController` · `portal/PortalDocumentsController` ·
`portal/PortalDocumentCommentController` · `portal/PortalDocumentVersionController` ·
`portal/PortalDocusignController` · `portal/PortalJourneyController` ·
`portal/PortalProfileController` · `portal/PortalRegistrationController` ·
`portal/PortalRoiController` · `portal/PortalSuccessManagerController` ·
`portal/PortalTimelineController`

### G5. Cơ sở dữ liệu

Thư mục `moovpark-backend/src/main/resources/db/migration/` (240 file). Các file liên quan phân quyền:

| File | Dùng để làm gì |
|---|---|
| `V20260803_05__update_role_checks_for_hr.sql` | Ràng buộc 14 vai trò và 6 loại nhân viên |
| `V20260611_01__update_user_roles_check_for_accountant.sql` | Thêm vai trò Kế toán |
| `V20260721_02__update_user_roles_check_for_system_sales.sql` | Thêm vai trò Sales hệ thống |
| `V20260606_01__add_delegated_capabilities_to_partners.sql` | Cột lưu danh sách quyền uỷ quyền |
| `V20260828_01__sync_staff_and_user_roles.sql` | Vá dữ liệu lệch giữa hai bảng vai trò |
| `V20260914_02__partners_finance_settings.sql` | Cột cấu hình ai được xác nhận tiền |
| `V20260514_01__add_root_tenant_id_and_teacher_zone_assignments.sql` | Gắn giáo viên vào trung tâm gốc và các khu |

### G6. Frontend — web quản trị (`moovpark-web`)

| File | Dùng để làm gì |
|---|---|
| `src/types/auth.types.ts` | 11 vai trò của web, ánh xạ từ backend, nội dung token |
| `src/libs/role-routes.ts` | Route cho phép theo vai trò, luật uỷ quyền, hàm `hasRouteAccess` |
| `src/libs/role-config.ts` | Menu từng vai trò và chuỗi lọc menu |
| `src/libs/jwt-utils.ts` | Đọc token, ánh xạ vai trò, chặn 3 vai trò khỏi web |
| `src/libs/use-role-permissions.ts` | Cờ được tạo, sửa, xoá theo từng khu vực chức năng |
| `src/libs/use-require-auth.ts`, `src/libs/auth.utils.ts` | Kiểm tra đăng nhập phía trình duyệt |
| `src/proxy.ts` | Chặn route ở tầng máy chủ trước khi trang được dựng |
| `scripts/verify-role-permissions.ts` | Kiểm tra tự động menu và route có khớp nhau không |
| `src/types/partner-management.types.ts` | Ba loại tenant giao diện cho phép tạo |
| `src/app/admin/(dashboard)/staff/_components/staff-client.tsx`, `staff-form-modal.tsx` | Màn tạo và quản lý nhân viên |

### G7. Frontend — các ứng dụng còn lại

| File | Dùng để làm gì |
|---|---|
| `moovpark-staff-web/src/lib/api/auth.ts` | Đăng nhập nhân viên quét cổng qua kênh app |
| `moovpark-staff-web/src/lib/api/repositories.ts` | Toàn bộ API mà nhân viên quét cổng gọi |
| `moovpark-center-web/src/libs/http/auth.ts` | Vai trò được vào ứng dụng, chặn quét cổng |
| `moovpark-center-web/src/types/context.types.ts` | Ba chân dung: chủ trung tâm, chủ chi nhánh, nhân viên |
| `moovpark-center-web/src/libs/use-center-context.ts` | Lấy chân dung người đăng nhập |
| `moovpark-center-web/src/components/shell/ClientShell.tsx` | Thanh điều hướng theo vai trò |
| `moovpark-center-web/README.md` | Mô tả đối tượng người dùng của ứng dụng |
| `moovpark-teacher-web/src/libs/http/auth.ts` | Đăng nhập giáo viên |
| `moovpark-family-web/src/lib/api/auth.ts`, `repositories.ts` | Đăng nhập và API của phụ huynh |
| `moovpark-mobile-rn/CLAUDE.md` | Ghi chú kiến trúc app di động và nguồn tham chiếu nghiệp vụ |

### G8. Dịch vụ AI

| File | Dùng để làm gì |
|---|---|
| `moovpark-ai-service/src/http/auth.ts` | Xác thực giữa hai máy chủ bằng khoá bí mật |
| `moovpark-ai-service/src/config.ts` | Cấu hình khoá bắt buộc khi chạy thật |
| `moovpark-ai-service/README.md` | Mô tả phạm vi dịch vụ |

### G9. Tài liệu sẵn có trong dự án đã tham khảo

`moovpark-backend/docs/ACADEMY_OPERATIONS_UNIFIED_COURSE.md` ·
`moovpark-backend/docs/PROFESSIONAL_FLEX_MODULES_PLAN.md` ·
`moovpark-backend/docs/PORTAL_ROI_DOCUSIGN_RUNBOOK.md` ·
`moovpark-backend/CLAUDE.md` · `moovpark-web/CLAUDE.md` · `moovpark-ai-service/CLAUDE.md`

Các kế hoạch trong `docs/` (`TUITION_PLAN.md`, `COLLECTION_HUB_PLAN.md`, `PAYROLL_PLAN.md`,
`MIGRATION_CENTER_PLAN.md`, `AI_ADDON_PRICING_PLAN.md`, `BRANCH_PERMISSIONS_AFFILIATE_CHANGELOG_TEST_GUIDE.md`)
được trích dẫn gián tiếp qua chú thích trong mã nguồn, không đọc trực tiếp cho tài liệu này.

---

## Phụ lục — Những chỗ tài liệu này KHÔNG kết luận được

| Câu hỏi | Vì sao chưa trả lời được |
|---|---|
| Mỗi trung tâm thực tế đang bật những quyền uỷ quyền nào | ⚠️ Chưa xác định được từ code — đây là dữ liệu trong cột `partners.delegated_capabilities`, phải truy vấn cơ sở dữ liệu đang chạy |
| Có bao nhiêu tài khoản đang dùng mỗi vai trò | ⚠️ Chưa xác định được từ code — phải đếm trong bảng `user_roles` |
| Vai trò nào đang thực sự có người đăng nhập, vai trò nào bỏ không | ⚠️ Chưa xác định được từ code — cần nhật ký đăng nhập của hệ thống đang chạy |
| Cảnh báo F3 và F4 đã bị khai thác chưa | ⚠️ Chưa xác định được từ code — cần rà nhật ký truy cập |
| Hai thư mục `moovpark-mobile` và `moovpark-mobile-rn` có luật phân quyền riêng nào không | Chưa rà hết từng màn hình. Theo `moovpark-mobile-rn/CLAUDE.md`, hai app này lấy `moovpark-family-web` và `moovpark-teacher-web` làm chuẩn nghiệp vụ, nên quyền được coi là giống `PARENT` và `TEACHER` — nhưng tài liệu này chưa xác nhận từng màn |
| Vai trò nào đang dùng gói `Hyper License` | ⚠️ Chưa xác định được từ code — phụ thuộc dữ liệu `partners.plan_name` |

---

## Cách cập nhật tài liệu này khi code đổi

| Nếu sửa | Thì sửa theo ở đây |
|---|---|
| Thêm / bớt vai trò | `UserRole.java` + `StaffRole.java` + migration ràng buộc `CHECK` + `auth.types.ts` → cập nhật mục A, B, C, D |
| Đổi API nào được vai trò nào gọi | `Endpoints.java` (nhóm đường dẫn) hoặc `@PreAuthorize` ở controller → cập nhật mục C, D |
| Thêm quyền uỷ quyền mới | `DelegatedCapability.java` + `CAPABILITY_GATED_ROUTES` trong `role-routes.ts` → cập nhật mục 0, C, D6 |
| Đổi menu web | `role-config.ts` (`ROLE_MENU_MAP`) + `role-routes.ts` (`ROLE_ALLOWED_ROUTES`) → cập nhật mục B, D |

Quy tắc đã ghi sẵn trong mã nguồn (`security/Endpoints.java:531-532`):
đổi quyền nhóm gom theo đường dẫn thì sửa mảng tương ứng trong `Endpoints.java` (một chỗ);
đổi quyền theo từng hàm thì sửa `@PreAuthorize` trong controller **và** cập nhật bảng tóm tắt
cuối file đó.

Sau mỗi lần sửa phân quyền web, chạy `npm run verify:role-permissions` trong `moovpark-web`
để bắt lệch giữa menu và danh sách route.
