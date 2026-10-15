# VÍ ĐIỂM — nạp tiền lấy điểm, tiêu điểm trong tổ hợp

> Lập 2026-10-03. Soát trên code hiện tại: admin web (`moovpark-web`), BE (`moovpark-backend`), màn "Ví" của
> family-web / teacher-web.
> **Trạng thái (2026-10-06):** **W1–W6 đã lên prod** (BE migration **V22–V24, V27–V30, V33**). **Không làm thêm tính
> năng ví** (user chốt 2026-10-06): phần W6 còn lại và W7 đã bỏ. App RN cần build mới để lên store. Đọc mục **"Làm tiếp"**
> ngay dưới bảng TIẾN ĐỘ trước khi code tiếp. §6 đã chốt hết (Q1 mở rộng cho CENTER Hyper, Q1b nhượng quyền: chưa).
> Việc ngoài code còn lại: kế toán xác nhận Q7, tổ hợp gửi công văn hỏi Cục Thuế, luật sư xem §2.4 — làm trước khi mở
> cho khách thật.
> **Đổi mô hình tiền (2026-10-08, §7.17):** nạp điểm là BÁN — doanh thu + hoá đơn VAT lúc NẠP, khách không được hoàn
> tiền (chỉ còn huỷ lần nạp nhầm và hoàn khi đóng ví), thêm điểm phúc lợi giáo viên hằng tháng. Các chỗ ghi "doanh thu
> lúc tiêu" / "hoá đơn lúc tiêu" / "hoàn tiền lẻ" bên dưới (§0, §2.6, §3.3, §4.3, Q4–Q7) là thiết kế cũ — §7.17 thắng.
> File này nằm trong git: `moovpark-backend/docs/WALLET_POINTS_PLAN.md` (từ 2026-10-03; code ví trỏ về đường dẫn
> này). `ROLE_FUNCTION_MAP.md` vẫn ở `d:\moovpark\docs`.
> Mermaid: GitHub hiển thị sẵn; VS Code cần extension *Markdown Preview Mermaid Support*.

---

## TIẾN ĐỘ

| Đợt | Việc | Trạng thái |
|---|---|---|
| W0 | Chốt §6; hỏi kế toán (§2.5) và luật sư (§2.4) | ✅ §6 chốt hết 2026-10-03 (cả Q7) · ⏳ kế toán xác nhận Q7 + công văn hỏi Cục Thuế · ⏳ luật sư xem §2.4 — trước khi mở cho khách thật |
| W1 | BE nền: bảng, sổ điểm, chương trình điểm, gói nạp, danh mục món | ✅ Xong 2026-10-03 · commit `dd768ae`, **đã merge `main` 2026-10-03** (`024c7a9`, full suite 1024 test xanh) · migration **V22** (đổi số từ V21 khi merge) · chi tiết §7.5 |
| W2 | Nạp điểm: app (cổng thanh toán), chuyển khoản + ảnh, tại quầy | ✅ Xong, **đã lên `main` 2026-10-03** (`1fea12a`, full suite 1032 test xanh) · migration **V23** · chi tiết §7.6 |
| W3 | Trả bằng điểm tại quầy + ghi doanh thu + đối soát khu cho thuê | ✅ Xong, **đã lên `main` 2026-10-03** (`e1a8ff7`, full suite 1040 test xanh) · migration **V24** · chi tiết §7.7 |
| W4 | Admin web (Ví điểm, Quầy thu điểm) | ✅ Admin web + API quản lý, **đã lên `main` 2026-10-03** (BE `9c968fd`, web `8cc5e6d`) · ❌ bỏ chế độ "Thu điểm" ở staff web (§7.8) · chi tiết §7.8 |
| W5 | Màn ví mới ở app phụ huynh và app giáo viên | ✅ Lên prod 2026-10-05 (BE `aec1f7f` + `c05c22e` migration **V27**, family-web, teacher-web, mobile-rn `a272ee8`) · app RN cần build `versionCode` ≥ 4 · chi tiết §7.9 |
| W5+ | Chuỗi trung tâm Hyper License (Q1 mở rộng) | ✅ Lên prod 2026-10-05 (BE `f8d149f`, web `92b488c2`) · nhượng quyền chưa tham gia (Q1b) · chi tiết §7.10 |
| W5b | Huỷ lần nạp chờ, báo huỷ đơn, đối soát số dư, công tắc kênh nạp + hoàn tiền | ✅ Code xong 2026-10-05 (BE `05325d3` migration **V28**, family-web `1e7dbaf`, teacher-web `c11e31b`, mobile-rn `05ef766`, admin web `03ebe9cf`) · đã lên prod · chi tiết §7.11 |
| W6 | Mở rộng: con tiêu bằng thẻ MoovPass, đặt món trong app, thẻ khách vãng lai, điểm phúc lợi giáo viên | ✅ Lên prod 2026-10-05: thẻ MoovPass trả điểm + trả buổi MoovPass bằng điểm (**V29**, §7.12); thưởng học tập (**V30**, §7.13); giáo viên thưởng tay + chiến dịch nạp + thưởng theo điểm bài (**V33**, §7.14) · ❌ **Bỏ phần còn lại (user chốt 2026-10-06):** đặt món trong app, thẻ khách vãng lai, điểm phúc lợi giáo viên, bán gói nạp trên website, ngân sách theo chi nhánh |
| W6+ | Dọn ví cũ ở FE, nhãn trung tính, thưởng theo báo cáo học tập, đóng ví + hoàn hàng loạt | ✅ Code xong 2026-10-06, commit trên máy, chưa push (BE `f1f09cc`, admin web `5543d69c`, family-web `d0379a9`, mobile-rn `9bdd06b`) · không migration · chi tiết §7.15 |
| W6++ | Xoá ví cũ ở BE + bảng, dịch tự động tên của ví điểm | ✅ Code xong 2026-10-06, full suite 1073 test xanh, push 2026-10-06 (admin web `3f11ae44`, family-web `fc7b2df`, teacher-web `0541ddf`, mobile-rn `81d1078`) · migration **V36** (xoá bảng, KHÔNG hoàn tác) + **V37** · chi tiết §7.16 |
| W8 | Đổi mô hình tiền: doanh thu + hoá đơn lúc nạp, bỏ hoàn tiền lẻ, huỷ lần nạp nhầm, điểm phúc lợi giáo viên | ✅ Code xong 2026-10-08, commit trên máy, chưa push · migration **V41** · chi tiết §7.17 |
| W9 | Vai trò **Thu ngân** (`CASHIER`) + màn quầy kiểu POS siêu thị | ✅ Code xong 2026-10-09, commit trên máy, full suite 1194 test xanh · migration **V42** · chi tiết §7.18 |
| W7 | Tích hợp hoá đơn điện tử từ máy tính tiền cho Quầy thu điểm (Q7, §2.6) | ❌ **Bỏ (user chốt 2026-10-05):** kế toán xuất hoá đơn thủ công ở phần mềm riêng từ bảng kê CSV (Ví điểm → Giao dịch → Xuất CSV); hệ thống không kết nối nhà cung cấp HĐĐT |
| W10 | POS + ví theo tài liệu sếp: 2 loại điểm tách hẳn (điểm thưởng chỉ đổi quà), kho + mã vạch + topping, màn POS mới, biên nhận in ở quầy (80/58mm) + số biên nhận, hồ sơ bên bán, hoá đơn công ty cho lần nạp, in lại, biên nhận trong app, sửa lỗi ví | 🚧 Đợt A + B + backend C code xong 2026-10-15; V78 tách `PAID` / `REWARD`, **V79** thêm biên nhận `S/T/G`, VAT nạp, seller profile, PDF/API và bảng kê; **V80** kho + barcode + size/topping xong; **V81** yêu cầu huỷ quá 15 phút + POS mới + máy in 80/58mm + phiếu bếp + mất mạng + hub kế toán xong (Đợt E); **Đợt F** (app khách: biên nhận, PDF, hoá đơn công ty, lý do khoá, danh sách quà) xong; còn Đợt G (offline có lưu tạm, cần plan riêng) · chi tiết §7.19 và `docs/WALLET_RECEIPTS_VAT_PLAN.md` |

## Làm tiếp — đọc trước khi bắt đầu session mới

**Việc kế tiếp (cập nhật 2026-10-05 tối)**
- ✅ W5 + chuỗi trung tâm Hyper (§7.10) đã push lên prod (BE tới `c60b0f4`, V27). Sửa kèm: giờ từ BE là UTC không kèm
  múi giờ — FE phải parse như UTC (`safeParseDate` / `parseBeDate`), không `new Date(chuỗi)`; trước đó QR trả điểm hết
  hạn ngay khi tạo và giờ ở admin lệch 7 tiếng. Ảnh chuyển khoản nạp điểm ở hàng chờ duyệt giờ ghi "Nạp điểm".
1. Bấm thử toàn luồng trên prod (đang làm): bật `allowPoints` → cài đặt, gói, món → nạp (quầy, cổng, chuyển khoản)
   → QR trả, quầy trừ → huỷ đơn → kiểm số dư, sổ, doanh thu, bảng kê CSV.
2. Build app RN mới (`versionCode` ≥ 4) để màn ví điểm lên store.
3. ✅ W5b (§7.11, migration **V28**): huỷ lần nạp PENDING + job dọn; báo khách khi quầy huỷ đơn; job đối soát số dư;
   công tắc kênh nạp + hoàn tiền. Đã lên prod.
4. Ngoài code: kế toán xác nhận Q7, công văn Cục Thuế, luật sư §2.4 (gồm Q1b nhượng quyền) — trước khi mở khách thật.
5. ✅ W6 đã lên prod (§7.12–§7.14). **Không làm thêm tính năng ví** (user chốt 2026-10-06): bỏ đặt món trong app, thẻ
   khách vãng lai, điểm phúc lợi giáo viên, bán gói nạp trên website, ngân sách theo chi nhánh. W7 (HĐĐT) cũng đã bỏ —
   kế toán xuất thủ công. Việc còn lại chỉ là mục 1, 2, 4, sửa lỗi và các việc nhỏ dưới đây.

**Việc nhỏ (2026-10-06, §7.15 — commit trên máy, chưa push)**
- ✅ Dọn ví cũ ở FE: gỡ `walletRepo` + type `Wallet` / `WalletTransaction` khỏi core RN (family + teacher) và family-web.
  ✅ (§7.16, user chốt làm luôn 2026-10-06) BE cũng đã gỡ `WalletController` và xoá bảng `wallets` /
  `wallet_transactions` (**V36**).
- ✅ Nhãn "tổ hợp": màn Ví điểm của admin đã trung tính; sửa nốt câu lỗi tiếng Anh của BE còn chữ "complex".
- ✅ Luật thưởng theo báo cáo học tập (`REPORT_SCORE`).
- ✅ Đóng ví điểm + hoàn hàng loạt, bảng kê hoàn tiền CSV.
- ✅ (§7.16, **V37**) Dịch tự động tên đơn vị điểm, gói nạp, món, chiến dịch; app đọc theo `?lang=`.

**Cách làm (từ 2026-10-05)**
- Làm thẳng trên `main` ở mọi repo, không tách branch / worktree. Nhiều phiên dùng chung một working tree: chỉ commit
  file của mình, không đụng file chưa commit của phiên khác.
- Branch cũ `wallet`, `claude/wonderful-pasteur-xjwif2` đã merge hết vào `main`.
- Test nhanh phần ví: `./gradlew test --tests "*Point*"` (khoảng 5 phút). Full suite: `./gradlew test` (~15 phút).
  Phiên khác đang chạy test cùng thư mục thì Gradle báo `Unable to delete directory ... build	est-results` hoặc
  context Spring thiếu bean lạ — chờ phiên kia xong rồi chạy lại.
- Trên máy cloud / Linux: nếu `./gradlew` báo "Permission denied" thì chạy `bash gradlew ...`.

**Migration**
- Hiện có trên `main`: V20–V21 (churn risk), **V22–V24 (ví điểm W1–W3)**, V25–V26 (satisfaction), **V27 (báo điểm
  thưởng sắp hết hạn, W5)**, **V28 (công tắc kênh nạp, W5b)**, **V29 (thẻ MoovPass, W6)**, **V30 (thưởng học tập, W6)**, V31–V32 (teacher coaching / nhắc thiếu dữ liệu),
  **V33 (giáo viên thưởng tay + chiến dịch nạp, W6)**, V34 (voice note), V35 (executive weekly summary — phiên khác),
  **V36 (xoá ví cũ)**, **V37 (tên ví điểm i18n)**, V38–V40 (phiên khác), **V41 (doanh thu lúc nạp + phúc lợi giáo
  viên, §7.17)**. Kiểm `db/migration` ngay trước khi thêm số mới, vì phiên khác cũng thêm migration. Trùng
  số hoặc số nhỏ hơn số đã chạy trên prod đều làm backend không khởi động (`outOfOrder=false`, `validate-on-migrate=true`).
- Chạy test trên đúng commit sẽ push. Push `main` của BE là deploy prod (chạy Flyway, cần Approve ở environment
  `production`) — chỉ push khi user bảo.

**Sửa lõi ví** (review W1, 2026-10-03)
- ✅ (W2) Trần số dư (Q13) chỉ chặn `TOPUP`; huỷ đơn / sửa sai không bị trần chặn.
- ✅ (W2) `idempotency_key` lưu dạng `w<walletId>:<khoá>`, khoá của bên gọi tối đa 64 ký tự — hai tổ hợp trùng khoá
  không đụng nhau, không còn lỗi "khoá đã dùng ở ví khác".
- ✅ (W3) Bảng `point_ledger_lot_use` ghi lúc trừ; huỷ đơn trả điểm thưởng về **đúng lô cũ, giữ hạn cũ**; lô đã hết hạn
  thì không hồi sinh.
- ✅ (W5b) Job đối soát hằng đêm: `paid_balance = Σ paid_delta`, `bonus_balance = Σ remaining_points` của lô còn hạn;
  lệch thì cảnh báo (`PointBalanceReconciliationJob`, §7.11).
- ✅ (W5, `aec1f7f`) Gỡ quyền đọc ví trường: phụ huynh / giáo viên nhận ví rỗng, staff 403, chỉ chủ tenant đọc thật.

**W2 — nạp điểm: ĐÃ LÀM (2026-10-03, branch `claude/wonderful-pasteur-xjwif2`, migration V23)** — chi tiết §7.6.
- API app (chủ ví lấy từ token, không nhận `parentId` / `teacherId`): `GET /api/app/points/wallet`, `GET .../packages`,
  `GET .../topups`, `POST .../topups` (tạo lần nạp PENDING), `POST .../topups/{id}/payment-intent` (link cổng của root).
- Chuyển khoản + ảnh: **không** thêm endpoint riêng — dùng luồng chung `/api/app/manual-payments` với
  `sourceType=POINT_TOPUP`, `sourceRefId` = id lần nạp; mã nội dung chuyển khoản `ND<id>`. **Chỉ phụ huynh**
  (proof gắn `parentId`); giáo viên nạp bằng cổng hoặc tại quầy.
- Nạp tại quầy: `POST /api/partner/points/pos/topups` (CASH / BANK_TRANSFER, `requestKey` chống bấm 2 lần).
- Hoá đơn nạp = chứng từ thu, loại khỏi doanh thu / royalty ngay ở `InvoiceRepository.findConfirmedInRange` (nguồn
  duy nhất của `PlatformFeeCalculator` và `StatisticsServiceImpl`; `KpiServiceImpl`, `LeadParentProfileService` chỉ
  đọc hoá đơn đăng ký nên không dính).
- ✅ W4 đã làm danh sách lần nạp / tra ví khách. ✅ W5b đã làm huỷ lần nạp PENDING (§7.11).

**W3 — trả bằng điểm: ĐÃ LÀM (2026-10-03, migration V24)** — chi tiết §7.7.
- App: `POST /api/app/points/pay-tokens` (QR 90 giây), `GET/PUT /api/app/points/pin`, `GET .../ledger`, `GET .../catalog`.
- Quầy: `POST /api/partner/points/pos/resolve`, `POST .../pos/orders` (header `Idempotency-Key`),
  `POST .../pos/orders/{id}/void`, `GET .../pos/shift-summary`.
- ✅ W4 đã làm bảng kê CSV (Q7) và màn quản lý ví khách (khoá, điều chỉnh, hoàn tiền §4.3). ✅ W5b đã làm thông
  báo khi huỷ đơn và job đối soát số dư ví (§7.11).

---

## 0. Đọc trong 1 phút

1. **Là gì:** tổ hợp COMPLEX bán **điểm**. Phụ huynh và giáo viên nạp tiền (trên app hoặc tại quầy) để nhận điểm, rồi
   dùng điểm mua đồ ăn, đồ uống, đồ chơi, lượt chơi, dịch vụ trong tổ hợp. Giá của từng món do tổ hợp (hoặc khu cho
   thuê) cấu hình **bằng điểm**.
2. **Ngoài đời đã có:** thẻ nạp tiền của khu vui chơi (ROLLER, Semnox) và thẻ trả trước của khu ẩm thực. Khách nạp một
   lần, tiêu ở nhiều quầy; cuối kỳ hệ thống chia tiền cho từng quầy (§2).
3. **Code hiện chưa có gì dùng được** (§1):
   - Bảng `wallets` cũ là ví của **trường**, không phải của phụ huynh.
   - Màn "Ví" trong app chỉ để trang trí.
   - Trang `/admin/marketplace` ("Cửa Hàng") là trang chờ.
4. **Ba luật tiền** (chi tiết §3.3):
   - Nạp điểm **không phải doanh thu**: đó là tiền khách gửi trước. Doanh thu ghi khi khách **tiêu**, cho đúng người
     bán (tổ hợp hoặc khu).
   - Tiền nạp **luôn về tài khoản / cổng thanh toán của tổ hợp** (thu chung, giống khu ẩm thực). Khu cho thuê nhận
     tiền qua **đối soát** đã có từ P3, không phải sửa công thức.
   - **Ví đóng:** không rút tiền, không chuyển điểm cho người khác, chỉ tiêu trong tổ hợp phát hành; MoovPark không
     giữ tiền. Lý do: Nghị định 52/2024 chỉ cho ngân hàng và tổ chức được cấp phép làm ví điện tử (§2.4).
5. **Hai loại điểm:**
   - *Điểm nạp*: mua bằng tiền, mang giá trị tiền.
   - *Điểm thưởng*: khuyến mãi, có hạn, giá trị doanh thu bằng 0, khu cho thuê không nhận.
   - Nhờ luật "giá gói = điểm nạp × mệnh giá", tổng doanh thu cuối cùng luôn bằng đúng số tiền đã thu (§3.4).
6. **Bản đầu (W1–W5):**
   - Cấu hình chương trình điểm, gói nạp, danh mục món.
   - Nạp qua app, chuyển khoản hoặc tại quầy.
   - Khách đưa QR động, lễ tân quét để trừ điểm.
   - Sổ điểm, báo cáo, đối soát khu cho thuê.
   - Màn ví mới cho app phụ huynh và app giáo viên.
7. **§6 đã chốt (2026-10-03):** làm theo đề xuất — chỉ COMPLEX, 1 điểm = 1.000đ, điểm thưởng 90 ngày, điểm nạp
   không hết hạn, hoàn tiền là ngoại lệ, royalty tính lúc tiêu. Riêng Q9: **lễ tân** làm quầy thu điểm, không thêm vai
   trò mới. Hoá đơn VAT (Q7): xuất **lúc tiêu**, tổ hợp là bên xuất (§2.6); kế toán xác nhận và tổ hợp hỏi Cục Thuế
   trước khi mở cho khách thật.

---

## 1. Hiện trạng code (soát 2026-10-03)

| # | Sự thật | Bằng chứng | Hệ quả cho ví điểm |
|---|---|---|---|
| 1 | Bảng `wallets` / `wallet_transactions` (V0) là **ví của PARTNER (trường)**. Bảng có cột `parent_id`, `student_id`, `teacher_id`, `pass_point`, nhưng service chỉ dùng `partner_id`. Nạp / rút / chuyển chỉ cộng trừ một con số, không gắn cổng thanh toán, và không app nào gọi ghi | `WalletServiceImpl`, `WalletController.java:23` (`/api/partners/{partnerId}/wallet`) | **Không tái dùng**: sai chủ ví, sai đơn vị (tiền, không phải điểm), không có sổ đúng nghĩa |
| 2 | Màn "Ví" của app phụ huynh và app giáo viên hiện chữ "Poin" nhưng đọc **ví của trường** | family-web `screens/wallet.tsx:29` (`walletRepo.byPartner(parent.partnerId)`), teacher-web `services/wallet.service.ts:19`; bản RN chép y hệt; `TUITION_PLAN.md` §0 dòng 6 đã ghi "màn trang trí" | Thay bằng màn mới (W5). ⚠️ Phát hiện kèm: `WalletController.assertWalletReadable` (dòng 99) cho phụ huynh đọc **số dư và giao dịch ví của trường**. Ví đang rỗng nên chưa lộ gì, nhưng quyền này sai — gỡ ở W5 |
| 3 | `/admin/marketplace` ("Cửa Hàng") là trang chờ "Phase 3". Route có trong allow-list của root (`role-routes.ts:497`) nhưng **không nằm trong menu nào** | `app/admin/(dashboard)/marketplace/page.tsx` | Bỏ trang này, hoặc chuyển hướng sang tab "Sản phẩm & dịch vụ" (§5.1) |
| 4 | Pipeline thanh toán **cắm thêm nguồn được**: enum `TuitionPaymentSourceType` + `TuitionPaymentApplier` (webhook PayOS / VNPAY / Stripe) + `ManualPaymentApplier` (ảnh chuyển khoản) + dispatcher. `TuitionPaymentGatewayResolver.resolveFor(partnerId)` chọn merchant nhận tiền; `gatewayPartnerId` ghi nơi giữ tiền (L5) | `TuitionPaymentSourceType.java:35`; mẫu gần nhất là `MoovPassTopUpServiceImpl.java:82` (xin → duyệt → trả → cộng buổi) | Nạp điểm = thêm nguồn `POINT_TOPUP` + một applier. Trang Giao dịch (Collection Hub) tự hiện, chỉ thêm nhãn |
| 5 | Sổ doanh thu `revenue_ledger` chỉ ghi thêm, không sửa. Có `zone_id` (người bán), `custodian_node_id` (nơi giữ tiền), `commission_rate / zone_net / complex_net`. Javadoc đã dự trù "Wallet topup" | `RevenueLedger.java:23` | Ghi dòng **tiêu điểm** vào đây; **không** ghi dòng nạp (§3.3 luật 5) |
| 6 | Đối soát P3: tiền phải chuyển cho chi nhánh / khu = (root giữ hộ) − (hoa hồng), tính từ ledger | `SettlementServiceImpl.java:245` | Dòng tiêu điểm ở khu cho thuê (người bán = khu, giữ tiền = tổ hợp, % = `commission_percent` của khu) **tự vào đối soát**, không sửa công thức |
| 7 | Phí nền tảng MoovPark tính trên **Invoice CONFIRMED** + MoovPass bán lẻ | `PlatformFeeCalculator.java:42-55` | Nạp điểm sinh Invoice nên mặc định royalty sẽ tính lúc nạp. Muốn tính lúc tiêu thì phải sửa calculator (Q6) |
| 8 | Bật / tắt tính năng theo gói bằng `plan_limits.allow_*` (ví dụ `allow_moovpass`); MoovPark admin sửa ở `/admin/system/plan-limits` | `PlanLimit.java:76` | Thêm cờ `allow_points` — đúng luật "gate bằng entitlement, không bằng loại cây" (ROLE_FUNCTION_MAP §3 luật 7) |
| 9 | Quét hiện chỉ dùng để check-in MoovPass: `/admin/scan` (máy quét kiểu bàn phím) và staff.moovpark.com (`components/scanner/QrScanner.tsx`, camera). Nhân viên chỉ quét được thẻ của node mình và node con. Staff web đăng nhập qua `/api/auth/app/login` (clientType=Staff), nhận **mọi vai trò nhân viên** đang hoạt động | `MoovPassServiceImpl.java:420` (`isAuthorized`), `AuthServiceImpl.processStaffAppLogin` | Quầy trừ điểm làm ở 2 chỗ này, dùng cùng luật phạm vi node. Lễ tân đăng nhập staff web được, không phải sửa đăng nhập |
| 10 | Vai trò nhân viên: RECEPTION, ACADEMIC, SALES, ACCOUNTANT, HR, GATE_SCANNER — chưa có thu ngân | `StaffRole.java` | Q9 chốt: **lễ tân** làm quầy thu điểm, không thêm vai trò |
| 11 | **Chưa có bảng sản phẩm / dịch vụ nào.** Giá đang có chỉ gồm MoovPass (`center_key_configs`), gói học phí và sự kiện | `models/` | Cần bảng danh mục mới |
| 12 | Đã có hàm gửi thông báo đích danh: `notifyParentUser`, `notifyTeacherUser` | `NotificationService.java:163`, `:170` | Báo khách sau mỗi lần nạp / trừ điểm |
| 13 | Migration kế tiếp lúc soát: V20. Churn risk lấy V20 + V21 → ví W1 thành **V22** khi merge `main` (2026-10-03) | `db/migration` | Kiểm lại số trước mỗi đợt có migration |

---

## 2. Ngoài đời làm thế nào

### 2.1 Khu vui chơi (FEC)

- Khách nạp giá trị vào **thẻ / vòng tay RFID hoặc app**: online, ở kiosk, hoặc ở quầy (nhân viên chọn số tiền rồi
  quét thẻ khách). Mua online trước thì tới nơi được gán vào thẻ.
- Khách chạm thẻ để trả ở trò chơi, quầy ăn, quầy lưu niệm, tủ đồ.
- **Một ví gắn được nhiều thẻ** để cả nhà dùng chung; phụ huynh nạp sẵn tiền tiêu cho thẻ của con.
- Mọi lần bán thẻ, nạp, trả đều được ghi cạnh các giao dịch khác để đối soát.
- ROLLER chia giá trị thẻ thành 3 loại: tiền, thời gian (phút), lượt hoạt động. Mất thẻ thì gộp số dư sang thẻ mới.

### 2.2 Khu ẩm thực (food court) — gần nhất với tổ hợp có khu cho thuê

- Thu ngân chung hoặc thẻ trả trước dùng được ở **mọi quầy**; các quầy không cầm tiền.
- Cuối ngày hệ thống tự chia doanh số cho từng quầy **sau khi trừ phí**; hai bên cùng nhìn một bộ số liệu.
- Khách trả thẻ thì được hoàn số dư còn lại. Số dư không ai dùng (breakage) thì chủ khu giữ.
- Đây đúng là cách "thu chung" đã chốt cho khu cho thuê (ROLE_FUNCTION_MAP §11.3 luật 3, §11.9).

### 2.3 Kế toán

- Tiền nạp trước là **khoản nhận trước**: tổ hợp còn nợ khách hàng hoá / dịch vụ, nên chưa phải doanh thu.
- Doanh thu ghi khi khách tiêu. Phần chắc chắn không được dùng (hết hạn) mới ghi doanh thu.
- Royalty trong hợp đồng nhượng quyền **tuỳ hợp đồng**: có nơi tính lúc bán thẻ, có nơi tính lúc tiêu; breakage
  thường bị loại khỏi doanh số tính phí. Xem Q6.

### 2.4 Pháp lý Việt Nam

> Đây không phải tư vấn pháp lý. Cần luật sư xác nhận trước khi mở cho khách thật.

- **Nghị định 52/2024/NĐ-CP, Điều 3 khoản 16:** dịch vụ ví điện tử là dịch vụ của ngân hàng, chi nhánh ngân hàng nước
  ngoài hoặc tổ chức trung gian thanh toán, cho khách **nạp, rút tiền và thanh toán**. Tổ chức không phải ngân hàng
  phải được NHNN cấp phép (vốn tối thiểu 50 tỷ đồng).
- **Điều 8 cấm:**
  - phát hành, cung ứng, sử dụng phương tiện thanh toán không hợp pháp (khoản 6);
  - cung ứng dịch vụ trung gian thanh toán khi chưa được NHNN cấp phép (khoản 7).
- **Thiết kế để không thành ví điện tử:**
  - Điểm chỉ đổi được hàng hoá / dịch vụ trong tổ hợp phát hành.
  - **Không rút tiền**; không chuyển điểm giữa người dùng; không dùng chéo sang tổ hợp khác.
  - Tiền nạp vào thẳng STK / cổng của tổ hợp. MoovPark không đứng giữa dòng tiền — giống cổng thu học phí hiện nay
    (mỗi trung tâm tự kết nối PayOS / VNPAY / Stripe của mình).
  - Trên giao diện gọi là **"điểm"**; không dùng chữ "ví điện tử" hay "số dư tiền".
- **Điểm luật sư cần xem kỹ:** khu cho thuê là **pháp nhân khác** nhưng vẫn nhận điểm của tổ hợp, tức là nhiều người
  bán. Nên ghi rõ trong hợp đồng thuê theo cách khu ẩm thực làm: với khách, tổ hợp là bên bán; khu là bên cung cấp
  theo hợp đồng với tổ hợp.

### 2.5 Hoá đơn VAT

- **Nghị định 123/2020/NĐ-CP, Điều 9:**
  - Bán **hàng hoá**: lập hoá đơn lúc chuyển giao hàng, dù đã thu tiền hay chưa (khoản 1).
  - Cung cấp **dịch vụ**: lập lúc hoàn thành dịch vụ; nhưng nếu thu tiền **trước** thì lập hoá đơn **lúc thu tiền**
    (trừ tiền đặt cọc / tạm ứng) (khoản 2).
  - Điều 4 khoản 1: hàng hoá, dịch vụ dùng để **khuyến mại** cũng phải lập hoá đơn.
- **Cục Thuế hướng dẫn về voucher / phiếu quà tặng** (công văn trả lời doanh nghiệp, ví dụ 54963/CTHN-TTHT ngày
  31/7/2023, 73223/CT-TTHT ngày 19/9/2019, 96153/CT-TTHT ngày 25/12/2019):
  - Phiếu dùng mua **hàng hoá**: lúc bán phiếu chỉ lập chứng từ thu, chưa lập hoá đơn.
  - Phiếu dùng mua **dịch vụ**: lập hoá đơn lúc thu tiền bán phiếu.
  - Khi khách đổi phiếu lấy hàng / dịch vụ: **bên cung cấp** lập hoá đơn.
- **Cập nhật 2026-10-14:** **Nghị định 254/2026/NĐ-CP** (hiệu lực 01/07/2026) **thay** NĐ 123/2020, NĐ 70/2025 và
  Điều 1 NĐ 41/2022. Số điều trích ở mục này theo văn bản cũ — kế toán đối chiếu lại điều khoản tương ứng của NĐ 254
  (nguyên tắc "dịch vụ thu tiền trước thì lập hoá đơn lúc thu tiền" được các nguồn nêu là vẫn giữ). Nguồn tổng hợp:
  [LuatVietnam](https://luatvietnam.vn/tin-van-ban-moi/nghi-dinh-123-2020-nd-cp-va-nghi-dinh-70-2025-nd-cp-ve-hoa-don-chinh-thuc-het-hieu-luc-tu-01-7-2026-186-110076-article.html),
  [Thư viện Pháp luật](https://thuvienphapluat.vn/phap-luat-doanh-nghiep/bai-viet/chinh-thuc-da-co-nghi-dinh-thay-the-nghi-dinh-123-va-nghi-dinh-70-ve-hoa-don-dien-tu-nghi-dinh-254-2026-nd-cp-22136.html).
- **Thuế suất 2026:** giảm 10% → **8%** cho phần lớn hàng hoá, dịch vụ từ 01/07/2025 đến hết **31/12/2026**
  (NQ 204/2025/QH15, NĐ 174/2025) — từ 2027 nhiều món quay về 10%, nên thuế suất phải là dữ liệu, chụp lại theo từng
  giao dịch và đổi hàng loạt được (W10, §7.19). Đồ chơi trẻ em, sách: 5%. Dịch vụ dạy học: không chịu thuế.
  Nguồn: [MISA — NQ 204](https://sme.misa.vn/345425/nghi-quyet-204-2025-qh15/),
  [MISA — NĐ 174](https://sme.misa.vn/345453/nghi-dinh-174-ve-giam-thue-gtgt/).
- **Nghị định 70/2025/NĐ-CP** (sửa NĐ 123, hiệu lực 1/6/2025; nay đã được NĐ 254/2026 thay — theo các nguồn, nghĩa vụ
  dùng hoá đơn từ máy tính tiền với ăn uống / vui chơi giải trí vẫn còn, **kế toán xác nhận**): doanh nghiệp bán thẳng cho người tiêu dùng trong các ngành
  ăn uống, nhà hàng, vui chơi, giải trí... dùng **hoá đơn điện tử khởi tạo từ máy tính tiền**, kết nối cơ quan thuế —
  mỗi lần bán ở quầy sinh một hoá đơn.
- Điểm của tổ hợp dùng được cho **cả hàng hoá lẫn dịch vụ**, của **nhiều đơn vị** — không khớp hẳn trường hợp nào ở
  trên. Cách đã chốt ở §2.6.

### 2.6 Q7 (chốt 2026-10-03): xuất hoá đơn lúc tiêu, tổ hợp là bên xuất

> **Đã đổi 2026-10-08 (§7.17):** user chốt hoá đơn + doanh thu lúc NẠP (đường lùi ở cuối mục này). Phần dưới giữ để
> biết lý do cũ.

**Cách làm:**
1. **Lúc nạp:** tổ hợp lập **chứng từ thu** (biên nhận nạp điểm), không lập hoá đơn GTGT.
2. **Lúc tiêu:** tổ hợp lập hoá đơn cho khách theo từng **đơn tiêu điểm**, đúng tên món và thuế suất của từng món — kể
   cả món của khu cho thuê.
3. **Khu cho thuê xuất hoá đơn cho tổ hợp** theo kỳ đối soát. Hai cách, kế toán chọn:
   - khu xuất giá trị phần khu được nhận (gross − hoa hồng);
   - hoặc khu xuất gross, tổ hợp xuất lại hoá đơn hoa hồng cho khu.
4. **Trước khi mở cho khách thật:** gửi công văn hỏi Cục Thuế quản lý tổ hợp, mô tả đúng mô hình: điểm đa mục đích,
   dùng cho cả hàng hoá và dịch vụ, nhiều đơn vị cung cấp.

**Vì sao:**
- Lúc nạp chưa biết khách mua hàng hoá hay dịch vụ, của khu nào, thuế suất bao nhiêu. Hoá đơn lúc tiêu ghi đúng món
  thật.
- Khớp NĐ 70/2025: Quầy thu điểm chính là chỗ "máy tính tiền" sinh hoá đơn cho từng lần bán.
- Khớp mọi thứ đã chốt: doanh thu (§3.3 luật 5), royalty (Q6) và đối soát đều tính lúc tiêu. Một mốc thời gian cho
  mọi con số.
- Hoàn tiền điểm chưa tiêu (Q5) không phải điều chỉnh hoá đơn nào.
- Phần trả bằng điểm thưởng ghi trên hoá đơn là khuyến mại hoặc giảm giá (kế toán chọn cách ghi). Hệ thống đã tách
  điểm nạp / điểm thưởng theo từng đơn nên làm được.
- Tổ hợp là bên bán duy nhất với khách:
  - Khách nhận một hoá đơn cho một đơn, dù mua ở quầy nào.
  - Khớp cách đóng khung pháp lý ở §2.4.
  - Tránh việc tổ hợp "thu hộ" tiền cho pháp nhân khác. NĐ 52/2024 xếp dịch vụ hỗ trợ thu hộ, chi hộ vào nhóm trung
    gian thanh toán phải xin phép — luật sư xác nhận điểm này.
- Khác học phí: học phí của khu cho thuê vẫn do khu là bên bán (P3/P4 giữ nguyên). Điểm là công cụ của riêng tổ hợp nên
  tổ hợp đứng tên bán.

**Rủi ro và đường lùi:**
- Cơ quan thuế có thể coi phần điểm dùng cho dịch vụ (lượt chơi) là "thu tiền trước khi cung cấp dịch vụ", tức phải
  lập hoá đơn lúc nạp (Điều 9 khoản 2). Công văn hỏi ở bước 4 để chốt.
- Nếu Cục Thuế trả lời "lập lúc nạp": tổ hợp lập hoá đơn ở lần nạp (dòng hoá đơn nạp đã có trong hệ thống), lúc tiêu
  chỉ còn lập hoá đơn cho phần khuyến mại. Hệ thống làm được cả hai cách nên không chặn code.
- Điểm nạp không hết hạn (Q4) mà khách không bao giờ tiêu thì phần đó không bao giờ có hoá đơn. Kế toán cần chính sách
  cho số dư treo lâu (ví dụ 24 tháng không hoạt động).
- Hệ thống **chưa tích hợp nhà cung cấp hoá đơn điện tử nào** — chỉ có đánh dấu tay "đã xuất ngoài hệ thống"
  (`VatInvoiceRequestService.markIssued`, cột `einvoice_status`). Bản đầu: xuất bảng kê đơn tiêu điểm theo ngày cho kế
  toán. **Không tích hợp** API nhà cung cấp HĐĐT (W7 bỏ 2026-10-05): kế toán xuất hoá đơn thủ công ở phần mềm riêng.

---

## 3. Mô hình đề xuất

### 3.1 Khái niệm

| Khái niệm | Nghĩa | Ai cấu hình |
|---|---|---|
| **Chương trình điểm** | Mỗi tổ hợp có đúng một chương trình: tên đơn vị (ví dụ "Moov Point", "Xu"), **mệnh giá** (ví dụ 1 điểm = 1.000đ), tiền tệ theo nước của tổ hợp, hạn điểm thưởng, số dư tối đa mỗi ví, trần không cần PIN, chính sách hoàn | Chủ tổ hợp |
| **Gói nạp** | Trả A tiền, nhận P điểm nạp + B điểm thưởng. Có thể thêm kiểu "tự nhập số tiền" (bội số mệnh giá, không thưởng) | Chủ tổ hợp |
| **Ví điểm** | 1 ví cho 1 người ở 1 tổ hợp. Chủ ví: **phụ huynh** (cả nhà dùng chung) và **giáo viên** | Hệ thống tự tạo khi người dùng mở màn ví lần đầu |
| **Điểm nạp** | Mua bằng tiền; giá trị tiền = số điểm × mệnh giá; hoàn được theo chính sách | — |
| **Điểm thưởng** | Tặng kèm gói, khuyến mãi, bồi thường; có hạn; giá trị doanh thu bằng 0; không hoàn | — |
| **Món** (sản phẩm / dịch vụ) | Đồ ăn, đồ uống, đồ chơi, lượt chơi, dịch vụ, cho thuê... Mỗi món có **người bán** (tổ hợp hoặc một khu), giá bằng điểm, ảnh, nhóm, bật / tắt, cờ "nhận điểm thưởng" | Tổ hợp (món của tổ hợp và khu tự vận hành); khu cho thuê tự quản món của mình |
| **Đơn tiêu điểm** | Một lần trừ điểm tại một quầy, gồm một hoặc nhiều món | Lễ tân (hoặc chủ tổ hợp / chủ khu) tạo ở quầy |
| **Điểm đang lưu hành** | Tổng điểm nạp chưa tiêu × mệnh giá = số tiền tổ hợp đang nợ khách | Hệ thống tính |

### 3.2 Dòng tiền và dòng điểm

```mermaid
flowchart LR
    KH["Phụ huynh / Giáo viên"] -->|"nạp tiền: app, chuyển khoản, quầy"| TK[("STK / cổng của TỔ HỢP")]
    TK --> HD["Hoá đơn nạp điểm<br/>người giữ tiền = tổ hợp<br/>KHÔNG vào doanh thu"]
    HD --> VI["Ví: + điểm nạp, + điểm thưởng"]
    VI -->|"khách đưa QR, nhân viên quét"| DON["Đơn tiêu điểm"]
    DON -->|"món của tổ hợp / khu tự vận hành"| DT1["Sổ doanh thu:<br/>doanh thu tổ hợp"]
    DON -->|"món của khu cho thuê"| DT2["Sổ doanh thu:<br/>người bán = khu, giữ tiền = tổ hợp,<br/>% hoa hồng của khu"]
    DT2 --> DS["Đối soát P3:<br/>tổ hợp trả khu = giữ hộ − hoa hồng"]
    DT1 --> RY["Royalty MoovPark (Q6)"]
    DT2 --> RY
```

### 3.3 Luật (bất biến)

1. **Một tổ hợp = một chương trình điểm.** Điểm không dùng được ở tổ hợp khác; ví gắn với root của tổ hợp.
2. **Tiền nạp luôn về merchant của root**, kể cả khi khu cho thuê "tự thu" học phí. Ví là công cụ thu chung, giống thẻ
   khu ẩm thực.
3. **Không rút tiền, không chuyển điểm.** Hoàn tiền là thao tác ngoại lệ của chủ tổ hợp hoặc kế toán: bắt buộc có lý
   do, chỉ hoàn **điểm nạp chưa tiêu**, điểm thưởng bị huỷ cùng lúc.
4. **Mọi thay đổi số dư = 1 dòng sổ điểm.** Sổ chỉ ghi thêm và ghi kèm số dư sau giao dịch. Sửa sai bằng dòng đảo,
   không sửa dòng cũ — cùng cách làm của `revenue_ledger`.
5. **Nạp không phải doanh thu; tiêu mới là doanh thu.** Đây là ngoại lệ có chủ ý của luật §3 số 3 trong
   ROLE_FUNCTION_MAP ("mọi hoá đơn CONFIRMED có đúng 1 dòng ledger"): hoá đơn nạp điểm không có dòng doanh thu, doanh
   thu ghi lúc tiêu. Muốn giữ nửa sau của luật đó ("doanh thu tenant và phí nền tảng dùng cùng một nguồn") thì royalty
   cũng phải tính lúc tiêu (Q6).
6. **Giá gói = số điểm nạp × mệnh giá.** Mọi ưu đãi chỉ nằm ở điểm thưởng. Ví dụ "nạp 450.000đ được 500 điểm" phải
   khai là 450 điểm nạp + 50 điểm thưởng. Nhờ vậy điểm nạp luôn mang đúng giá trị tiền, và doanh thu cộng dồn luôn bằng
   tiền đã thu.
7. **Mệnh giá bị khoá sau khi phát hành điểm đầu tiên.** Muốn "tăng giá" thì tăng giá điểm của món. Đổi mệnh giá khi
   khách đang giữ điểm là đổi giá trị tiền của khách.
8. **Điểm thưởng chỉ tiêu được ở món của tổ hợp và khu tự vận hành.** Món của khu cho thuê luôn "không nhận điểm
   thưởng". Nếu không, tổ hợp phải trả tiền thật cho khu vì điểm do chính mình tặng.
9. **Thứ tự trừ:** điểm thưởng sắp hết hạn trừ trước, rồi tới điểm nạp. Món không nhận điểm thưởng thì chỉ trừ điểm
   nạp.
10. **Người bán theo đơn vị vận hành** (ĐVVH, ROLE_FUNCTION_MAP §11.3 luật 5):
    - Món của tổ hợp: `zone_id` NULL.
    - Món của khu tự vận hành: `zone_id` = khu, chỉ để thống kê; hoa hồng 0; đối soát đã bỏ khu tự vận hành (giống học
      phí hiện nay).
    - Món của khu cho thuê: `zone_id` = khu; `commission_rate` lấy từ `partners.commission_percent` của khu.
    - Mọi dòng: `custodian_node_id` = tổ hợp.
11. **Quyền trừ điểm (Q9):** chủ tổ hợp, chủ khu cho thuê và **lễ tân**. Lễ tân gắn tổ hợp trừ được món của mọi khu;
    lễ tân gắn khu chỉ trừ được món của khu mình (cùng luật phạm vi node với `isAuthorized`). Quét cổng (GATE_SCANNER)
    và các vai trò khác không trừ điểm.
12. **Đồ của khu cho thuê, tổ hợp chỉ xem** (P4.3): danh mục và giá điểm của khu cho thuê do chính khu sửa.

### 3.4 Ví dụ bằng số

Giả định: mệnh giá 1 điểm = 1.000đ; khu cho thuê "RoboKids" có hoa hồng 15%.

| Bước | Ví (nạp / thưởng) | Sổ doanh thu | Điểm đang lưu hành |
|---|---|---|---|
| Phụ huynh nạp gói 500.000đ = 500 nạp + 50 thưởng (hạn 90 ngày); tiền vào PayOS của tổ hợp | 500 / 50 | Không ghi. Chỉ có hoá đơn 500.000đ, người giữ tiền = tổ hợp | 500.000đ |
| Mua nước ở quầy của tổ hợp, 30 điểm | 500 / 20 | 0đ (trừ toàn bộ bằng điểm thưởng) | 500.000đ |
| Mua 1 lượt RoboKids, 100 điểm (món không nhận thưởng) | 400 / 20 | Khu RoboKids: gross 100.000đ, hoa hồng 15.000đ, phần khu 85.000đ, giữ tiền = tổ hợp | 400.000đ |
| Mua bánh ở quầy của tổ hợp, 40 điểm | 380 / 0 | Tổ hợp: 20.000đ (20 điểm thưởng + 20 điểm nạp) | 380.000đ |
| Cuối kỳ đối soát | | Tổ hợp chuyển cho RoboKids 100.000 − 15.000 = **85.000đ** | |

Kiểm tra: tiền đã thu 500.000đ = doanh thu 120.000đ (100.000 + 20.000) + điểm đang lưu hành 380.000đ. Không lệch
đồng nào.

---

## 4. Luồng nghiệp vụ

### 4.1 Nạp điểm — 3 kênh

| Kênh | Ai | Cách | Có cần duyệt? |
|---|---|---|---|
| **App** | Phụ huynh, giáo viên | Chọn gói → mở link PayOS / VNPAY / Stripe của tổ hợp (`TuitionPaymentIntent` nguồn `POINT_TOPUP`) → webhook xác nhận đúng số tiền → cộng điểm | **Không.** Khác nạp buổi MoovPass (phải tư vấn số buổi): giá ở đây đã cố định theo gói |
| **Chuyển khoản + ảnh** | Phụ huynh, giáo viên | Chuyển vào STK của tổ hợp, nộp ảnh chứng từ (`ManualPaymentProof`) → người có quyền xác nhận (`finance_settings.confirmRoles`) duyệt → cộng điểm | Có, như học phí hiện nay |
| **Tại quầy** | Lễ tân, kế toán | Thu tiền mặt / chuyển khoản / quẹt thẻ; tìm khách theo tên, SĐT hoặc quét QR; nạp → hoá đơn `CASH` hoặc `BANK_TRANSFER` → cộng điểm. Cuối ca đối chiếu két | Nhân viên làm luôn |

Tặng điểm thưởng (khuyến mãi, bồi thường): chỉ chủ tổ hợp, bắt buộc lý do, có audit.

### 4.2 Trả bằng điểm tại quầy

1. Khách mở app, bấm **"Trả bằng điểm"**. App hiện **QR động**:
   - sống 90 giây, dùng được 1 lần;
   - mang **trần điểm** do khách chọn. Mặc định bằng trần không cần PIN (ví dụ 300 điểm); muốn cao hơn thì nhập PIN
     trong app trước khi hiện QR.
2. Lễ tân ở quầy quét QR bằng Quầy thu điểm trên admin web (máy quét kiểu bàn phím hoặc dán mã). Màn hình hiện tên, ảnh đại diện
   và số điểm **dùng được tại quầy này** (điểm thưởng chỉ được tính nếu quầy nhận).
3. Lễ tân chọn món trong danh mục của quầy (hoặc nhập số điểm), rồi bấm **Trừ điểm**.
4. BE làm trong **một transaction**: khoá dòng ví; kiểm số dư, trần của QR, trạng thái ví; trừ điểm; ghi sổ điểm, đơn
   và sổ doanh thu. Mỗi lần bấm kèm `Idempotency-Key`, nên mạng chập chờn cũng không trừ 2 lần.
5. Khách nhận thông báo, ví dụ: "Đã trừ 120 điểm tại Quầy nước — còn 380 điểm".
6. **Huỷ đơn:**
   - Lễ tân huỷ được đơn của chính mình trong 15 phút (trong ca). Hệ thống ghi dòng đảo ở sổ điểm và sổ doanh thu.
   - Quá 15 phút thì chỉ chủ tổ hợp hoặc kế toán hoàn được.

Bản đầu không có chế độ offline: mất mạng thì quầy tạm thu tiền mặt.

### 4.3 Hết hạn, hoàn tiền, khoá ví

- **Điểm thưởng hết hạn:** job hằng đêm trừ theo từng lô (lô cũ trước), ghi dòng `BONUS_EXPIRE`. Không có doanh thu vì
  giá trị bằng 0. App báo trước 7 ngày.
- **Điểm nạp:** đề xuất **không hết hạn** ở bản đầu (Q4). Nếu sau này đặt hạn thì phần hết hạn ghi doanh thu tổ hợp,
  loại `POINT_BREAKAGE`.
- **Hoàn tiền:**
  1. Khách yêu cầu tại quầy.
  2. Chủ tổ hợp hoặc kế toán duyệt.
  3. Hệ thống trừ hết điểm nạp còn lại và huỷ điểm thưởng.
  4. Tổ hợp chi tiền ngoài hệ thống (tiền mặt / chuyển khoản). Hệ thống ghi dòng sổ điểm `REFUND` và cách ghi ngược
     hoá đơn nạp (hoá đơn âm hoặc trạng thái "đã hoàn" — chọn khi làm W2).
- **Khoá ví:** khách báo mất điện thoại hoặc có dấu hiệu gian lận thì nhân viên khoá ví; mọi QR mới bị từ chối.

---

## 5. Admin web (moovpark-web)

### 5.1 Menu và màn hình

Root COMPLEX, nhóm **"Bán tại tổ hợp"** (`role-config.ts:455`; `COMPLEX_MENU` ở dòng 550):

```
BÁN TẠI TỔ HỢP   MoovPass & vé · Sự kiện · Quét cổng · Ví điểm [Mới] · Quầy thu điểm [Mới]
```

**Ví điểm** (`/admin/points`) — một trang nhiều tab, giống MoovPass hub:
- *Tổng quan:* điểm đang lưu hành (quy ra tiền), nạp hôm nay / tháng này, điểm tiêu theo khu, món bán chạy, điểm
  thưởng đã dùng (chi phí khuyến mãi), điểm thưởng sắp hết hạn.
- *Gói nạp:* thêm / sửa / ẩn gói; kiểm luật "giá = điểm nạp × mệnh giá".
- *Sản phẩm & dịch vụ:* bảng món theo khu (lọc bằng bộ chọn khu ở header). Món của khu cho thuê có nhãn "chỉ xem".
  Tên món đa ngôn ngữ như các nội dung tenant khác (đi qua duyệt bản dịch nếu tổ hợp bật).
- *Ví khách:* tìm theo tên / SĐT; xem số dư, lịch sử; khoá ví; điều chỉnh / hoàn tiền (chủ và kế toán).
- *Giao dịch điểm:* sổ điểm; lọc theo khu, nhân viên, loại, ngày; xuất CSV.
- *Cài đặt:* mệnh giá (khoá sau lần phát hành đầu), tên đơn vị, hạn điểm thưởng, số dư tối đa, trần không PIN, chính
  sách hoàn, bật / tắt từng kênh nạp.

**Quầy thu điểm** (`/admin/points/pos`): chọn quầy (khu), quét QR, giỏ món, trừ điểm, huỷ đơn vừa tạo, nạp tại quầy,
chốt ca. Lễ tân có mục này trong menu của mình (thêm route vào `ROLE_ALLOWED_ROUTES[RECEPTION]`).

Trang chờ `/admin/marketplace`: đề xuất **bỏ**, hoặc chuyển hướng sang tab *Sản phẩm & dịch vụ*.

**Khu cho thuê** (menu chi nhánh, nhóm "Sự kiện & MoovPass"): thêm *Sản phẩm & dịch vụ* (món của khu) và *Quầy thu
điểm*. Doanh thu điểm hiện sẵn trong *Doanh thu của tôi* và *Đối soát*.

**Khu tự vận hành:** không có màn quản lý (tổ hợp quản). Lễ tân gắn khu vẫn dùng *Quầy thu điểm* cho món của khu.

**Các màn tài chính có sẵn — sửa nhẹ:**
- *Doanh thu:* thêm nguồn "Tiêu điểm"; phần "Tiền đang giữ" thêm dòng "Tiền nạp điểm khách chưa tiêu".
- *Hoá đơn / Giao dịch:* hiện hoá đơn nạp điểm. Người trả có thể là giáo viên — Collection Hub hiện chỉ hiện tên học
  viên / phụ huynh.
- *Đối soát:* không sửa (§1 dòng 6).

**MoovPark admin (SYSTEM_ADMIN):**
- Bật cờ `allow_points` cho gói COMPLEX ở `/admin/system/plan-limits`.
- Trang royalty theo Q6.
- Về sau: bảng "điểm đang lưu hành" của mọi tổ hợp để theo dõi rủi ro.

### 5.2 Ai làm gì

Ký hiệu: ● toàn quyền · ◐ giới hạn · ○ chỉ xem · — không có.

Q9 đã chốt: **lễ tân** làm quầy thu điểm; không thêm vai trò Thu ngân. "Lễ tân gắn khu" là nhân viên vai trò RECEPTION
có `staff.partnerId` = khu.

| Việc | Chủ tổ hợp | Kế toán | Lễ tân gắn tổ hợp | Chủ khu cho thuê | Lễ tân gắn khu |
|---|---|---|---|---|---|
| Cài đặt chương trình, gói nạp, tặng điểm | ● | ○ | — | — | — |
| Món của tổ hợp và khu tự vận hành | ● | ○ | ○ | — | ○ (khu tự vận hành) |
| Món của khu cho thuê | ○ | ○ | ○ | ● | ○ |
| Trừ điểm (quầy) | ● | — | ● (mọi khu) | ● (món của khu) | ● (món của khu) |
| Nạp tại quầy | ● | ● | ● | — | — |
| Duyệt chuyển khoản nạp | theo `confirmRoles` | theo `confirmRoles` | theo `confirmRoles` | — | — |
| Huỷ đơn trong 15 phút | ● | — | ◐ đơn của mình | ● | ◐ đơn của mình |
| Hoàn tiền, điều chỉnh điểm | ● | ● | — | — | — |
| Xem ví khách | ● | ● | ◐ tra cứu, lúc quét | — | ◐ lúc quét |
| Báo cáo | ● | ● | ◐ chốt ca của mình | ● (của khu) | ◐ chốt ca của mình |

- Quét cổng (GATE_SCANNER), Học vụ, Kinh doanh, HR: không có quyền điểm.
- Khu cho thuê **không thấy số dư ví của khách**; chỉ thấy đơn bán của mình. Lễ tân gắn khu chỉ thấy số điểm dùng được
  lúc quét, không xem được lịch sử ví.
- Lễ tân gắn khu (cả khu tự vận hành lẫn khu cho thuê) **không nạp điểm**. Tiền nạp luôn về tổ hợp (§3.3 luật 2), nên
  chỉ quầy của tổ hợp thu tiền nạp; tiền nạp và két tiền mặt nằm một chỗ, dễ chốt ca.

---

## 6. Câu hỏi đã chốt

✅ **Chốt 2026-10-03:** mọi câu làm theo cột "Đề xuất", riêng **Q9** đổi thành *lễ tân làm quầy thu điểm, không thêm
vai trò Thu ngân*. Q7 chốt cùng ngày theo §2.6; kế toán vẫn xác nhận và tổ hợp gửi công văn hỏi Cục Thuế, nên hệ thống
giữ đường lùi "lập hoá đơn lúc nạp".

| # | Câu hỏi | Đề xuất (= quyết định, trừ Q9) | Vì sao |
|---|---|---|---|
| Q1 | Phạm vi: chỉ COMPLEX, hay cả CENTER (bán sách, đồng phục)? | Bản đầu chỉ COMPLEX. **Mở rộng 2026-10-05: cả chuỗi trung tâm gói Hyper License** (sách, đồng phục, sự kiện, căng tin ở chi nhánh); CENTER gói khác không có. Gate: cờ gói `allow_points` + loại cây (`PointsAccessGuard.supportsPoints`) | Chuỗi Hyper có nhiều chi nhánh bán hàng. Một ví cho cả chuỗi, tiêu ở mọi chi nhánh trực thuộc (user chốt). Chi tiết §7.10 |
| Q1b | Chi nhánh nhượng quyền của chuỗi trung tâm có bán / nhận nạp bằng điểm không? | **Không** ở bản đầu (quyết 2026-10-05) | Tiền nạp nằm ở trụ sở mà tiêu ở công ty khác — gần ví điện tử nhiều bên (NĐ 52/2024). Mở sau khi luật sư xem §2.4. Khu cho thuê của tổ hợp vẫn bán (mô hình khu ẩm thực, cùng địa điểm) |
| Q2 | Mệnh giá và tên đơn vị? | Tổ hợp tự đặt; mặc định **1 điểm = 1.000đ**, tên "điểm"; khoá sau lần phát hành đầu | Số tròn dễ nhẩm; khoá để không đổi giá trị tiền của khách |
| Q3 | Có điểm thưởng không? Hạn bao lâu? | **Có**; mặc định **90 ngày**; khu cho thuê không nhận | Thưởng khi nạp là đòn bẩy bán hàng chính của khu vui chơi; luật 8 tránh nợ thật với khu |
| Q4 | Điểm nạp có hết hạn không? | **Không** ở bản đầu | Ít khiếu nại, ít rủi ro pháp lý; xem lại khi có số liệu thật |
| Q5 | Có hoàn tiền điểm nạp chưa tiêu không? | **Có, như ngoại lệ:** tại quầy, chủ hoặc kế toán duyệt, huỷ điểm thưởng | Khu ẩm thực vẫn hoàn số dư khi khách trả thẻ; không hoàn thì dễ bị khiếu nại |
| Q6 | Royalty MoovPark tính lúc **nạp** hay lúc **tiêu**? | **Lúc tiêu** | Giữ luật "doanh thu tenant và phí nền tảng dùng cùng một nguồn"; hoàn tiền không phải đảo phí. Cái giá: sửa `PlatformFeeCalculator` (bỏ hoá đơn nạp, thêm dòng tiêu điểm từ ledger). Tính lúc nạp thì không phải sửa calculator, nhưng hai con số sẽ lệch nhau theo thời gian |
| Q7 | Hoá đơn VAT xuất lúc nạp hay lúc tiêu? Món của khu cho thuê thì ai xuất? | ✅ **Chốt 2026-10-03: xuất lúc tiêu, tổ hợp xuất cho mọi món** (kể cả món khu cho thuê); lúc nạp chỉ lập chứng từ thu; khu cho thuê xuất hoá đơn cho tổ hợp theo kỳ đối soát. ⏳ Kế toán xác nhận + công văn hỏi Cục Thuế trước khi mở cho khách thật | Chi tiết §2.6. Hệ thống làm được cả hai cách, nên không chặn W1–W5 |
| Q8 | Giáo viên nạp bằng tiền, hay tổ hợp cấp điểm phúc lợi hằng tháng? | Bản đầu: **nạp như phụ huynh**. Điểm phúc lợi: **bỏ** (2026-10-06) | Điểm phúc lợi là thu nhập: dính bảng lương P4.10 và thuế |
| Q9 | Thêm vai trò **Thu ngân** (CASHIER) hay dùng Lễ tân + Quét cổng? | ~~Thêm CASHIER~~ → **Chốt: lễ tân (RECEPTION)**, không thêm vai trò. Quét cổng không trừ điểm | Quyết định của user 2026-10-03. Không phải sửa enum, JWT, `HR_ASSIGNABLE`. Đổi lại: người đứng quầy ăn / đồ chơi mang đủ quyền lễ tân (học viên, đăng ký, MoovPass) — cần thì khoá bớt bằng phạm vi node (gắn khu) |
| Q10 | Con tiêu bằng thẻ MoovPass của con (QR tĩnh), có hạn mức theo ngày? | ✅ **Làm ở W6** (V29, §7.12): mặc định tắt, phụ huynh bật từng thẻ, hạn mức ngày | Ai chụp được QR tĩnh là tiêu được; cần hạn mức nhỏ và phụ huynh tự bật |
| Q11 | Khách vãng lai không có app: bán thẻ điểm in QR tại quầy? | **Bỏ** (2026-10-06) | Cần ví vô danh; khó hoàn tiền |
| Q12 | Đặt món trong app, nhận tại quầy? | **Bỏ** (2026-10-06) | Cần màn hình nhận đơn ở quầy / bếp |
| Q13 | Số dư tối đa mỗi ví? | **Có**, tổ hợp đặt; mặc định **5.000.000đ** | Giới hạn rủi ro và số tiền khách gửi trước |
| Q14 | Có dùng điểm trả **học phí** hoặc vé sự kiện không? | **Không** ở bản đầu | Học phí thuộc lớp và có luồng thu riêng theo hợp đồng của từng khu (§11.3); trộn vào ví làm rối đối soát |

---

## 7. Thiết kế kỹ thuật (cho W1–W3)

### 7.1 Bảng — mỗi đợt một migration

Bản đầu của plan định gộp mọi bảng vào một migration. Khi làm W1 (2026-10-03) đổi thành **mỗi đợt một migration**: bảng
của W2/W3 chốt cột khi làm tới đợt đó, không tạo trước những bảng chưa có code. **V22** = W1 (V20, V21 thuộc churn
risk; ban đầu viết là V21, đổi số khi merge `main`).

**Đã có ở V22 (W1):**

| Bảng | Cột chính |
|---|---|
| `plan_limits` | thêm `allow_points` (mặc định false; V22 bật cho gói HYPER_LICENSING) |
| `point_programs` | `root_partner_id` UNIQUE, `enabled`, `unit_name`, `face_value`, `currency_code`, `bonus_expiry_days`, `max_balance_points`, `face_value_locked_at`, timestamps |
| `point_topup_packages` | `root_partner_id`, `name`, `paid_points`, `bonus_points`, `active`, `sort_order`. **Không có cột giá**: giá = `paid_points × face_value`, tính lúc đọc (luật 6 đúng sẵn từ cấu trúc) |
| `point_catalog_items` | `root_partner_id`, `seller_node_id`, `name`, `category`, `price_points`, `image_url`, `accepts_bonus`, `vat_rate` (Q7), `active`, `sort_order` |
| `point_wallets` | `root_partner_id`, `owner_type` (PARENT / TEACHER), `owner_id`, `paid_balance`, `bonus_balance`, `status` (ACTIVE / LOCKED). UNIQUE (`root_partner_id`, `owner_type`, `owner_id`); CHECK số dư ≥ 0 |
| `point_ledger` | `wallet_id`, `entry_type` (TOPUP, BONUS_GRANT, REDEEM, REDEEM_VOID, REFUND, BONUS_EXPIRE, ADJUST), `paid_delta`, `bonus_delta`, `paid_after`, `bonus_after`, `ref_id`, `actor_user_id`, `idempotency_key` UNIQUE, `note`. `ref_id` đổi nghĩa theo `entry_type` như `revenue_ledger.source_ref_id` (TOPUP → lần nạp, REDEEM → đơn) — thay cho các cột `topup_id` / `order_id` / `seller_node_id` / `money_amount` ở bản đầu: tiền và người bán nằm ở lần nạp và đơn |
| `point_bonus_lots` | `wallet_id`, `ledger_id`, `granted_points`, `remaining_points`, `expires_at` |

**Để các đợt sau:**

| Đợt | Bảng / cột |
|---|---|
| W2 ✅ V23 | `point_topups` (`root_partner_id`, `wallet_id`, `package_id`, `channel` APP / COUNTER, `status` PENDING / PAID / CANCELLED, `amount`, `currency_code`, `paid_points`, `bonus_points`, `request_key` UNIQUE theo tổ hợp, `created_by_user_id`, `paid_at`); `invoices.point_topup_id` UNIQUE + FK. Bỏ so với bản phác: kênh MANUAL (chuyển khoản là cách trả của lần nạp APP, nằm ở hoá đơn), cột `invoice_id` (một chiều qua `invoices.point_topup_id`, tránh hai FK ngược nhau). `refund_enabled` và bật / tắt từng kênh: làm ở V28 (W5b, §7.11) |
| W3 ✅ V24 | `point_orders` (`root_partner_id`, `wallet_id`, `seller_node_id`, `status` COMPLETED / VOIDED, `total_points`, `paid_points`, `bonus_points`, `money_value`, `currency_code`, `staff_user_id`, `pay_token_id`, `request_key` UNIQUE theo tổ hợp, `note`, `voided_*`, `einvoice_status`) + `point_order_items` (`item_id`, `name_snapshot`, `unit_points`, `quantity`, `accepts_bonus`, `vat_rate_snapshot`); `point_pay_tokens` (`token_hash` SHA-256 UNIQUE, `wallet_id`, `max_points`, `expires_at`, `used_at`); `point_ledger_lot_use`; `point_programs.no_pin_limit_points`; `point_wallets.pin_hash`, `pin_failed_attempts`, `pin_locked_until`; `revenue_ledger` thêm `POINT_REDEMPTION`, `POINT_REDEMPTION_REVERSAL`. Bỏ so với bản phác: `channel` của đơn (chỉ có quầy), `einvoice_ref` (W7 đã bỏ) |
| ✅ V37 | `point_programs.unit_name_i18n`, `name_i18n` của `point_topup_packages` / `point_catalog_items` / `point_topup_campaigns` (§7.16) |
| — | `audience` của gói (chỉ phụ huynh / chỉ giáo viên): bỏ khỏi bản đầu, thêm khi có nhu cầu thật |

Bảng cũ `wallets` / `wallet_transactions`: gỡ quyền đọc của phụ huynh ở W5; xoá hẳn ở V36 (§7.16).
Lưu ý: app Flutter cũ (`moovpark-mobile`) vẫn gọi API ví cũ, nên gỡ quyền thì màn ví của app đó báo lỗi. Chỉ gỡ khi
chắc app cũ không còn người dùng.

### 7.2 Enum và chỗ sửa trong code có sẵn

- `TuitionPaymentSourceType.POINT_TOPUP` + một service implement `TuitionPaymentApplier` và `ManualPaymentApplier`. Làm
  theo mẫu `MoovPassTopUpServiceImpl`: khoá intent trước rồi khoá lần nạp, kiểm số tiền, idempotent.
- `RevenueSourceType.POINT_REDEMPTION`, `POINT_REDEMPTION_REVERSAL` (thêm vào `isReversal()`), và `POINT_BREAKAGE`
  nếu Q4 đổi.
- `Invoice.point_topup_id` (UNIQUE) để hoá đơn nạp trỏ về lần nạp.
- `RevenueLedgerService.recordPointRedemption(order)` và `recordPointRedemptionReversal(...)`.
- `PlatformFeeCalculator`: sửa theo Q6.
- `CollectionHubServiceImpl`: thêm nhánh `POINT_TOPUP` (nhãn nguồn; người trả có thể là giáo viên).
- Q7 (§2.6): hoá đơn nạp điểm là **chứng từ thu** — tắt ô "yêu cầu hoá đơn VAT" ở luồng nạp. Thêm **bảng kê đơn
  tiêu điểm** theo ngày / theo khu (CSV: món, số lượng, thuế suất, phần điểm nạp, phần điểm thưởng) cho kế toán lập hoá
  đơn, và bảng kê theo kỳ đối soát để khu cho thuê xuất hoá đơn cho tổ hợp. Nếu Cục Thuế trả lời "lập lúc nạp" thì bật
  lại yêu cầu hoá đơn ở luồng nạp.
- `plan_limits.allow_points` + feature mới trong `PlanQuotaValidator`; FE đọc qua `/subscription/plan-usage`.
- Q9 = lễ tân: **không** thêm `StaffRole`. Quyền quầy lấy theo `StaffRole.RECEPTION` (+ chủ tổ hợp, chủ khu cho thuê):
  BE kiểm vai trò ở endpoint `/pos/**`; web thêm `/admin/points/pos` vào `ROLE_ALLOWED_ROUTES[RECEPTION]`. Staff web không
  có chế độ thu điểm (xem §7.8).
- `security/Endpoints.java`: đăng ký các nhóm URL mới.
- Khoá dòng ví: khi làm W1 đổi từ `findByIdForUpdate` sang `EntityManager.refresh(ví, PESSIMISTIC_WRITE)` — xem §7.5.

### 7.3 API (phác thảo)

| Nhóm | Endpoint | Ai gọi |
|---|---|---|
| Cấu hình | `GET/PUT /api/partner/points/program` · CRUD `/api/partner/points/packages` · CRUD `/api/partner/points/catalog` | Chủ tổ hợp; khu cho thuê sửa danh mục của mình |
| Quản lý ví | `GET /api/partner/points/wallets?q=` · `GET /api/partner/points/ledger` · `POST /api/partner/points/wallets/{id}/lock` · `POST .../wallets/{id}/adjust` · `POST .../wallets/{id}/refund` | Chủ, kế toán |
| Quầy | `POST /api/partner/points/pos/resolve` (token → xem trước ví) · `POST .../pos/charge` (header `Idempotency-Key`) · `POST .../pos/orders/{id}/void` · `POST .../pos/topups` · `GET .../pos/shift-summary` | Chủ tổ hợp, chủ khu cho thuê, lễ tân (gắn tổ hợp hoặc gắn khu). `pos/topups` chỉ chủ tổ hợp, kế toán, lễ tân gắn tổ hợp |
| App | `GET /api/app/points/wallet` · `GET /api/app/points/packages` · `POST /api/app/points/topups` (trả về link thanh toán) · `POST /api/app/points/topups/{id}/manual-proof` · `GET /api/app/points/ledger` · `POST /api/app/points/pay-token` · `PUT /api/app/points/pin` · `GET /api/app/points/catalog` | Phụ huynh, giáo viên |
| Báo cáo | `GET /api/partner/points/reports/summary` · `.../reports/by-zone` | Chủ, kế toán, chủ khu (số của khu) |

### 7.4 Test bắt buộc

- Hai quầy cùng trừ một ví một lúc: không âm, tổng đúng.
- Bấm "Trừ điểm" 2 lần với cùng `Idempotency-Key`: chỉ ra 1 đơn.
- Webhook nạp về 2 lần: cộng điểm 1 lần. Sai số tiền: không cộng.
- Thứ tự trừ điểm thưởng / điểm nạp; món của khu cho thuê không trừ điểm thưởng.
- Dòng tiêu điểm ở khu cho thuê vào đối soát đúng (giữ hộ − hoa hồng).
- QR hết hạn, đã dùng, hoặc vượt trần: bị từ chối.
- Huỷ đơn trong và ngoài 15 phút; hoàn tiền thì điểm thưởng bị huỷ.
- ~~Gói sai luật "giá = điểm nạp × mệnh giá": trả 400.~~ Không cần nữa: giá gói tính từ mệnh giá, không có đường lưu giá
  sai (§7.1).

### 7.5 W1 đã làm (2026-10-03)

Commit `dd768ae` trên branch `wallet` (2026-10-03). **Đã merge `main` cùng ngày** (`024c7a9`); khi merge đổi
`V21__points_wallet_foundation.sql` → `V22__points_wallet_foundation.sql` vì `main` đã có V21 churn risk.

**Đã có:**
- Migration `V22__points_wallet_foundation.sql` (§7.1).
- Entity + repository: `PointProgram`, `PointTopupPackage`, `PointCatalogItem`, `PointWallet`, `PointLedgerEntry`,
  `PointBonusLot`; enum `PointWalletOwnerType`, `PointWalletStatus`, `PointLedgerEntryType`, `PointCatalogCategory`.
- Cờ gói: `PlanLimit.allowPoints`, `PlanFeature.POINTS`, màn plan-limits của MoovPark admin (request / response /
  controller), `/subscription/plan-usage` trả `allowPoints`.
- `services/points/`:
  - `PointsAccessGuard` — ví điểm cần cờ gói **và** root là COMPLEX (gói HYPER_LICENSING dùng chung với CENTER Hyper).
    Đọc cấu hình chỉ cần root COMPLEX; ghi cần thêm cờ gói.
  - `PointProgramService` — mặc định theo nước (VN: 1 điểm = 1.000đ, tên "điểm", trần 5.000 điểm nạp); khoá mệnh giá ở
    lần cộng điểm đầu bằng khoá dòng chương trình.
  - `PointPackageService` — chỉ chủ tổ hợp sửa; giá tính, không lưu.
  - `PointCatalogService` — luật §5.2: chủ tổ hợp sửa món của tổ hợp + khu tự vận hành; chủ khu cho thuê sửa món của khu
    mình và món đó luôn `acceptsBonus = false`; người gắn khu chỉ thấy món của khu; mỗi món trả `editable` theo người gọi.
  - `PointWalletService` — lõi ví, chưa có endpoint: `getOrCreate`, `credit`, `debit`.
- Endpoint `/api/partner/points/{program, packages, catalog}`: GET cho COMPLEX, PARTNER, RECEPTION, ACCOUNTANT; ghi chỉ
  COMPLEX, PARTNER (`Endpoints.POINTS_ROUTES`).

**Luật của lõi ví (W2 / W3 gọi vào):**
- Thứ tự mỗi lần ghi: khoá dòng ví → kiểm `idempotencyKey` → trừ lô thưởng quá hạn → áp thao tác + đúng một dòng sổ.
- WHY `refresh` có khoá thay `findByIdForUpdate`: nếu ví đã nằm trong persistence context (vd vừa `getOrCreate` trong cùng
  transaction), truy vấn khoá trả bản cũ trong bộ nhớ và trừ trên số dư cũ. `refresh` luôn đọc lại từ DB.
- Luồng của khách (TOPUP, BONUS_GRANT, REDEEM) cần chương trình đang bật và ví không khoá. REFUND / ADJUST / REDEEM_VOID
  vẫn chạy khi tổ hợp tắt chương trình hoặc ví đang khoá — đó là lúc cần chúng.
- Trần số dư chỉ tính điểm nạp (Q13).
- Ví tạo bằng `INSERT ... ON CONFLICT DO NOTHING`: hai yêu cầu cùng lúc không làm hỏng transaction.
- Chủ ví phải thuộc tổ hợp (phụ huynh: node của phụ huynh → root; giáo viên: `rootTenantId`).

**Ghi chú cho đợt sau:**
- W3 phải tính `allowBonus` lúc trừ = `item.acceptsBonus` **và** người bán không phải khu cho thuê **ngay lúc đó** — khu
  có thể đổi sang cho thuê sau khi món đã tạo.
- W3 job hết hạn điểm thưởng hằng đêm: dùng lại đúng bước "trừ lô quá hạn" của lõi ví (ví không ai chạm thì vẫn được dọn).
- **Thứ tự merge:** ✅ đã xử lý — V20, V21 (churn risk) lên `main` trước, ví thành V22.

**Test (đều xanh 2026-10-03):** `PointWalletServiceIntegrationTest` (9 ca, gồm 8 luồng cùng trừ một ví: đúng 3 lần thành
công, số dư không âm), `PointConfigAccessIT` (4 ca), `PlanFeaturePointsTest`, `AdminPlanLimitControllerStorageTest` (sửa
theo request mới). **Full suite BE trên commit `dd768ae`: 1021 test, 0 lỗi, 1 skip có sẵn (BUILD SUCCESSFUL, 10 phút, 2026-10-03).**
**Full suite sau khi merge `main` (`024c7a9`): 1024 test, 0 lỗi, 1 skip có sẵn (2026-10-03).**

### 7.6 W2 đã làm (2026-10-03)

Branch `claude/wonderful-pasteur-xjwif2` của `moovpark-backend`, tách từ `main` (`ad87e3b`). Migration **V23__points_topups.sql**.

**Luồng:**
- `PointTopupService` implement `TuitionPaymentApplier` + `ManualPaymentApplier` (nguồn `POINT_TOPUP`). Ba kênh cùng
  kết thúc ở một bước: cộng điểm (`idempotencyKey = topup-<id>`) → hoá đơn CONFIRMED (chứng từ thu, `partnerId` = root,
  `invoiceRequested = false`) → lần nạp PAID. Không ghi `revenue_ledger`.
- Webhook: khoá intent → kiểm số tiền → khoá lần nạp. Webhook về 2 lần: lần sau no-op. Lần nạp đã PAID qua đường khác
  mà cổng vẫn thu tiền: không cộng lần hai, log ERROR để tổ hợp hoàn tiền thừa.
- Duyệt ảnh chuyển khoản khi lần nạp đã PAID: applier trả `false` → luồng duyệt bắt nhân viên từ chối ảnh (tiền đó cần
  hoàn), không đánh dấu "đã nhận".

**Quyết định trong lúc làm:**
- **Chặn khách kiểm lúc TẠO lần nạp, không kiểm lúc tiền về.** Chương trình tắt, ví khoá, trần điểm nạp (Q13) chặn ở
  `createAppTopup` / `counterTopup`. Khi tiền đã về, `PointWalletService.creditPaidTopUp` cộng luôn — từ chối lúc đó thì
  webhook lỗi, cổng gửi lại mãi, khách mất tiền mà không có điểm. Ví khoá vẫn nhận điểm nhưng không tiêu được.
- Kiểm tổ hợp có ví điểm **trước** `getOrCreate`: không sinh ví rác cho người bấm thử ở tổ hợp chưa bật.
- Nạp tại quầy: chủ tổ hợp, lễ tân / kế toán **gắn tổ hợp** (persona `ROOT_STAFF`). Chủ khu, lễ tân gắn khu, quét cổng:
  403. URL `/api/partner/points/pos/**` mở cho COMPLEX, PARTNER, RECEPTION, ACCOUNTANT (W3 dùng chung cho trừ điểm);
  service chặn tiếp.
- Cùng `requestKey` ở quầy → trả lần nạp cũ; cùng khoá mà khác người / gói → 400 `POINT_TOPUP_KEY_REUSED`.
- Trang hoá đơn (`PartnerInvoiceController`): thêm loại `POINT_TOPUP` — trước đó hoá đơn không có id nguồn rơi xuống
  `EVENT_REGISTRATION`.
- Thông báo `POINTS_TOPUP_DONE_*` (8 ngôn ngữ) cho phụ huynh / giáo viên sau khi nạp qua cổng hoặc tại quầy. Nạp bằng
  chuyển khoản không báo thêm: luồng duyệt ảnh đã báo "đã xác nhận chuyển khoản".

**Test:** `PointTopupFlowIT` (6 ca, HTTP + JWT thật): webhook 2 lần cộng 1 lần, hoá đơn không lọt vào doanh thu; sai số
tiền không cộng; ví giáo viên; tổ hợp không bật ví → `available=false`; luật quầy (lễ tân / kế toán / chủ tổ hợp được,
gắn khu / quét cổng bị chặn, bấm 2 lần); chuyển khoản chỉ chủ ví; trần chặn lúc tạo nhưng tiền về vẫn cộng.
`PointWalletServiceIntegrationTest` thêm 2 ca (khoá theo ví, trần chỉ chặn TOPUP).

### 7.7 W3 đã làm (2026-10-03)

Tách từ `main` (`1fea12a`). Migration **V24__points_redemption.sql**. Service chính: `PointRedemptionService`.

**Luồng:**
- QR: token ngẫu nhiên 32 byte, DB chỉ giữ SHA-256; sống 90 giây, dùng 1 lần, mang trần điểm. Trần > `no_pin_limit_points`
  (mặc định VN 300 điểm) thì phải đúng PIN (BCrypt). Sai 5 lần → khoá nhập PIN 15 phút. Ghi số lần sai bằng
  `noRollbackFor`: rollback thì bộ đếm không bao giờ tăng.
- Trừ: một transaction — khoá QR → khoá ví (lõi) → trừ → đơn + dòng đơn (chụp tên, giá, thuế suất) → QR đã dùng → sổ doanh
  thu → thông báo. Cùng `Idempotency-Key` ở cùng tổ hợp → trả lại đơn cũ.
- **Một đơn = một người bán (một quầy).** Doanh thu, hoa hồng khu và hoá đơn Q7 đều theo người bán.
- Điểm thưởng: lõi ví nhận `maxBonusPoints` = tổng giá các món nhận thưởng; cờ nhận thưởng tính LẠI lúc bán (món nhận thưởng
  **và** người bán lúc đó không phải khu cho thuê). Đơn trộn món nhận / không nhận vẫn đúng luật 8, 9.
- `money_value` = điểm nạp × mệnh giá → dòng `POINT_REDEMPTION` (người bán = quầy, giữ tiền = tổ hợp, % hoa hồng của khu
  qua `splitNet` có sẵn). Đơn trả toàn bằng điểm thưởng: không ghi doanh thu. Đối soát P3 không sửa công thức.
- Royalty (Q6): `PlatformFeeCalculator` thêm nguồn 3 = dòng `POINT_REDEMPTION` (+ dòng đảo) của `revenue_ledger`.
- Huỷ: chủ tổ hợp / kế toán gắn tổ hợp mọi lúc; chủ khu đơn của khu và lễ tân đơn của chính mình trong 15 phút.
  Sổ điểm `REDEEM_VOID` (thưởng về đúng lô), sổ doanh thu `POINT_REDEMPTION_REVERSAL`.
- Ai trừ ở quầy nào (luật 11): chủ tổ hợp + lễ tân gắn tổ hợp mọi quầy; chủ khu + lễ tân gắn khu quầy khu mình; kế toán,
  quét cổng: 403.
- Job `PointBonusExpiryJob` 00:15 hằng đêm (giờ VN) dọn lô thưởng quá hạn, mỗi ví một transaction.

**Khác plan:** `POINT_REDEMPTION_REVERSAL` **không** nằm trong `RevenueSourceType.isReversal()`. Đối soát loại dòng đảo
khỏi "tiền đang giữ" vì huỷ học phí không làm tiền rời két; với điểm, huỷ đơn là đơn không xảy ra — nếu loại dòng đảo thì
tổ hợp vẫn "nợ" khu cho thuê tiền của đơn đã huỷ.

**Test:** `PointRedemptionFlowIT` (6 ca, HTTP + JWT thật): ví dụ §3.4 từng số (500 + 50 → nước 30, RoboKids 100, bánh 40 →
còn 380; doanh thu 120.000đ, hoa hồng khu 15.000đ; tổng khớp tiền đã thu); QR dùng 1 lần / hết hạn / vượt trần; bấm lại
cùng khoá; phạm vi quầy; huỷ đơn và quyền huỷ; PIN và khoá PIN; job hết hạn + lịch sử + danh mục trên app.
`PointWalletServiceIntegrationTest` thêm ca huỷ đơn trả đúng lô; `PlatformFeeCalculatorTest` thêm ca royalty lúc tiêu.

### 7.8 W4 đã làm (2026-10-03)

**BE (`9c968fd`, không migration)** — `PointAdminService` + `PointAdminController` (`/api/partner/points`):
- `GET /customers?q=`: tìm phụ huynh / giáo viên của tổ hợp (tên, SĐT, email) kèm số dư; chưa nạp thì `walletId` null.
- `GET /wallets/{id}` (100 dòng sổ + 20 đơn), `POST /wallets/{id}/lock|unlock`, `/adjustments` (điểm nạp ±; điểm thưởng +
  chỉ chủ tổ hợp), `/refunds`.
- Hoàn tiền (Q5): một dòng `REFUND` trừ hết điểm nạp + huỷ thưởng, đọc số sau khi khoá ví. **Không** hoá đơn âm: hoá đơn
  nạp là chứng từ thu, không có doanh thu nào để đảo; tổ hợp chi tiền ngoài hệ thống theo số trả về.
- `GET /orders`, `GET /topups`, `GET /reports/summary`, `GET /orders/export` (CSV bảng kê, Q7): mỗi dòng một món, thuế
  suất, phần điểm nạp / thưởng (thưởng chia theo giá các món nhận thưởng, dư dồn món cuối), BOM UTF-8, chặn công thức Excel.
- Ai: quầy tổ hợp (chủ, kế toán, lễ tân gắn tổ hợp) tìm khách + khoá ví; tài chính (chủ, kế toán gắn tổ hợp) lịch sử,
  điều chỉnh, hoàn, báo cáo; chủ khu chỉ đơn + bảng kê của khu. Test `PointAdminFlowIT` (3 ca).

**Web (`moovpark-web` `8cc5e6d`)**:
- `/admin/points` — tab theo vai trò: Tổng quan, Gói nạp, Sản phẩm & dịch vụ, Ví khách, Giao dịch, Cài đặt.
- `/admin/points/pos` — quét / dán QR (máy quét kiểu bàn phím), giỏ món, trừ điểm với một `Idempotency-Key` cho mỗi giỏ,
  huỷ đơn vừa trừ, nạp tại quầy, chốt ca.
- Menu: chủ tổ hợp (nhóm Bán tại tổ hợp), lễ tân, kế toán, khu cho thuê. Chỉ cây COMPLEX theo `rootType` thô (CENTER Hyper
  không có) — cùng luật ở `hasRouteAccess` và pipeline menu; `verify-role-permissions` thêm 7 ca.
- Màn plan-limits của MoovPark admin bật / tắt `allowPoints`. Từ điển 8 ngôn ngữ.
- Đã chạy: `tsc` 0 lỗi, eslint, `verify:dictionaries`, `verify:role-permissions`, `verify:admin-edge-guard`, `next build`.
  **Chưa** bấm thử trên trình duyệt với BE thật.

**Bỏ (chốt 2026-10-03): chế độ "Thu điểm" ở staff web.** Staff web (staff.moovpark.com) trên thực tế chỉ dành cho **quét
cổng** (`GATE_SCANNER` — admin web chặn vai trò này nên họ chỉ vào được staff web). Lễ tân làm việc trên admin web. Q9 đã
chốt quét cổng **không** trừ điểm → staff web không có ai dùng chế độ này. Lễ tân dùng Quầy thu điểm trên admin web; nếu
sau này cần quét bằng camera điện thoại thì thêm vào màn quầy của admin web, không mở staff web cho lễ tân.

**Hoàn tất W4 (2026-10-03, admin web):**
- Bỏ trang chờ `/admin/marketplace` (xoá page + gỡ khỏi `ROOT_ALLOWED_ROUTES`).
- Tab Doanh thu → Tiền tạm giữ: thẻ "Tiền nạp điểm khách chưa tiêu" (§5.1) lấy `outstandingValue` từ Tổng quan Ví điểm;
  chỉ hiện với cây COMPLEX cho chủ tổ hợp / kế toán gốc; lỗi API thì ẩn thẻ, không làm hỏng trang.
- Sửa thiếu sót của W3 phía FE: trang Doanh thu và widget sổ doanh thu chưa nhận nguồn `POINT_REDEMPTION` /
  `POINT_REDEMPTION_REVERSAL` → đã thêm nhãn, màu; khoản hoàn gộp vào dòng "Tiêu điểm" để số ròng đúng.

### 7.9 W5 đã làm (2026-10-05)

**BE (`aec1f7f`, không migration):** `WalletController` (ví cũ `wallets` = tiền của trường). Trước đó phụ huynh đọc được số dư
và giao dịch của trường qua màn ví app, giáo viên và mọi staff gắn node cũng đọc được (`ownsNode`). Giờ GET chỉ cho
CENTER / COMPLEX / PARTNER trong phạm vi; PARENT / TEACHER nhận ví rỗng (không 403, vì app RN đã cài vẫn gọi), staff 403.
Test `SchoolWalletAccessIT`.

**Web (family-web `e103a05`, teacher-web `62ab2ea`):** màn Ví đọc `/api/app/points`:
- Thẻ số dư: tổng điểm, điểm nạp, điểm thưởng, giá trị điểm nạp; nhãn "Đã khoá" khi ví LOCKED (vẫn xem, không tạo QR).
- `available=false` → báo "chưa mở ví điểm", không gọi API khác.
- Nạp: chọn gói → `POST topups` → cổng (`payment-intent`, mở `checkoutUrl`) hoặc chuyển khoản (`ManualTransferSheet`,
  `sourceType=POINT_TOPUP`, chỉ phụ huynh). Lần nạp PENDING hiện thành danh sách, bấm để trả tiếp.
- Trả: nhập trần điểm → PIN nếu vượt `noPinLimitPoints` → QR (chỉ mã token) đếm ngược 90 giây, hết hạn thì tạo mã mới.
- Đặt / đổi PIN, danh mục món theo người bán (đánh dấu món chỉ nhận điểm nạp), lịch sử sổ điểm.
- Lỗi `POINT_*` dịch theo `errorCode`. Chuỗi 8 ngôn ngữ (`points_*`).
- teacher-web: thẻ ví ở Profile đổi sang ví điểm; bỏ nút "Rút tiền" / "Ngân hàng" giả (ví đóng, không rút). Xoá
  `wallet.service.ts` cũ.
- Đã chạy: `tsc`, eslint. **Chưa** bấm thử với BE thật.

**Báo điểm thưởng sắp hết hạn (BE `c05c22e`, migration V27):**
- `GET /api/app/points/bonus-lots`: lô thưởng còn hạn, hết hạn sớm nhất trước. App hiện banner khi có lô hết hạn trong
  7 ngày (family-web `6da71c4`, teacher-web `c9a1d61`).
- `PointBonusExpiryWarningJob` 09:00 hằng ngày (`app.points.bonus-warning-cron`): lô còn điểm hết hạn trong
  `app.points.bonus-warning-days` (7) mà chưa báo → push "Điểm thưởng sắp hết hạn" (8 ngôn ngữ), gộp theo ví.
  Cột `point_bonus_lots.expiry_warned_at`: mỗi lô báo một lần; lỡ một đêm thì báo bù. Đánh dấu cả khi push lỗi (app
  vẫn có banner). Test trong `PointRedemptionFlowIT`.
- Hạn điểm thưởng là cài đặt của từng tổ hợp (`bonus_expiry_days`, ≥ 1). Muốn "gần như không hết hạn" thì đặt số lớn;
  chưa có lựa chọn "không bao giờ" (khuyến mại theo NĐ 81/2018 cần thời hạn — hỏi luật sư cùng §2.4).

**App RN (`moovpark-mobile-rn` `a272ee8`):** `PointsWalletPanel` trong `packages/core/src/points/` dùng chung 2 app
(chủ ví lấy từ token). Family thêm chuyển khoản kèm ảnh và giữ QR thẻ MoovPass; teacher bỏ nút Withdraw giả, thẻ ở
Profile đổi sang điểm. `npm run typecheck` sạch. Cần dev build để thử (QR, mở cổng thanh toán).

**Chưa làm:**
- Bấm thử toàn luồng với BE thật (web + app).
- ✅ (W5b, §7.11) Job đối soát số dư hằng đêm; huỷ lần nạp PENDING; bật / tắt từng kênh nạp; báo khách khi quầy huỷ đơn.
- Gỡ `walletRepo` ví cũ khỏi core RN / family-web khi không app nào gọi nữa; xoá bảng `wallets` ở đợt dọn.

### 7.10 Chuỗi trung tâm Hyper License (2026-10-05)

User chốt: chuỗi trung tâm bán sách, đồng phục, sự kiện, căng tin bằng điểm; điểm nạp ở chi nhánh A tiêu được ở
chi nhánh B; lễ tân chi nhánh thu tiền nạp hộ trụ sở. Q1b (nhượng quyền) quyết: không tham gia ở bản đầu.

**Ánh xạ:** chi nhánh của CENTER dùng đúng trục `OperatedBy` như khu của COMPLEX — `ROOT` = chi nhánh trực thuộc
(≈ khu tự vận hành), `THIRD_PARTY` = nhượng quyền (≈ khu cho thuê). Mọi luật tiền giữ nguyên: ví theo root, tiền nạp về
trụ sở, doanh thu ghi lúc tiêu cho chi nhánh bán, royalty theo gói Hyper.

**BE:**
- `PointsAccessGuard.supportsPoints`: COMPLEX, hoặc CENTER có `PlanType.HYPER_LICENSE`. `requireComplexRoot` đổi tên
  `requirePointsRoot`; `isAvailable` (menu FE) dùng cùng luật.
- `isExcludedSeller`: chi nhánh `THIRD_PARTY` của CENTER — không tạo món (`PointCatalogService`), quầy không trừ
  (`requireSeller` → 400 `POINT_FRANCHISE_NOT_SUPPORTED`), món cũ ẩn khỏi danh mục app.
- `isCenterBranchDesk`: lễ tân / kế toán ở chi nhánh trực thuộc của CENTER được nạp tại quầy và tìm khách. Tổ hợp
  giữ luật cũ (khu không nạp, chỉ két quầy tổ hợp nhận tiền nạp).
- URL / controller: `SecurityConfig` (4 rule `/api/partner/points/**`) và `@PreAuthorize` của 3 controller ví điểm
  thêm role CENTER; guard chặn CENTER gói khác.
- Test `PointCenterChainFlowIT` (2 ca); `PointWalletServiceIntegrationTest` đổi ca "chỉ COMPLEX". 35 test ví điểm xanh.

**Admin web:** `canUsePoints(role, rootType, planName, operatedBy)` — COMPLEX, hoặc chuỗi trung tâm Hyper trừ chi
nhánh nhượng quyền. Menu trụ sở Hyper có Ví điểm + Quầy thu điểm. Quầy: `isBranchDesk` hiện khung "Nạp tại quầy" cho
lễ tân / kế toán chi nhánh trực thuộc. `verify-role-permissions` thêm 3 ca.

**App:** không đổi — `/api/app/points` lấy chủ ví từ token, trung tâm bật chương trình là màn ví hiện.

**Còn để ý:** nhãn trong admin còn chữ "tổ hợp" ở vài chỗ của màn Ví điểm; chốt ca của lễ tân chi nhánh chỉ thấy
đơn / tiền nạp của chính mình (đối chiếu két theo người).

### 7.11 W5b đã làm (2026-10-05)

Migration **V28** (`point_programs`: `topup_gateway_enabled`, `topup_transfer_enabled`, `topup_counter_enabled`,
`refund_enabled`, mặc định `true`).

1. **Huỷ lần nạp PENDING.** App: `POST /api/app/points/topups/{id}/cancel` (chủ ví). Chặn `POINT_TOPUP_PROOF_PENDING`
   khi đã gửi ảnh chuyển khoản chờ duyệt. `PointTopupCleanupJob` 00:30 hằng đêm huỷ lần nạp treo quá
   `app.points.pending-topup-days` (7) — bỏ qua lần còn ảnh chờ duyệt hoặc còn link cổng chưa hết hạn. **Tiền về sau
   khi huỷ vẫn cộng** (webhook / duyệt ảnh đưa lần nạp CANCELLED về PAID, log WARN): khách không phải đòi hoàn. Không
   làm nút huỷ ở admin — lần nạp treo là của khách, job tự dọn.
2. **Báo khách khi quầy huỷ đơn:** push "Đơn điểm đã huỷ — hoàn N điểm, số dư Y" (8 ngôn ngữ).
3. **Đối soát số dư hằng đêm:** `PointBalanceReconciliationJob` 01:00 — ví có số dư khác tổng sổ điểm (nạp / thưởng)
   hoặc khác tổng điểm còn lại của các lô → log ERROR danh sách ví. Không tự sửa.
4. **Công tắc kênh nạp + hoàn tiền** (admin → Ví điểm → Cài đặt): tắt cổng → `payment-intent` 400
   `POINT_CHANNEL_DISABLED`; tắt chuyển khoản → không nhận ảnh mới; tắt quầy → nạp tại quầy 400 (khung nạp ẩn); tắt hoàn
   → 400 `POINT_REFUND_DISABLED` (nút ẩn). App không còn kênh nào (cổng tắt, và chuyển khoản tắt hoặc là giáo viên) →
   không tạo lần nạp, app báo "chỉ nạp tại quầy". `WalletView` thêm `topupGatewayEnabled`, `topupTransferEnabled`.
   Lưu cài đặt không gửi công tắc (FE cũ) thì giữ nguyên giá trị.

Test: `PointTopupFlowIT` (huỷ + job, công tắc), `PointRedemptionFlowIT` (push huỷ đơn, đối soát).
FE: family-web, teacher-web, mobile-rn (nút huỷ, ẩn kênh), moovpark-web (4 công tắc).

### 7.12 W6 đợt 1: thẻ MoovPass và điểm (2026-10-05)

User chọn đợt này: **con tiêu bằng thẻ MoovPass** + **trả buổi MoovPass bằng điểm**. Các việc W6 khác (đặt món trong
app, khách vãng lai, điểm phúc lợi GV, chiến dịch thưởng, bán gói trên website) để sau — đã bỏ 2026-10-06, trừ chiến dịch thưởng (xong ở §7.14). Migration **V29**.

**1. Con tiêu bằng thẻ MoovPass (Q10).** QR in trên thẻ = mã thẻ (`keyCode`, QR tĩnh).
- Bảng `point_card_settings` (mỗi thẻ một dòng: ví phụ huynh, `enabled`, `daily_limit_points`). **Mặc định tắt**;
  phụ huynh bật từng thẻ trong app (family: Ví → "Thẻ của bé"). Hạn mức ≤ trần không-PIN của chương trình (không có PIN
  để hỏi). App: `GET /api/app/points/cards`, `PUT /api/app/points/cards/{keyId}`.
- Quầy: ô "Quét hoặc dán mã QR" nhận cả mã thẻ. `resolve` / `charge` thử QR động trước, không có thì tìm thẻ cùng cây:
  thẻ chưa bật / đã thu hồi → `POINT_CARD_NOT_ENABLED`; vượt hạn mức còn lại hôm nay → `POINT_CARD_LIMIT`. Xem trước hiện
  tên bé, trần = hạn mức còn lại. Đơn ghi `point_orders.moov_pass_key_id`; khoá `point_card_settings` FOR UPDATE (thẻ →
  ví) để hai quầy không cùng vượt hạn mức. "Hôm nay" theo giờ tổ hợp (`app.points.zone`). Phụ huynh nhận push như trả QR.
- Mọi luật ví giữ nguyên (thưởng trước, khu cho thuê chỉ điểm nạp, ví khoá thì không trừ).

**2. Trả yêu cầu nạp buổi MoovPass bằng điểm.** Yêu cầu ĐÃ DUYỆT có thêm nút "Trả bằng N điểm" cạnh cổng và chuyển
khoản (family-web + app RN, màn thẻ MoovPass). `GET .../moovpass-topups/{id}/quote`, `POST .../moovpass-topups/{id}/pay`.
- **Chỉ điểm nạp** (điểm thưởng không có tiền đứng sau). Số điểm = giá ÷ mệnh giá, làm tròn lên.
- Doanh thu ghi **một lần** như nạp buổi thường: `MOOVPASS_TOPUP` + chứng từ `payment_method = POINTS` (enum mới), giữ
  tiền = root. Không ghi thêm `POINT_REDEMPTION`.
- Vẫn tạo đơn điểm (`moov_pass_topup_request_id`, UNIQUE) để có trong sổ, lịch sử, bảng kê; quầy **không huỷ** được
  (`POINT_ORDER_NOT_VOIDABLE`) vì buổi đã cộng vào thẻ.

**Vé cổng / vé ngày bằng điểm:** không cần code — tổ hợp tạo món "Vé ngày" trong danh mục, quầy trừ như món thường rồi
phát vé như cũ.

Test `PointMoovPassFlowIT` (2 ca). FE: admin web (quầy hiện tên bé + hạn mức còn lại; nhãn phương thức "Điểm"),
family-web, mobile-rn (core `CardsSheet`, nút trả bằng điểm).

### 7.13 W6: thưởng học tập (2026-10-05)

Trước đây điểm thưởng chỉ đến từ gói nạp và chủ tặng tay. Giờ trung tâm / tổ hợp tự đặt **luật thưởng học tập**; job
cộng điểm THƯỞNG vào ví phụ huynh khi bé đạt. Migration **V30**. Admin: Ví điểm → tab **"Thưởng học tập"** (chủ sửa, kế
toán gắn root xem). API `/api/partner/points/rewards` (+ `/settings`, `/rules`, `/rules/{id}`).

**Luật đợt này (user: "cái nào hợp lý ngoài đời thì làm"):**
- **Đi học đủ tháng** (`ATTENDANCE_FULL_MONTH`): trong tháng ≥ `min_sessions` (mặc định 4) buổi PRESENT / LATE và
  **không có** ABSENT (vắng không phép) hay LEAVE_REQUESTED (đơn chưa duyệt). LEAVE_APPROVED (nghỉ có phép) không mất
  thưởng; đi muộn vẫn tính có mặt. Xét THÁNG TRƯỚC, job chạy ngày 1–5 (giáo viên kịp sửa điểm danh muộn); kỳ `yyyy-MM`.
- **Nộp bài đúng hạn** (`HOMEWORK_ON_TIME`): bài có `due_at`, `submitted_at ≤ due_at`, `is_late = false`; xét bài nộp
  trong 7 ngày qua (bù đêm job không chạy); kỳ `sub-<id>` — mỗi bài thưởng một lần.
- Luật có phạm vi: cả cây hoặc một chi nhánh / khu. Bé học ở nút do công ty khác vận hành (khu cho thuê, chi nhánh
  nhượng quyền) **không** được thưởng — nơi đó không nhận điểm thưởng.

**Chặn chi phí:** điểm thưởng là quà (bé tiêu ở căng tin thì trung tâm chịu giá vốn), nên có **ngân sách tháng** của cả
cây (`reward_monthly_budget_points`) và **trần mỗi bé mỗi tháng** (`reward_student_monthly_cap`), để trống = không giới
hạn. Hết ngân sách / chạm trần thì ngừng phát (không âm thầm vượt). Tháng tính theo giờ tổ hợp.

**Chạy:** `PointRewardJob` 02:00 hằng ngày. Mỗi lần thưởng: dòng `point_reward_grants` (UNIQUE luật + bé + kỳ — chạy lại
không cộng trùng) → `BONUS_GRANT` vào ví phụ huynh của bé (`students.parent_id`), hạn theo `bonus_expiry_days`, ghi chú
"Thưởng học tập: <bé> <lý do>" → push "Bé được thưởng điểm" (8 ngôn ngữ). App hiện ghi chú dưới dòng điểm thưởng.
Ví khoá / chương trình tắt → không thưởng (luồng khách của lõi ví chặn).

**Thêm (không migration):** nút **"Xét thưởng ngay"** ở tab (chủ; `POST /api/partner/points/rewards/run?month=yyyy-MM`,
chỉ tháng đã kết thúc, nộp bài xét 31 ngày qua, chống trùng như job); app phụ huynh hiện mục **"Cách nhận điểm
thưởng"** (`GET /api/app/points/reward-rules`). Quầy thu điểm: **in biên nhận** nạp tại quầy (cửa sổ in của trình duyệt;
ghi rõ "không phải hoá đơn GTGT").

**Bỏ (2026-10-06):** ngân sách theo chi nhánh. Luật theo báo cáo học tập: xong ở §7.15. (Giáo viên thưởng tay và luật theo điểm bài: xong ở
§7.14.) Test `PointRewardFlowIT`.

### 7.14 W6: giáo viên thưởng tay, chiến dịch nạp, thưởng theo điểm bài (2026-10-05)

Migration **V33**. BE `ccaf3e5`, admin web `df8f8463`, family-web `7a103ed`, teacher-web `60a5975`, mobile-rn `b5c0720`.
Lên prod 2026-10-05 (BE tới `b880b77`). Test `PointRewardsW6bFlowIT` (3 luồng) và `GradePercentTest`.

**1. Giáo viên thưởng tay.** Chủ đặt ở tab "Thưởng học tập": **hạn mức mỗi giáo viên mỗi tháng** (để trống = tắt) và
**tối đa mỗi lần**. Giáo viên mở **"Thưởng điểm"** (menu bên và trang cá nhân, web + app RN): thấy còn bao nhiêu điểm
tháng này, danh sách bé mình dạy (bé ghi danh ở lớp giáo viên chủ nhiệm hoặc có lịch dạy; bỏ nút khu cho thuê), chọn bé,
nhập điểm và **lý do bắt buộc**. API `GET/POST /api/app/points/teacher-rewards`. BE kiểm: tối đa mỗi lần → hạn mức tháng
của giáo viên → giáo viên có dạy bé (403 nếu không) → ngân sách tháng và trần mỗi bé của §7.13 (thưởng tay vẫn tính vào
hai giới hạn này). Ghi `point_reward_grants` với `granted_by_teacher_id` (không có `rule_id`), ví phụ huynh nhận
`BONUS_GRANT` có hạn, push "<bé> được giáo viên <tên> thưởng N điểm: <lý do>". Admin thấy tên giáo viên ở bảng thưởng gần đây.
Mã lỗi: `POINT_TEACHER_REWARD_OFF`, `POINT_TEACHER_REWARD_MAX`, `POINT_TEACHER_ALLOWANCE`, `POINT_REWARD_BUDGET`,
`POINT_REWARD_STUDENT_CAP`.

**2. Chiến dịch thưởng khi nạp.** Ví điểm → Gói nạp → **"Chiến dịch thưởng khi nạp"** (chủ sửa, kế toán xem). Mỗi chiến
dịch: tặng thêm **% điểm nạp** hoặc **số điểm cố định**, **luôn có ngày bắt đầu / kết thúc** (khuyến mại phải có thời
hạn), tuỳ chọn **chỉ lần nạp đầu** của ví. Nhiều chiến dịch cùng chạy: khách được **cái có lợi nhất**, không cộng dồn.
Điểm tặng thêm là điểm THƯỞNG (có hạn, không quy ra tiền), giá gói không đổi. Lúc tạo lần nạp, BE chốt chiến dịch vào
`point_topups.campaign_id` / `campaign_bonus_points` — đổi hay tắt chiến dịch sau đó không ảnh hưởng lần nạp đang chờ.
App hiện dòng "<tên chiến dịch>: tặng thêm N điểm thưởng" dưới gói. Giờ nhập theo giờ tổ hợp (`app.points.zone`).
API `/api/partner/points/campaigns` (GET, POST, PUT `/{id}`).

**3. Thưởng theo điểm bài** (`HOMEWORK_SCORE`). Luật mới ở tab "Thưởng học tập", ngưỡng `min_score_percent` (mặc định
80%). Job xét bài đã chấm trong cửa sổ như luật nộp đúng hạn, kỳ `score-<id>` (mỗi bài thưởng một lần). Điểm chấm là
chuỗi tự do nên quy về %: điểm chữ lấy cận dưới (A+ 97, A 93, B- 80 …), số ≤ 10 nhân 10, số ≤ 100 giữ nguyên, `x/y`,
`85%`. Không đọc được (VD "Giỏi") thì bỏ qua, không thưởng. App phụ huynh hiện "Mỗi bài được từ N% điểm trở lên".

### 7.15 Việc nhỏ cuối: dọn ví cũ, nhãn, thưởng theo báo cáo, đóng ví (2026-10-06)

Không migration. BE `f1f09cc`, admin web `5543d69c`, family-web `d0379a9`, mobile-rn `9bdd06b` — commit trên máy, chưa push.

**1. Dọn ví cũ (FE).** Gỡ `walletRepo` và type `Wallet` / `WalletTransaction` (`WalletDto`, `WalletTransactionDto`) khỏi
core RN (family + teacher; xoá `teacher/repos/wallet.ts`) và family-web — không màn nào còn gọi. Teacher-web, admin web
không có. **Giữ ở BE:** `WalletController` `/api/partners/{id}/wallet`, `WalletServiceImpl`, bảng `wallets` — app RN bản cũ
trên store vẫn gọi; xoá khi bản build mới đã phổ biến.

**2. Nhãn "tổ hợp".** Từ điển admin của màn Ví điểm và menu đã trung tính từ §7.10 (menu CENTER dùng nhãn chuỗi). Còn
câu lỗi tiếng Anh của BE (admin hiện thẳng `message`) ghi "complex": đổi thành "the owner", "head office", "this
business", "The points program is turned off" ở `PointAdminService`, `PointsAccessGuard`, `PointWalletService`,
`PointTopupService`, `PointRedemptionService`, `PointCatalogService`, `PointOwnerResolver`.

**3. Thưởng theo báo cáo học tập** (`REPORT_SCORE`). Luật mới ở tab "Thưởng học tập", dùng lại cột `min_score_percent`
(mặc định 80%). Job xét báo cáo **DUYỆT** (`reports.status = APPROVED`, `approved_at` trong cửa sổ như luật nộp bài — 7 ngày,
"Xét thưởng ngay" 31 ngày). Điểm chung = trung bình (giá trị / thang) mọi tiêu chí chấm được của mẫu báo cáo
(`utils/ReportScore`, cùng cách tính điểm section của nháp AI): STARS / SCALE_1_5 thang 5, CHECK thang 1 (ô không tick =
0), TEXT không tính, STARS / SCALE chưa chấm bỏ qua. Báo cáo không có mẫu (legacy) → bỏ qua. Nút của báo cáo = khu / chi
nhánh của lớp, không có lớp thì root; nút do công ty khác vận hành bị bỏ như luật khác. Kỳ `report-<id>`: sửa báo cáo (về
PENDING) rồi duyệt lại không thưởng lần hai. Push "Báo cáo học tập của <bé> đạt N% — được thưởng …" (8 ngôn ngữ). App
phụ huynh (family-web, RN) hiện "Mỗi báo cáo học tập đạt từ N% trở lên".

**4. Đóng ví điểm + hoàn hàng loạt** (`PointCloseOutService`). Dùng khi root (tổ hợp / trụ sở chuỗi) ngừng hẳn ví điểm
hoặc đóng cửa. Khu / chi nhánh đóng cửa **không** cần: điểm thuộc ví của root, khách tiêu ở nơi khác — chỉ ngừng bán món.
- `GET /api/partner/points/close-out` (chủ): ví còn điểm, điểm nạp phải hoàn + số tiền, điểm thưởng sẽ huỷ, lần nạp chờ,
  và những gì đang chặn.
- `POST /api/partner/points/close-out` `{reason}` (chủ). Chặn: chương trình còn bật (`POINT_CLOSEOUT_PROGRAM_ON` — tắt ở
  Cài đặt trước), còn ảnh chuyển khoản nạp chờ duyệt (`POINT_CLOSEOUT_PROOFS_PENDING`), còn link cổng nạp chưa hết hạn
  (`POINT_CLOSEOUT_CHECKOUT_OPEN`). WHY: khách đã / đang trả tiền; huỷ lần nạp rồi tiền mới về thì không cộng được (chương
  trình tắt) và không nằm trong bảng kê. Rồi: huỷ mọi lần nạp PENDING, hoàn từng ví bằng `refundAll` (dòng sổ `REFUND`,
  ghi chú "Đóng ví điểm: <lý do>") — mỗi ví một transaction, bấm lại an toàn (ví đã về 0 bỏ qua). Không phụ thuộc công
  tắc "Cho hoàn tiền".
- `GET /api/partner/points/refunds/export?from&to` (chủ, kế toán): bảng kê hoàn tiền CSV — mọi dòng `REFUND` trong kỳ (cả
  hoàn lẻ): thời điểm, ví, loại chủ ví, tên, SĐT, điểm nạp, số tiền, đơn vị tiền, điểm thưởng huỷ, ghi chú. Kế toán chi
  tiền cho khách ngoài hệ thống theo bảng này.
- Admin web: Cài đặt → khu "Đóng ví điểm" (chỉ chủ; số liệu, lý do chặn, hộp xác nhận nhập lý do); Giao dịch → nút
  "Xuất bảng kê hoàn tiền" (tài chính).

Test: `PointCloseOutFlowIT` (đóng ví; luật báo cáo), `ReportScoreTest`.

### 7.16 Xoá ví cũ ở BE, dịch tự động tên của ví điểm (2026-10-06)

User chốt làm luôn, không chờ app RN bản mới phổ biến. Migration **V36**, **V37**.

**1. Xoá ví cũ.** Gỡ `WalletController` (`/api/partners/{id}/wallet` + `/deposits`, `/withdrawals`, `/transfers`,
`/transactions`, `/statistics`), `WalletService(Impl)`, `Wallet`, `WalletTransaction`, hai repository, `WalletRequests`,
`WalletResponses`, `KidsmoovRequests.WalletTransferRequest` (không ai dùng), các dòng trong `Endpoints`, test
`SchoolWalletAccessIT`. **V36** `DROP TABLE wallet_transactions, wallets` — chỉ `wallet_transactions` trỏ khoá ngoại vào
`wallets`. Không client nào còn gọi (admin web, staff web, center web, family-web, teacher-web, RN đã soát).
- ⚠️ **Không hoàn tác được:** deploy V36 là mất hẳn dữ liệu hai bảng. Cần giữ thì `pg_dump -t wallets -t
  wallet_transactions` trước khi Approve deploy.
- ⚠️ App RN bản cũ trên store (`versionCode` ≤ 3) gọi `GET /api/partners/{id}/wallet` sẽ nhận 404 thay vì ví rỗng — màn
  có số dư ví cũ có thể báo lỗi tới khi khách cập nhật app.

**2. Dịch tự động tên** (`PointNameTranslations`). **V37** thêm `unit_name_i18n` (chương trình) và `name_i18n` (gói nạp,
món, chiến dịch nạp). Lưu ở admin → bắn `TranslatableContentSavedEvent` (`point_program` / `point_topup_package` /
`point_catalog_item` / `point_topup_campaign`, partner = root) → `TranslationListener` dịch theo ngôn ngữ của root, ghi
cột, tạo hàng ở trang Duyệt bản dịch; "Dịch bổ sung" quét cả 4 loại (`DatabaseTenantTranslationCatalog`). App gửi
`?lang=` ở `GET /api/app/points/wallet`, `/packages`, `/catalog` (family-web, teacher-web lấy `<html lang>`, RN lấy
`i18n.language`); thiếu bản dịch hoặc không gửi `lang` → tên gốc. Admin web, quầy, bảng kê, tên chụp trong đơn giữ tên gốc.

Test: `PointNameI18nFlowIT`; `DatabaseTenantTranslationCatalogTest` thêm mock 4 repository.

### 7.17 Doanh thu và hoá đơn lúc nạp, không hoàn tiền, điểm phúc lợi giáo viên (2026-10-08)

User chốt 2026-10-08: (1) nạp điểm là **bán** — doanh thu và hoá đơn VAT tính lúc nạp, không phải lúc tiêu; (2) khách
**không được hoàn tiền** nạp; (3) thêm **điểm phúc lợi giáo viên** hằng tháng. Migration **V41**. Thay thế §2.6, §3.3
luật 3 + 5, §4.3 "Hoàn tiền", Q4–Q7 ở các chỗ mâu thuẫn.

**1. Sổ doanh thu.** 5 loại dòng mới (`RevenueSourceType`):
- `POINT_TOPUP` — lần nạp PAID: root bán, gross = tiền của lần nạp (`PointTopupService.settle`).
- `POINT_TOPUP_VOID` — huỷ lần nạp nhầm, đảo dòng trên.
- `POINT_REFUND` — đóng ví hoàn tiền, dòng âm ở root (điểm nạp × mệnh giá), cùng transaction với dòng sổ `REFUND`.
- `POINT_SPEND_OFFSET` (+ `_REVERSAL`) — **dòng bù âm ở root** cho mỗi khoản bán trả bằng điểm. Dòng của người bán
  (`POINT_REDEMPTION`, hoặc `MOOVPASS_TOPUP` trả bằng điểm) vẫn ghi như cũ — để đối soát với khu cho thuê (tổ hợp trả
  khu gross − hoa hồng) và thống kê theo người bán. Dòng bù trừ đúng gross đó ở root, nên tổng doanh thu của cây = tiền
  đã thu lúc nạp, không đếm hai lần. `ref` = id dòng bán. Huỷ đơn đảo cả hai dòng.
- Ví dụ §3.4 theo mô hình mới: nạp 500.000 → +500.000 (`POINT_TOPUP`); RoboKids 100.000 → dòng khu +100.000 (khu 85.000,
  hoa hồng 15.000) và dòng bù −100.000 ở root; bánh 20.000 → +20.000 / −20.000. Tổng cây 500.000; root giữ
  500.000 − 85.000 phải trả RoboKids qua đối soát.
- Không có cột / bộ lọc nào phải sửa: dòng bù `zone_id` NULL nên không vào custody / đối soát khu; các tổng theo
  `complex_id` tự đúng.

**2. Hoá đơn và phí nền tảng.** Hoá đơn nạp (`invoices.point_topup_id`) giờ tính doanh thu: `InvoiceRepository
.findConfirmedInRange` bỏ lọc `point_topup_id`, thay bằng lọc `payment_method = POINTS` (chứng từ trả buổi MoovPass
bằng điểm — tiền đó đã tính ở hoá đơn nạp). `PlatformFeeCalculator`: royalty tính lúc nạp qua nguồn 1 (hoá đơn); nguồn 3
đổi từ "tiêu điểm" sang trừ dòng `POINT_REFUND`. Hoá đơn VAT: kế toán xuất ngoài hệ thống theo **bảng kê lần nạp**
(`GET /api/partner/points/topups/export`, admin: Giao dịch → Lần nạp → Xuất bảng kê lần nạp) và **tự chọn thuế suất**
(user chốt — không cấu hình thuế suất trong hệ thống). Bảng kê đơn tiêu điểm còn lại để đối soát khu.
> **W10 (2026-10-14, §7.19):** sếp chốt giữ thuế + doanh thu lúc nạp (tài liệu "POS & Ví điểm MoovOS"). Không làm
> chế độ "thuế lúc tiêu". Kế toán vẫn chọn thuế suất từ bảng kê lần nạp; có thể nhập một thuế suất mặc định tuỳ chọn để
> in trên biên nhận nạp.

**3. Không hoàn tiền.** Bỏ `POST /wallets/{id}/refunds`, `PointAdminService.refund`, công tắc `refund_enabled` (V41 DROP
cột). Còn hai đường:
- **Huỷ lần nạp nhầm** (`POST /api/partner/points/topups/{id}/void`, chủ / kế toán, bắt buộc lý do — route nằm trong
  `POINTS_WALLET_ROUTES` để kế toán POST được): trừ lại điểm nạp của lần nạp + phần còn lại của lô thưởng sinh từ lần nạp
  đó (dòng sổ `TOPUP_VOID`); khách đã tiêu bớt điểm nạp thì từ chối `POINT_TOPUP_SPENT`; hoá đơn → REJECTED; doanh thu
  `POINT_TOPUP_VOID`; lần nạp → `VOIDED` (`voided_at`, `voided_by_user_id`, `void_reason`). Tổ hợp trả lại tiền thu nhầm
  ngoài hệ thống. Webhook / duyệt ảnh về muộn cho lần nạp VOIDED thì không cộng lại.
- **Đóng ví** (§7.15) giữ nguyên, thêm dòng doanh thu `POINT_REFUND` mỗi ví.
- App phụ huynh / giáo viên (web + RN) hiện câu "Điểm đã nạp không hoàn lại thành tiền và không chuyển cho người khác"
  ở bước chọn cách thanh toán.

**4. Điểm phúc lợi giáo viên** (`PointStaffAllowanceService`). Chủ đặt `point_programs.staff_allowance_points` (Cài đặt
→ Điểm phúc lợi giáo viên; gửi 0 = tắt, không gửi = giữ). Job `0 30 2 1 * *` (giờ tổ hợp) cộng cho mọi giáo viên
`is_active` có tài khoản thuộc root (`teachers.root_tenant_id`) dòng sổ `STAFF_GRANT` — **điểm thưởng**: có hạn
(`bonus_expiry_days`), không quy ra tiền, khu cho thuê không nhận (luật 8). Khoá chống trùng `staff-<yyyyMM>` theo ví,
mỗi giáo viên một transaction (ví khoá thì bỏ qua người đó). Chủ bấm "Phát ngay tháng này" (`POST
/staff-allowance/run`) khi vừa bật hoặc có giáo viên mới. Push "Điểm phúc lợi tháng". **Không** ghi doanh thu (không
có tiền vào).
- **Thuế** (cần kế toán xác nhận): phúc lợi bằng hiện vật là thu nhập chịu thuế TNCN của giáo viên; món giáo viên dùng
  có thể phải tính VAT theo giá tương đương (TT 219 Điều 7 khoản 3), không phải khuyến mại. Bảng kê tháng
  `GET /staff-allowance/export?month=yyyy-MM` (chủ / kế toán), cột `value` = điểm × mệnh giá.
- Khác "giáo viên thưởng tay" (§7.14): đó là hạn mức để giáo viên thưởng cho BÉ (điểm vào ví phụ huynh).

**5. Dữ liệu cũ.** Lần nạp trước V41 không có dòng `POINT_TOPUP`, còn đơn tiêu sau V41 vẫn ghi dòng bù → điểm nạp cũ
tiêu sau ngày đổi sẽ làm doanh thu cây âm một khoản nhỏ. Prod chưa mở cho khách thật (chỉ dữ liệu thử), nên không
backfill; nếu có dữ liệu thật thì chèn `POINT_TOPUP` cho lần nạp PAID cũ trước khi deploy.

Code: BE `RevenueLedgerServiceImpl`, `PointTopupService` (`settle`, `voidPaid`), `PointWalletService.voidTopup`,
`PointAdminService` (`voidTopup`, `exportTopupsCsv`), `PointCloseOutService`, `PointMoovPassPayService`,
`PlatformFeeCalculator`, `InvoiceRepository`, `PointStaffAllowanceService`; admin web (trang Doanh thu gộp dòng điểm
bằng `foldPointSources`, tab Giao dịch / Ví khách / Cài đặt); family-web, teacher-web, mobile-rn (nhãn sổ `TOPUP_VOID`,
`STAFF_GRANT`, câu không hoàn tiền). Test: `PointAdminFlowIT` (huỷ nạp, `POINT_TOPUP_SPENT`, phúc lợi),
`PointTopupFlowIT`, `PointRedemptionFlowIT` (dòng bù, tổng cây = tiền nạp), `PointMoovPassFlowIT`, `PointCloseOutFlowIT`.

### 7.18 Vai trò Thu ngân và màn quầy kiểu POS (2026-10-09)

Chủ tổ hợp muốn một tài khoản chỉ để đứng quầy: đăng nhập vào là thấy ngay các món và trừ điểm của khách, không thấy
gì khác. Q9 ("lễ tân làm quầy") vẫn đúng cho lễ tân; **thêm** vai trò `CASHIER` cho người chỉ đứng quầy.

**Quyền (user chốt 2026-10-09):**
- Được: quét QR khách, chọn món, trừ điểm, **huỷ đơn do chính mình tạo trong 15 phút** (cùng luật lễ tân, `SELF_VOID_WINDOW`),
  xem chốt ca của mình, đọc chương trình điểm + danh mục món.
- Không: **nạp điểm** (tiền nạp về két quầy tổ hợp, lễ tân / kế toán giữ), tra cứu hay khoá ví khách, xem gói nạp, đơn của
  người khác, báo cáo, sửa món hay giá.
- Phạm vi quầy như lễ tân: gắn tổ hợp thì mọi quầy trong tổ hợp, gắn khu thì chỉ quầy của khu. Chỉ chủ tổ hợp tạo được
  thu ngân (không nằm trong `StaffRole.HR_ASSIGNABLE`).

**BE** (migration **V42** sửa CHECK `ck_user_roles_roles` + `ck_staffs_role`; enum `StaffRole` / `UserRole`; `StaffServiceImpl`
và `JobApplicationServiceImpl` ánh xạ role): `SecurityConfig` mở `POINTS_POS_ROUTES` cho `CASHIER` và thêm
`Endpoints.POINTS_CASHIER_READ_ROUTES` (GET `/program`, `/catalog`). `PointCounterController`: cả controller mở cho `CASHIER`,
riêng `POST /topups` bị `@PreAuthorize` loại thu ngân ra (service cũng chặn qua `COUNTER_ROLES`). `PointConfigController`:
chỉ `getProgram` và `listCatalog` mở. `PointRedemptionService.requireSeller` / `assertMayVoid` coi `CASHIER` như lễ tân.
`PartnerController.listZones` mở cho `CASHIER` để chọn quầy. Test: `PointRedemptionFlowIT.cashierRules`.

**Web** (moovpark-web): `UserRole.CASHIER`; `ROLE_DEFAULT_ROUTE` = `/admin/points/pos`; allow-list chỉ `/admin/points/pos` +
đổi mật khẩu (hub `/admin/points` bị chặn). `(dashboard)/layout.tsx` đọc cookie ở server và dùng `CashierShell` (thanh trên
gọn + toàn màn hình) cho thu ngân — không sidebar, bộ chọn khu, banner gói, chuông; các thứ đó gọi API mà BE không mở cho vai
trò này. Màn quầy: lưới món có ảnh, ô tìm, lọc theo nhóm, giá quy ra tiền, thẻ hiện số lượng đã chọn; khách + đơn + chốt ca
ở cột phải. Thu ngân không thấy panel nạp tại quầy và không thấy dòng tiền nạp trong chốt ca. Từ điển 8 ngôn ngữ:
`staff.roles.CASHIER`, `roles.CASHIER`, `points.pos.searchItems`, `points.pos.allCategories`. Script `verify-role-permissions`
và `verify-admin-edge-guard` có ca thu ngân.

**Ca và báo cáo bán hàng (2026-10-09, cùng §7.18):** chưa có khái niệm "mở / đóng ca" — một ca = một ngày làm việc của một
nhân viên. BE: `ShiftSummaryView` thêm `firstOrderAt`, `lastOrderAt`, `items` (món đã bán); `GET /pos/shift-history?days=`
(lịch sử ca của chính mình, tối đa 90 ngày); `GET /reports/sales?from&to&sellerNodeId` (`PointAdminService.salesReport`:
theo ngày, theo món, theo nhân viên; chủ + kế toán mọi quầy, chủ khu chỉ khu mình, lễ tân + thu ngân 403). Đơn đã huỷ không
vào doanh số, chỉ đếm ở cột Huỷ của nhân viên tạo đơn. Web: quầy có hai tab Bán hàng / Ca làm việc (`shifts-panel.tsx`: chi
tiết một ngày + lịch sử 30 ngày); hub Ví điểm có tab Bán hàng (`sales-tab.tsx`) cho chủ, kế toán, chủ khu. Test:
`PointRedemptionFlowIT.shiftHistoryAndSalesReport`.

**Chi tiết một nhân viên (cùng ngày):** `GET /reports/staff/{userId}?from&to&sellerNodeId` (`PointAdminService.staffReport`: theo
ngày, theo món, tối đa 300 đơn mới nhất kể cả đơn huỷ + lý do; cùng phạm vi với báo cáo bán hàng, chủ khu chỉ thấy đơn ở khu
mình, nhân viên không có đơn trong tổ hợp trả rỗng và không có tên). `OrderView.staffName` + `GET /orders?staffUserId=` để lọc.
Web: bấm tên nhân viên ở bảng "Theo nhân viên" mở `staff-detail.tsx`; tab Giao dịch có cột Nhân viên và bấm tên để lọc.

**Chưa làm / ngoài phạm vi:** xuất CSV báo cáo bán hàng, giá vốn / lãi gộp, kho xuất nhập tồn (chờ user xác nhận
nhu cầu, cần plan riêng), thu tiền mặt / thẻ trực tiếp ở quầy không qua ví (user chốt: chỉ trừ điểm từ ví khách).

### 7.19 POS, kho, biên nhận, hai loại điểm (W10, plan 2026-10-14)

Plan đầy đủ: **`docs/WALLET_RECEIPTS_VAT_PLAN.md`**. Nguồn: tài liệu của sếp `d:\moovpark\Tài liệu kỹ thuật bổ sung_Moov
Wallet..pdf` (POS & Ví điểm MoovOS, Global Edition). Tóm tắt điều sếp chốt:

**Tiến độ 2026-10-15:** đợt A đã sửa đủ 16 lỗi backend. Đợt B dùng V78, đã tách `PAID` / `REWARD`. Backend đợt C
dùng V79, đã thêm biên nhận `S/T/G`, VAT nạp, seller profile, PDF/API, hoá đơn công ty và bảng kê. Đợt D (V80), E (V81: POS, máy in, yêu cầu huỷ, mất mạng) và F (app khách) xong; còn đợt G (offline có lưu tạm) chưa làm.

- **Thuế + doanh thu 100% lúc nạp** trên tiền thực thu; tiêu điểm ở quầy không phát sinh VAT mới. Không làm chế độ
  "thuế lúc tiêu".
- **Đối soát gian hàng thuê:** tiền nạp vào tài khoản tổ hợp; cuối kỳ trả đối tác = điểm nạp đã thu × mệnh giá − % hoa
  hồng / thuê.
- **Điểm nạp** không hết hạn, dùng mọi F&B / lưu niệm / dịch vụ / vé. **Điểm thưởng** hạn 90 ngày, không đổi tiền,
  **chỉ đổi quà ở Quầy Đổi Quà**; POS F&B chỉ hiện và chỉ trừ điểm nạp. **Quà đổi bằng điểm thưởng không xuất hoá
  đơn** (sếp chốt 2026-10-14), chỉ in phiếu đổi quà `G26-…` + bảng kê quà nội bộ.
- **Kho:** món có barcode / SKU, số lượng, ngưỡng sắp hết; bán tự trừ kho, huỷ hoàn kho; hết hàng thì món mờ.
- **POS mới:** top bar (quầy, mạng, chốt ca), quét barcode, topping / size / ghi chú bếp, âm báo, tự xoá giỏ, < 3 giây
  / đơn; huỷ quá 15 phút cần quản lý / kế toán xác nhận.
- **Biên nhận in ở quầy** (80/58mm qua trình duyệt) có số `S26-…` / `T26-…`, in lại "BẢN SAO"; hồ sơ bên bán trong
  `FinanceSettings.sellerProfile`; khách xin hoá đơn công ty cho lần nạp → hàng chờ kế toán.
- Tiền nạp ở chi nhánh trung tâm vẫn ghi trụ sở giữ (tài liệu: tiền vào 100% tài khoản tổ hợp / trung tâm).
- **Chốt thêm 2026-10-14:** mất mạng thì không trừ điểm; Quầy Đổi Quà chỉ nhận điểm thưởng; phúc lợi giáo viên vẫn là
  điểm thưởng (chỉ đổi quà); huỷ quá 15 phút = thu ngân gửi yêu cầu, quản lý / kế toán duyệt; topping không trừ kho;
  biên nhận nạp in tiền thuế (kế toán nhập thuế suất); HĐĐT vẫn xuất ở phần mềm khác, chưa kết nối.
  In thêm phiếu bếp; nhập điểm tay chỉ chủ / chủ khu / kế toán / lễ tân (thu ngân không); thẻ MoovPass của bé đổi quà
  được; bỏ màn trừ điểm ở staff-web (dùng POS admin trên điện thoại).

---

## 8. Lộ trình

| Đợt | Việc | Repo | Migration |
|---|---|---|---|
| **W0** | ✅ Chốt §6 (2026-10-03). Còn: kế toán xác nhận Q7, công văn hỏi Cục Thuế, luật sư xem §2.4 | — | — |
| **W1** | Bảng, chương trình điểm, gói nạp, danh mục, dịch vụ ví (cộng / trừ / sổ), cờ gói, test đồng thời — **xong 2026-10-03, xem §7.5** | BE | V22 |
| **W2** | Nạp: app (cổng), chuyển khoản (ảnh), tại quầy; hoá đơn; Collection Hub; thông báo — **code xong 2026-10-03, §7.6** | BE | V23: `point_topups`, `invoices.point_topup_id` |
| **W3** | Trả: pay token, trừ / huỷ tại quầy, sổ doanh thu, đối soát, royalty theo Q6, job hết hạn điểm thưởng — **code xong 2026-10-03, §7.7** | BE | V24 |
| **W4** | Admin web: menu, hub Ví điểm, Quầy thu điểm (cả trong menu lễ tân), sửa nhẹ màn tài chính, i18n 8 ngôn ngữ — **code xong 2026-10-03, §7.8**. ~~Staff web: chế độ "Thu điểm"~~ — bỏ, xem §7.8 | BE, moovpark-web | — |
| **W5** | App: màn ví mới (số dư, nạp, QR trả, lịch sử, danh mục, PIN) cho phụ huynh và giáo viên; gỡ đọc ví cũ; báo điểm thưởng sắp hết hạn — **code xong 2026-10-05, §7.9** | BE, family-web, teacher-web, mobile-rn (family + teacher) | V27 |
| **W5b** | Huỷ lần nạp chờ, báo huỷ đơn, đối soát số dư, công tắc kênh nạp + hoàn tiền — **xong 2026-10-05, §7.11** | BE, admin web, family-web, teacher-web, mobile-rn | V28 |
| **W6** | Q10 thẻ MoovPass trả điểm + trả buổi MoovPass bằng điểm (§7.12); thưởng học tập (§7.13); giáo viên thưởng tay, chiến dịch nạp, thưởng theo điểm bài (§7.14) — **xong 2026-10-05**. ❌ Bỏ 2026-10-06: Q8 điểm phúc lợi GV, Q11 khách vãng lai, Q12 đặt món trong app, bán gói nạp trên website, ngân sách theo chi nhánh | BE, admin web, family-web, teacher-web, mobile-rn | V29, V30, V33 |
| ~~W7~~ | ❌ Bỏ 2026-10-05 — kế toán xuất hoá đơn thủ công ở phần mềm riêng từ bảng kê CSV | — | — |

Sau W4 có thể demo nội bộ: nạp tại quầy + trừ tại quầy, chưa cần app.

---

## 9. Rủi ro và cách chặn

| Rủi ro | Cách chặn |
|---|---|
| Trừ trùng khi mạng chậm | `Idempotency-Key` cho mỗi lần bấm |
| Hai quầy trừ cùng lúc | Khoá dòng ví trong transaction; CHECK số dư ≥ 0 |
| QR bị chụp lại | QR động 90 giây, dùng 1 lần, có trần điểm |
| Nhân viên gian lận (huỷ đơn sau khi đã giao hàng) | Chỉ huỷ đơn của mình, trong 15 phút; báo cáo chốt ca theo từng nhân viên |
| Tiền nạp lệch | Dùng lại bước kiểm số tiền + idempotent của pipeline cổng thanh toán sẵn có |
| Bị coi là ví điện tử không phép | Ví đóng (luật 1–3); luật sư xem trước khi mở cho khách thật |
| Tổ hợp hoặc khu đóng cửa khi khách còn điểm | Báo cáo điểm đang lưu hành; root đóng cửa: "Đóng ví điểm" hoàn hàng loạt + bảng kê hoàn tiền (§7.15); khu / chi nhánh đóng cửa: chỉ ngừng bán món, điểm vẫn tiêu ở nơi khác |
| Đổi mệnh giá làm lệch giá trị điểm | Khoá mệnh giá (luật 7) |

---

## 10. Ảnh hưởng theo app

| App | Đợt | Việc |
|---|---|---|
| admin.moovpark.com (`moovpark-web`) | W4 | Menu, Ví điểm, Quầy thu điểm, màn tài chính; MoovPark admin bật cờ gói |
| staff.moovpark.com (`moovpark-staff-web`) | — | Không đổi. App chỉ dành cho quét cổng; quét cổng không trừ điểm (Q9) — xem §7.8 |
| family.moovpark.com + app RN phụ huynh | W5 | Màn ví mới thay màn trang trí |
| teacher.moovpark.com + app RN giáo viên | W5 | Màn ví mới |
| Website tenant | — | Không đổi (bán gói nạp online đã bỏ 2026-10-06) |
| center.moovpark.com | — | Không |
| moovpark-ai-service | — | Không |
| App Flutter cũ (`moovpark-mobile`) | — | Không sửa; xem lưu ý ở §7.1 |

---

## Nguồn

Khu vui chơi:
- https://www.roller.software/features/cashless-wallets
- https://mysupport.roller.software/16259326980751-get-started-with-cashless-cards
- https://www.roller.software/products/rfid
- https://parafait.com/industry/family-entertainment-center-software.html
- https://www.semnox.com/solution/debit-cards.html

Khu ẩm thực:
- https://www.chefdesk.in/food-court-billing-software
- https://foodcourtbilling.com/blog/Cashless-Dining-Prepaid-Cards-at-Food-Courts.html

Kế toán, royalty:
- https://stephsbooks.com/blog/franchise-royalty-accounting
- https://www.pacificabs.com/knowledge-center/blog/franchise-accounting-101-take-control-of-financial-complexity/

Pháp lý Việt Nam:
- https://english.luatvietnam.vn/tai-chinh/decree-52-2024-nd-cp-on-non-cash-payment-336447-d1.html (NĐ 52/2024, Điều 3, Điều 6, Điều 8)
- https://thuvienphapluat.vn/van-ban/Tien-te-Ngan-hang/Nghi-dinh-52-2024-ND-CP-thanh-toan-khong-dung-tien-mat-427855.aspx
- https://vneconomy.vn/to-chuc-cung-ung-vi-dien-tu-phai-co-von-toi-thieu-50-ty-dong.htm
- https://lsvn.vn/thoi-diem-lap-hoa-don-theo-nghi-dinh-1232020nd-cp-va-thong-tu-782021tt-btc1659153297-a121910.html (NĐ 123/2020, Điều 9)

Hoá đơn voucher, hoá đơn máy tính tiền (Q7, §2.5–2.6):
- https://easyinvoice.vn/ban-phieu-qua-tang-voucher-co-xuat-hoa-don-khong/
- https://hethongphapluat.com/cong-van-54963-cthn-ttht-nam-2023-quy-dinh-ve-hoa-don-khi-ban-voucher-phieu-qua-tang-qua-san-thuong-mai-dien-tu-do-cuc-thue-thanh-pho-ha-noi-ban-hanh.html
- https://vbpl.ts24.com.vn/support/solutions/articles/16000100217-c%C3%B4ng-v%C4%83n-73223-ct-ttht-h%C3%B3a-%C4%91%C6%A1n-ch%E1%BB%A9ng-t%E1%BB%AB-khi-s%E1%BB%AD-d%E1%BB%A5ng-voucher-phi%E1%BA%BFu-qu%C3%A0-t%E1%BA%B7ng
- https://baochinhphu.vn/nhung-noi-dung-moi-cua-nghi-dinh-so-70-2025-nd-cp-ve-hoa-don-chung-tu-102250903091616929.htm (NĐ 70/2025)
