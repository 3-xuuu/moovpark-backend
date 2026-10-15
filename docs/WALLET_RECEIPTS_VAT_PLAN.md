# W10 — Ví điểm: POS, kho, biên nhận, thuế, hai loại điểm

**Liên kết:** bảng TIẾN ĐỘ (hàng W10) và §7.19 trong `docs/WALLET_POINTS_PLAN.md`; §2.5 ở đó đã cập nhật luật mới.
**Trạng thái (2026-10-15):** mọi câu hỏi đã chốt (mục 4). **Đợt A–F đã code xong**;
migration **V79** thêm số biên nhận `S/T/G`, snapshot VAT, hồ sơ bên bán, receipt JSON/PDF, yêu cầu hoá đơn công ty và
bảng kê mở rộng. Admin web đã hiển thị số biên nhận; Đợt D (V80): kho + mã vạch + size/topping xong. Đợt E (V81): POS mới, in 80/58mm, phiếu bếp, yêu cầu huỷ, mất mạng, hub kế toán xong (BE test + thử trình duyệt thật). Đợt F: biên nhận / PDF / hoá đơn công ty / lý do khoá / danh sách quà trên 3 app khách xong. Còn lại: Đợt G (offline có lưu tạm — chưa làm, cần plan riêng) và thử thiết bị thật.

**Lịch sử cập nhật (2026-10-14):**
1. Soát code ví, tra luật, user chốt: in biên nhận (không tích hợp HĐĐT), máy in qua trình duyệt, làm thêm sửa lỗi /
   biên nhận trong app / hoá đơn công ty / in lại.
2. Tài liệu của sếp: thuế + doanh thu 100% lúc nạp (bỏ công tắc thuế lúc tiêu), điểm thưởng chỉ đổi quà, thêm kho,
   màn POS mới, huỷ quá 15 phút cần quản lý, offline-first.
3. Sếp chốt thêm: quà đổi bằng điểm thưởng **không xuất hoá đơn** vì không phải mua bán; chỉ in phiếu đổi quà `G…`.
4. Chốt 7 câu còn mở (mục 4): mất mạng thì không trừ điểm; Quầy Đổi Quà chỉ nhận điểm thưởng; phúc lợi giáo viên giữ là
   điểm thưởng; huỷ quá 15 phút = thu ngân gửi yêu cầu, quản lý duyệt; topping không trừ kho; biên nhận nạp **in tiền
   thuế**; HĐĐT vẫn xuất ở phần mềm khác, chưa kết nối.
5. Soát lại plan, chốt thêm 4 câu (mục 4.9–4.12): in phiếu bếp; nhập điểm tay chỉ quản lý dùng; thẻ MoovPass của bé đổi
   quà được; bỏ màn trừ điểm ở staff-web.
6. Chuẩn bị làm: ghi 3 mặc định (mục 4.13); phiên khác đã dùng tới V63 nên migration của W10 lấy số kế tiếp lúc tạo;
   thêm thứ tự làm đợt A (mục 5.1).

## 1. Nguồn và bối cảnh

- **Câu hỏi của user (2026-10-14):** thu ngân in hoá đơn khi khách trả bằng điểm được không, nạp điểm in được không,
  thuế sản phẩm tính thế nào khi khách mua điểm, soát toàn bộ ví để nâng cấp.
- **Tài liệu của sếp (2026-10-14):** `d:\moovpark\Tài liệu kỹ thuật bổ sung_Moov Wallet..pdf` — "Tài liệu yêu cầu kỹ
  thuật & thiết kế phần mềm — POS & Ví điểm MoovOS (Global Edition)". 5 phần: kiến trúc 2 loại điểm, thuế và đối soát,
  giao diện POS, quản lý kho, tính năng toàn cầu. **Tài liệu này thắng** mọi chỗ khác trong plan cũ.
- **Hiện trạng (soát code 2026-10-14):**
  - Sau "Trừ điểm", quầy chỉ hiện `#id · số điểm`, không in, không in lại.
  - Nạp tại quầy có "Biên nhận nạp điểm" dựng ở trình duyệt (popup, giờ máy, không khổ 80/58mm, không lưu).
  - Điểm thưởng đang tiêu được ở mọi món có `acceptsBonus` (trừ khu cho thuê).
  - Chưa có kho, mã vạch / SKU, topping / size, ghi chú món.
  - Chưa có số biên nhận, MST bên bán, hàng chờ hoá đơn công ty cho lần nạp.
  - Huỷ đơn: lễ tân / thu ngân trong 15 phút (`SELF_VOID_WINDOW`), chủ / kế toán / chủ khu bất kỳ lúc nào — **khớp**.
  - Hạn điểm thưởng mặc định 90 ngày (`PointProgramService.DEFAULT_BONUS_EXPIRY_DAYS`) — **khớp**.
  - Mệnh giá điểm theo quốc gia (`faceValue` + tiền tệ theo nước của root) — **khớp**.

## 2. Sếp đã chốt

| Chủ đề | Quyết định | So với hiện tại |
|---|---|---|
| Doanh thu + VAT | Ghi **100% lúc NẠP**. Hoá đơn VAT cho lần nạp theo tiền thực thu. Kế toán tự chọn thuế suất từ bảng kê lần nạp | Giữ mô hình W8. **Bỏ** chế độ "thuế lúc tiêu" |
| Tiêu điểm ở quầy | Không phát sinh VAT mới; chỉ ghi giao dịch trừ điểm + bảng kê đối soát | Giữ |
| Đối soát gian hàng thuê | Tiền nạp 100% vào tài khoản tổ hợp. Cuối kỳ: Tiền trả đối tác = Tổng điểm nạp đã thu × Mệnh giá − % phí hoa hồng / thuê | Khớp đối soát khu hiện có; kiểm lại CSV |
| **Điểm nạp** | Mua bằng tiền, 1:1 theo tiền tệ, **không hết hạn**, dùng ở mọi F&B (tự vận hành + thuê), lưu niệm, dịch vụ, vé | Giữ |
| **Điểm thưởng** | Khuyến mại / thưởng học tập, hạn mặc định 90 ngày, không quy đổi tiền, **CHỈ đổi quà tại Quầy Đổi Quà**, **không mua F&B / Retail** | **Đổi lớn** |
| POS F&B / Retail | **Chỉ hiện số dư điểm nạp**, ẩn hẳn điểm thưởng; giỏ ghi "100% Điểm Nạp" | Đổi |
| Kho | Món có Barcode / SKU, số lượng nhập, ngưỡng sắp hết. Bán tự trừ kho realtime, hết thì mờ / khoá. Huỷ đơn hoàn điểm + hoàn kho | **Mới** (§7.18 từng chờ sếp xác nhận — nay đã xác nhận) |
| Giao diện POS | Top bar (quầy, trạng thái mạng, xem nhanh chốt ca), lọc nhóm, lưới món ảnh, quét barcode, popup topping / size / ghi chú bếp, giỏ, nút quét QR / thẻ, âm báo, tự xoá giỏ. POS cảm ứng, tablet, điện thoại. < 3 giây / đơn | Một phần đã có (§7.18) |
| Quà đổi bằng điểm thưởng | **Không xuất hoá đơn** (sếp chốt 2026-10-14) vì **không phải mua bán** — khách không trả tiền, điểm thưởng không có giá trị tiền. Quầy chỉ in phiếu đổi quà | Mới |
| Huỷ đơn > 15 phút | Bắt buộc xác nhận của Quản lý / Kế toán → **thu ngân gửi yêu cầu huỷ, quản lý / kế toán duyệt** | Mới (hiện quản lý tự huỷ trong hub) |
| Ngôn ngữ POS + hoá đơn | Theo tài khoản nhân viên hoặc quốc gia tổ hợp | Admin web đã đa ngôn ngữ; biên nhận cần theo |
| Offline | Tài liệu muốn lưu tạm rồi đồng bộ; **chốt làm an toàn trước: mất mạng thì không trừ điểm**, POS báo rõ, giữ giỏ | Mới (mục 4.1) |

Sáu câu đã trình sếp:
1. Chế độ thuế → **lúc nạp**. Không làm công tắc A/B.
2. Doanh thu dashboard → **lúc nạp**.
3. Điểm thưởng → chỉ đổi quà ở Quầy Đổi Quà. **Quà đổi bằng điểm thưởng không xuất hoá đơn** vì không phải mua bán
   (sếp chốt sau, 2026-10-14).
4. HĐĐT từ máy tính tiền (NĐ 254/2026) → tài liệu không nhắc, chờ kế toán.
5. Tiền nạp ở chi nhánh trung tâm → "chảy 100% vào tài khoản tổ hợp / trung tâm" → **giữ `custodian = root`**, bỏ bug 16.
6. Phạm vi → theo tài liệu: biên nhận + hai loại điểm + kho + POS mới (+ offline nếu chốt).

## 3. Trả lời ngắn cho user

- **In khi trả bằng điểm:** sẽ có. Trừ điểm xong máy in phiếu `S26-000123`: món, tuỳ chọn, ghi chú, điểm nạp đã trừ,
  số dư còn lại, dòng "Đã xuất hoá đơn GTGT lúc nạp". In lại được, ghi "BẢN SAO".
- **In khi nạp:** biên nhận `T26-000045` lấy dữ liệu máy chủ, khổ 80/58mm, in lại được. Khách cần hoá đơn công ty thì
  nhập thông tin, vào hàng chờ kế toán.
- **Thuế:** tính **một lần lúc nạp** trên tiền thực thu. Mua đồ bằng điểm không tính thuế lại. Thuế suất của món chỉ
  dùng cho đối soát gian hàng thuê.
- **Luật:** NĐ 254/2026/NĐ-CP (hiệu lực 01/07/2026) thay NĐ 123/2020 và NĐ 70/2025; GTGT 8% đến 31/12/2026
  (NQ 204/2025/QH15, NĐ 174/2025). Dịch vụ thu tiền trước thì lập hoá đơn lúc thu tiền — khớp mô hình sếp chọn.

## 4. Đã chốt thêm (2026-10-14)

1. **Offline:** mất mạng thì **không trừ điểm**. POS hiện "Mất mạng — chưa trừ được điểm", khoá nút trừ, giữ giỏ, tự bật
   lại khi có mạng. Không lưu giao dịch tạm. Lý do: offline thì máy chủ không kiểm được số dư và mã QR 90 giây, khách có
   thể tiêu một số điểm ở 2 quầy hoặc tiêu quá số dư. Offline có giới hạn (QR ký số, hạn mức offline) để sau, cần plan
   riêng nếu sếp muốn.
2. **Quầy Đổi Quà chỉ nhận điểm thưởng.** Quà định giá bằng điểm thưởng; không bù bằng điểm nạp.
3. **Điểm phúc lợi giáo viên (`STAFF_GRANT`) và điểm giáo viên thưởng học sinh giữ là điểm thưởng** → chỉ đổi quà, không
   mua F&B. App giáo viên ghi rõ điều này.
4. **Huỷ đơn quá 15 phút: thu ngân gửi yêu cầu, quản lý / kế toán duyệt** (chi tiết ở đợt E).
5. **Topping / size chỉ cộng điểm, không trừ kho riêng.** Kho chỉ tính món chính.
6. **Biên nhận nạp in tiền thuế.** Kế toán nhập thuế suất tiền nạp trong Cài đặt (ví dụ 8%); biên nhận in tiền hàng
   trước thuế, thuế suất, tiền thuế, tổng. Chưa nhập thuế suất thì Cài đặt và màn nạp tại quầy hiện cảnh báo, biên nhận
   không in dòng thuế.
7. **HĐĐT:** kế toán vẫn xuất ở phần mềm khác, **chưa kết nối** phần mềm thuế. Hệ thống chỉ đưa bảng kê + hàng chờ hoá
   đơn công ty + ô đánh dấu "đã xuất" kèm số hoá đơn. Có số biên nhận và dữ liệu thuế sẵn để sau này kết nối.
8. **Lưu ý cho kế toán (không đổi quyết định của sếp):** theo hướng dẫn thuế cũ (TT 219/2013), hàng khuyến mại / biếu
   tặng vẫn phải lập hoá đơn (khuyến mại đúng thủ tục thì giá tính thuế = 0; biếu tặng, phúc lợi nhân viên tính theo giá
   tương đương). Hệ thống làm theo sếp: không hoá đơn cho quà, nhưng giữ bảng kê quà đã đổi (theo ngày, theo nguồn điểm
   thưởng) để kế toán tự lập hoá đơn tổng hợp nếu cần, và để quản lý kho / chi phí quà. Kế toán cũng tự kiểm nghĩa vụ
   HĐĐT từ máy tính tiền theo NĐ 254/2026.
9. **Phiếu bếp:** trừ điểm xong máy in thêm phiếu bếp (số đơn, giờ, quầy, món, size / topping, ghi chú; không có giá,
   không có tên khách). Bật / tắt theo từng máy quầy. Không làm màn hình bếp (KDS).
10. **Nhập số điểm tay** (không chọn món): giữ, nhưng **chỉ chủ, chủ khu, kế toán, lễ tân** dùng; **thu ngân không được**.
    Bắt buộc ghi lý do; chỉ trừ điểm nạp; không trừ kho; biên nhận ghi "Khoản khác: <lý do>".
11. **Thẻ MoovPass của bé đổi quà được** ở Quầy Đổi Quà (trừ điểm thưởng), vẫn áp hạn mức ngày phụ huynh cài (tính
    chung số điểm mọi loại trong ngày). Ở quầy F&B thẻ chỉ trừ điểm nạp.
12. **Bỏ màn trừ điểm ở staff-web** (`staff-web/src/components/scanner/PointsCharge.tsx`). Ai trừ điểm thì dùng POS admin
    (`/admin/points/pos`), giao diện co giãn cho điện thoại. Endpoint BE giữ nguyên (POS admin dùng chung).
13. **Mặc định mình tự chọn (không đổi logic tiền; báo nếu sai):**
    - Quầy Đổi Quà do chủ tổ hợp tạo (ở tổ hợp hoặc khu tự vận hành); khu cho thuê không tạo quà.
    - Không ghi giá vốn cho món và quà; kho chỉ đếm số lượng.
    - Điểm thưởng khách đang có chuyển sang chỉ đổi quà ngay khi lên bản mới (prod chưa có khách thật, không cần chuyển
      tiếp).

## 5. Quy ước làm

- Làm thẳng trên `main`, commit local, không push. Push BE `main` là deploy prod.
- Chỉ commit file của mình (`git commit --only <files>`); các repo có file chưa commit của phiên khác.
- `BE/` = `moovpark-backend/src/main/java/com/moovpark/moovparkbackend/`, `WEB/` = `moovpark-web/src/`.
- Migration: phiên khác đã dùng tới **V63** (2026-10-14). Mỗi đợt B–E một migration, **lấy số kế tiếp lúc tạo file**
  (kiểm `db/migration` cả file chưa commit của phiên khác). Trùng số thì backend không khởi động.
- Giờ tenant: `BE/services/TenantClock.java` (`zoneOf`, `today`, `toLocal`).
- **Thứ tự khoá trong transaction:** token / card setting → ví → món có quản kho (id tăng dần) → bộ đếm số biên nhận.

### 5.1 Chuẩn bị và thứ tự làm đợt A

- Đợt A không có migration, chỉ sửa BE + test. Dòng `~số` trong bảng là ước lượng lúc soát; đọc lại code trước khi sửa
  (các file ví không đổi từ `2009188`, trừ `PointTopupService.creditFromWithdrawal` ở `a06fcca`).
- Thứ tự (mỗi nhóm một commit, test xanh mới sang nhóm sau):
  1. Tiền và chống trùng: lỗi 1, 3, 4, 5, 6, 8, 15.
  2. Giờ tenant: lỗi 2.
  3. Khoá và job: lỗi 7, 9, 13.
  4. Dữ liệu và báo khách: lỗi 10, 11, 12, 14, 16.
- Test: mở rộng `PointRedemptionFlowIT`, `PointTopupFlowIT`, `PointAdminFlowIT`, `PointRewardFlowIT` (tên thật kiểm lúc
  làm). Chạy cô lập vì phiên khác hay chạy suite cùng lúc: init script đặt `layout.buildDirectory` ra scratchpad,
  `--project-cache-dir <scratch>/pcache --offline` (JDK 21 ở `C:\Program Files\Java\jdk-21`). Không chạy
  `./gradlew --stop`.
- Commit: chỉ file của mình (`git commit --only`), không push. Cập nhật hàng W10 + §7.19 sau mỗi đợt.
- Sau đợt A: đợt B (đổi luật điểm thưởng) trước đợt C–E, vì biên nhận, kho và POS đều dựa trên loại điểm.

## 6. Các đợt

### ✅ Đợt A — Sửa lỗi ví (xong 2026-10-14)

Đã sửa đủ 16 mục, không có migration. Job cảnh báo hết hạn dùng PostgreSQL advisory lock tương đương scheduler lock vì
repo chưa có ShedLock/provider; không cần thêm bảng khoá trong đợt A. Xác minh: `compileTestJava` xanh, 5 class trọng yếu
xanh, và `./gradlew test --tests "*Point*"` xanh (build/cache cô lập).

| # | Chỗ sửa | Cách sửa |
|---|---|---|
| 1 | `PointRedemptionService.charge` ~276/287 | Khoá token (card setting) TRƯỚC rồi tra replay idempotency; bấm trùng trả cùng đơn (sếp yêu cầu chống trừ trùng) |
| 2 | `shiftSummary` / `shiftHistory` ~394/432, mốc ngày `PointAdminController` / `PointAdminService`, CSV | Dùng `TenantClock` (hiện "ngày" = 07:00–07:00 giờ VN) |
| 3 | `PointTopupService.voidPaid` ~584 | Chặn huỷ lần nạp `CREDIT` (`POINT_TOPUP_NOT_VOIDABLE`) |
| 4 | `PointAdminService.adjust` ~189 | Chỉ chủ cộng điểm nạp dương; kế toán chỉ cộng điểm thưởng / trừ điểm; bắt buộc lý do, có trần |
| 5 | `counterTopup` | Tôn trọng `FinanceSettings.effectiveConfirmRoles()` với ACCOUNTANT |
| 6 | Request-key nạp quầy, dedupe payment-intent | Bắt `DataIntegrityViolationException` rồi trả kết quả cũ |
| 7 | `PointBonusExpiryWarningJob` | Thêm `@SchedulerLock` |
| 8 | `PointWalletService` ~294-300 vs ~346-351 | Huỷ đơn không trả điểm thưởng về lô có lần nạp đã VOIDED |
| 9 | `PointRewardService` ~276, ~352 | Khoá ví / chương trình trước khi kiểm trần thưởng / ngân sách |
| 10 | `PointMoovPassPayService` ~117 | Không dùng userId phụ huynh làm `staffUserId` |
| 11 | `PointProgramService` ~124/131 | Không gửi = giữ nguyên; xoá trần bằng cờ rõ ràng |
| 12 | DTO request | `@Max` cho customPoints, maxPoints, điểm điều chỉnh; `Math.multiplyExact` |
| 13 | `PointCardService` resolve | Kiểm ví LOCKED; gom `usedToday` (bỏ N+1) |
| 14 | `NotificationServiceImpl` ~818-871 | Báo khách khi huỷ nạp, điều chỉnh, khoá / mở ví, hoàn khi đóng ví |
| 15 | `PointTopupRepository.paidTotals` ~49 | Loại `CREDIT` |
| 16 | `Invoice.java` ~46-50, comment `vatRate` `PointCatalogItem` | Viết lại comment |

Lưu lý do khoá ví cần cột mới, đi cùng đợt C.

### ✅ Đợt B — Hai loại điểm tách hẳn (xong 2026-10-15, migration V78)

Đã làm BE + admin web + family-web + teacher-web + mobile RN: `PAID` / `REWARD` tách hẳn; giỏ trộn bị chặn;
quà chỉ trừ điểm thưởng, không doanh thu; món bán và MoovPass chỉ trừ điểm nạp; thẻ MoovPass của bé đổi quà được và
dùng chung hạn mức ngày; nhập điểm tay chỉ vai trò đã chốt; CSV quà truy ngược nguồn từng lô thưởng; catalog và ví
khách ghi rõ loại điểm bằng chữ, không chỉ bằng màu. Test BE có ca giỏ trộn, không fallback, nguồn `TOPUP_BONUS`, thẻ
bé đổi quà và hạn mức chung. Số phiếu `G…` và bản in làm ở Đợt C cùng hạ tầng số biên nhận.

- Món F&B, lưu niệm, dịch vụ, vé: **chỉ trừ điểm nạp**. Món Quầy Đổi Quà: **chỉ trừ điểm thưởng** (không bù điểm nạp).
  Không trộn trong một đơn.
- `point_catalog_items.point_type varchar(10) NOT NULL DEFAULT 'PAID' CHECK IN ('PAID','REWARD')`; khu thuê luôn `PAID`.
  `accepts_bonus` thôi dùng (bỏ field entity, giữ cột COMMENT "deprecated"). Backfill mọi món → `PAID`.
- `point_order_items.point_type_snapshot`, `point_orders.point_type`.
- `PointRedemptionService.charge`: giỏ trộn → 400 `POINT_MIXED_CART`; đơn PAID trừ điểm nạp; đơn REWARD trừ điểm thưởng
  theo lô sắp hết hạn trước; thiếu → 409 kèm số dư đúng loại. `PointWalletService.redeem` nhận loại điểm cần trừ.
- Đơn REWARD: `moneyValue = 0`, không doanh thu, không đối soát khu. **Không xuất hoá đơn** (sếp chốt): không tạo
  `Invoice`, không vào hàng chờ hoá đơn công ty.
- Phiếu đổi quà in ở quầy (dãy số riêng `G26-000123`), ghi "Quà khuyến mại — không thu tiền", số điểm thưởng đã trừ,
  số dư điểm thưởng còn lại.
- Bảng kê quà đã đổi (nội bộ, không phải hoá đơn): ngày, số phiếu, quà, số lượng, nhân viên, nguồn điểm thưởng (tặng
  kèm nạp, chiến dịch, thưởng học tập, giáo viên thưởng, phúc lợi giáo viên — lấy từ lô điểm thưởng đã trừ).
- Huỷ đơn trả đúng loại điểm (điểm thưởng về lô cũ, giữ hạn — logic có sẵn).
- `PointMoovPassPayService` (trả buổi MoovPass bằng điểm): chỉ điểm nạp. Thẻ MoovPass của bé: quầy F&B trừ điểm nạp,
  Quầy Đổi Quà trừ điểm thưởng; hạn mức ngày tính chung (chốt 4.11).
- Nhập số điểm tay (`customPoints`, chốt 4.10): chỉ chủ, chủ khu, kế toán, lễ tân; `CASHIER` → 403; bắt buộc `note`
  (lý do); chỉ điểm nạp; không trộn với món quà.
- `resolve` trả cả hai số dư; POS hiện đúng loại theo giỏ.
- Web POS: ẩn ô nhập điểm tay với thu ngân.
- Web: danh mục chọn "Món bán (điểm nạp)" / "Quà đổi (điểm thưởng)". App: hai số dư tách rõ, ghi chú điểm thưởng chỉ đổi
  quà + hạn, danh sách quà. App giáo viên: điểm phúc lợi / điểm thưởng chỉ đổi quà.
- Test: giỏ trộn bị chặn; F&B không đụng điểm thưởng; quà không đụng điểm nạp; huỷ trả đúng loại; khu thuê không tạo quà.

### ✅ Đợt C — Biên nhận, số biên nhận, hồ sơ bên bán, hoá đơn công ty, bảng kê (V79)

Code xong 2026-10-15: bộ đếm atomic theo tenant/năm, backfill, `receipt_no`, snapshot gói/cách trả/VAT, audit khoá ví,
seller profile, receipt cho quầy và app, PDF 80mm, tìm theo số, yêu cầu hoá đơn công ty, số HĐĐT và CSV mở rộng.

- **Số biên nhận:** `point_receipt_counters(root_partner_id, series 'S'|'T'|'G', year, next_value, PK(root, series, year))`;
  `S26-000123` đơn bán, `G26-000123` phiếu đổi quà, `T26-000045` lần nạp; năm theo giờ tenant. Cấp bằng
  `INSERT … ON CONFLICT DO UPDATE … RETURNING` trong transaction bên gọi, là khoá cuối. Lần nạp chỉ có số khi PAID; `CREDIT` không số. Backfill bằng `row_number()`.
- **Cột:** `point_orders.receipt_no`; `point_topups`: `receipt_no`, `package_name_snapshot`, `payment_method`
  (CASH / BANK_TRANSFER / GATEWAY / CREDIT), `vat_rate_snapshot`; `point_programs.topup_vat_rate` (kế toán nhập; NULL =
  chưa cấu hình → cảnh báo, không in thuế);
  `point_wallets`: `lock_reason`, `locked_at`, `locked_by_user_id`; `invoices`: `vat_rate`, `vat_amount`,
  `invoice_requested_at`, `einvoice_number`, `einvoice_issued_at`. `settle()` ghi `vat_rate` + `vat_amount` vào `Invoice`
  của lần nạp từ `topup_vat_rate`. `point_orders.einvoice_status`: bỏ field, giữ cột.
- **Hồ sơ bên bán:** `SellerProfile(legalName, taxCode, address, phone, email, receiptFooter)` trong JSON `FinanceSettings`
  (sửa 2 chỗ khởi tạo `FinanceSettingsServiceImpl` ~44, ~65); `GET/PUT /api/partner/finance-settings/seller-profile`
  (chủ + kế toán); MST `^[0-9]{10}(-[0-9]{3})?$` khi VN; trống thì lấy root Partner (như `PayrollServiceImpl` ~1789).
- **`PointReceiptService` + `ReceiptView`:** kind (SPEND / GIFT / TOPUP), receiptNo, status, huỷ, `copy`; giờ tenant;
  seller; quầy (+ "Đối tác"); nhân viên; khách (che bớt); currency, faceValue, unitName; lines (tên, tuỳ chọn, ghi chú,
  SL, điểm, tiền); tổng; `balanceAfter` đúng loại điểm (từ dòng sổ `refId`); gói + cách trả; dòng thuế nếu có
  `vat_rate_snapshot` (tiền đã gồm thuế: `vat = round(gross × r / (100 + r))`, in tiền hàng, thuế suất, tiền thuế, tổng); note `VAT_AT_TOPUP` / `PROMOTION_GIFT` / `VAT_ON_TOPUP` /
  `MONEY_RECEIPT`; `companyInvoice` (chỉ lần nạp; phiếu đổi quà không có). Biên nhận quầy theo ngôn ngữ nhân viên; PDF app theo ngôn ngữ khách.
- **Endpoint nhân viên** (`PointCounterController`): `GET /pos/orders/{id}/receipt?copy=`, `/pos/topups/{id}/receipt?copy=`,
  `/pos/receipts/search`. Phạm vi `PointsAccessGuard.assertMayViewReceipt`: thu ngân đơn mình trong 90 ngày; lễ tân quầy
  trong phạm vi + lần nạp mình làm; chủ, kế toán tất cả; chủ khu khu mình. `OrderView` / `TopupView` chỉ thêm `receiptNo`
  (giữ tương thích `staff-web/src/components/scanner/PointsCharge.tsx`).
- **Endpoint app** (`AppPointsController`): `/orders/{id}/receipt`, `/topups/{id}/receipt` + `.pdf`; `GET /topups?status=`;
  `LedgerEntryView.refId`. PDF: `PointReceiptPdfService` trên `PdfRenderSupport.toPdf`, `80mm auto`, `'DejaVu Sans'`, `esc()`.
- **Hoá đơn công ty:** app + nhân viên `POST …/topups/{id}/company-invoice`, form nạp quầy có trường tuỳ chọn; lần nạp PAID,
  chưa ISSUED; mẫu `SubscriptionServiceImpl` ~1077-1097; hàng chờ `PartnerInvoiceController` (`PATCH /{id}/einvoice` thêm
  `number`).
- **Bảng kê:** lần nạp thêm receipt_no, payment_method, package_name, vat_rate, vat_amount, net, hoá đơn công ty, channel;
  mặc định loại `CREDIT`. Đơn thêm receipt_no, point_type, tuỳ chọn, ghi chú; quà tách riêng. Đối soát gian hàng thuê
  khớp công thức sếp. Giờ `TenantClock`; đọc theo trang; bỏ N+1 `PointCloseOutService` ~228.

### ✅ Đợt D — Kho, mã vạch, topping / size (V80) — xong 2026-10-15

**Đã xong (BE, test `PointStockOptionsFlowIT` 6 ca + `*Point*` 67 ca xanh):**
- V80: `sku`, `barcode` (unique theo root, bỏ qua NULL), `track_stock`, `stock_qty`, `low_stock_threshold`,
  `option_groups jsonb` trên món; `options_snapshot jsonb`, `note` trên dòng đơn; bảng `point_stock_movements`.
- Nhóm tuỳ chọn `[{id, name, required, maxSelect, choices:[{id, name, extraPoints}]}]`, kiểm lúc lưu món
  (`POINT_OPTIONS_INVALID`; `extraPoints` ≥ 0 và vừa int).
- Dòng đơn: client gửi `options` = `{groupId: [choiceId,…]}` + `note`; **máy chủ tự tính** điểm dòng = giá gốc + điểm
  cộng (`PointOptionResolver`), lưu snapshot tên + điểm cộng lúc bán. Lỗi: `POINT_OPTIONS_REQUIRED` (thiếu nhóm bắt
  buộc), `POINT_OPTIONS_INVALID` (nhóm / lựa chọn lạ, quá `maxSelect`, lặp lựa chọn, món không có tuỳ chọn).
- Kho (`PointStockService`): nhập / điều chỉnh `POST /catalog/{id}/stock` (+ `GET …/stock-movements`); chủ tổ hợp quản
  kho tổ hợp + khu tự vận hành, chủ khu cho thuê tự quản kho khu mình. `charge` trừ kho **sau ví, trước bộ đếm số biên
  nhận**; hết hàng → `POINT_OUT_OF_STOCK`, rollback cả đơn lẫn điểm. `voidOrder` hoàn kho đúng 1 lần (`VOID_RETURN`).
  Topping không trừ kho. `GET /catalog` trả `stockQty`, `outOfStock`.
- Chạm ngưỡng đi xuống → `StaffNotice.POINT_STOCK_LOW` cho chủ khu bán + chủ tổ hợp (một lần lúc vượt ngưỡng; ngưỡng 0
  = chỉ báo khi hết hàng).
- Biên nhận / PDF / CSV bảng kê đơn có tuỳ chọn + ghi chú (`ReceiptView.Line.options`, `.note`).
- **Khoá món bằng `EntityManager.refresh(PESSIMISTIC_WRITE)`, KHÔNG dùng query `FOR UPDATE`:** `charge` đã nạp món vào
  persistence context lúc dựng dòng đơn, query khoá trả bản cũ → 2 quầy cùng bán món cuối đều thành công (test
  `lastItemRace` bắt được). Giống lý do ghi ở `PointWalletService`.
- Lệch nhỏ so với plan: lỗi nghiệp vụ trả **HTTP 400 + `errorCode`** (cùng kiểu `POINT_INSUFFICIENT_BALANCE`), không
  phải 409; client phân loại theo `errorCode`.

**Web (moovpark-web, `points/_components`):** form món có SKU, mã vạch, quản kho + ngưỡng, trình sửa nhóm tuỳ chọn
(`option-groups-editor.tsx`); cột tồn kho + nhãn "Hết hàng / Sắp hết" + lọc món sắp hết; hộp thoại kho
(`stock-modal.tsx`: nhập, giảm / kiểm kê, lịch sử); từ điển 8 ngôn ngữ. `tsc`, lint file mới, `verify:dictionaries` xanh;
chưa thử bằng trình duyệt. Popup chọn tuỳ chọn, ghi chú bếp và quét barcode trên POS làm ở Đợt E (type `ChargeRequest`
đã có sẵn `options` / `note`).

### ✅ Đợt E — Màn POS theo thiết kế sếp, máy in, yêu cầu huỷ, mất mạng (V81) — xong 2026-10-15

**Backend (V81, test `PointVoidRequestFlowIT` 2 ca, `PointReceiptSettingsFlowIT` 2 ca; `*Point*` 71 ca xanh):**
- `point_void_requests` (+ partial unique index: một yêu cầu PENDING mỗi đơn). `PointVoidRequestService` + controller:
  `POST /pos/orders/{id}/void-requests` (người tạo đơn thu ngân / lễ tân, hoặc chủ khu cho đơn khu mình; chỉ khi đơn
  quá 15 phút — còn trong hạn hoặc là chủ / kế toán thì báo `POINT_VOID_DIRECT_ALLOWED`), `GET /pos/void-requests/mine`,
  `GET /void-requests?status=`, `POST /void-requests/{id}/approve|reject` (từ chối bắt buộc ghi chú). Duyệt gọi
  `PointRedemptionService.voidOrderApproved` — cùng lõi huỷ đơn nên điểm, kho, doanh thu, thông báo khách đi một đường.
  Chủ / kế toán duyệt mọi yêu cầu, chủ khu chỉ khu mình. Thông báo cho người duyệt và người xin (8 ngôn ngữ).
- **Sửa lỗ hổng Đợt C:** `/finance-settings/seller-profile` và `/topup-vat-rate` bị chặn 403 ở tầng URL với kế toán dù
  service cho phép → thêm `Endpoints.FINANCE_PROFILE_ROUTES`. Nếu không, kế toán không nhập được thuế suất / hồ sơ bên
  bán như plan chốt.
- `TopupView.companyInvoiceStatus` + `einvoiceNumber`, `PartnerInvoiceItem.einvoiceNumber`.

**Web (moovpark-web):**
- POS (`points/pos/_components`): một ô quét cho máy quét USB / dán / camera — trùng barcode hoặc SKU của món ở quầy thì
  thêm món, còn lại là mã QR / thẻ khách; món hết kho mờ + khoá; popup size / topping / ghi chú bếp (`option-picker-modal`);
  dòng giỏ theo món + lựa chọn + ghi chú; dòng tổng ghi "100% điểm nạp" hoặc "điểm thưởng (đổi quà)", chỉ hiện đúng một
  số dư; thông báo lỗi theo `errorCode`; âm báo; xem nhanh chốt ca; tab "In lại" (tra theo số biên nhận).
- **Mất mạng (chốt 4.1):** `use-pos-connectivity` (sự kiện online/offline + ping `/program`; chỉ lỗi KHÔNG có response mới
  là mất mạng). Khoá quét / trừ, giữ giỏ; lệnh trừ đang gửi mà đứt mạng được gửi lại tự động khi có mạng với CHÍNH
  `Idempotency-Key` cũ (có thể máy chủ đã trừ mà phản hồi bị mất → BE trả lại đúng đơn cũ). "Khách mới" bị khoá khi đang
  chờ gửi lại để không bỏ rơi một đơn đã trừ.
- Máy in (`components/admin/print`): HTML 80 / 58mm qua iframe ẩn (không đụng `@page A4`), mọi chuỗi qua `escapeHtml`,
  dữ liệu tiền / thuế lấy nguyên từ biên nhận máy chủ; cài đặt theo máy ở localStorage `moovpark.pos.printer`; nút máy in ở
  top bar POS và `cashier-shell`; phiếu bếp không có giá, không có tên khách; in lại ghi "BẢN SAO".
- Nạp tại quầy: `counter-topup-panel` dùng biên nhận máy chủ, xin hoá đơn công ty (nạp xong mới xin; lỗi thì giữ thông tin
  để gửi lại), cảnh báo khi chưa nhập thuế suất nạp.
- Hub: tab "Yêu cầu huỷ" (huy hiệu số chờ, chủ / kế toán / chủ khu), nút In + trạng thái hoá đơn công ty ở Giao dịch, khối
  "thông tin bên bán" và "thuế suất nạp" ở Cài đặt cho chủ + kế toán, đánh dấu hoá đơn công ty "đã xuất" phải nhập số HĐĐT
  (trước đó BE đã bắt buộc nhưng web không gửi → bấm là lỗi 400).
- staff-web: gỡ `PointsCharge`, `pointsRepo`, type và khoá `points_*` (8 ngôn ngữ); màn quét chỉ còn nút mở
  `/admin/points/pos` (`NEXT_PUBLIC_ADMIN_WEB_URL`, mặc định `https://admin.moovpark.com`).
- Kiểm: `tsc`, `verify:dictionaries`, `verify:role-permissions`, `verify:admin-edge-guard` xanh; thử Chromium thật (mock API)
  POS 25 ca + hub 10 ca (quét barcode, popup tuỳ chọn, trừ + tự in, offline gửi lại cùng khoá, xin huỷ, duyệt / từ chối,
  thuế suất, in lại). **Chưa thử:** máy in vật lý 80 / 58mm, `--kiosk-printing`, máy quét USB thật, Safari iOS, camera đọc
  barcode món (modal camera dùng chung html5-qrcode, vốn giải mã nhiều định dạng nhưng khung ngắm vuông tối ưu cho QR — nếu quầy
  quét món bằng camera, nên thử EAN thật và cân nhắc khung ngắm chữ nhật).

### ✅ Đợt F — App khách (family-web, teacher-web, mobile-rn) — xong 2026-10-15

**Backend:** `WalletView.lockReason` + `lockedAt` (chỉ khi ví LOCKED). PDF biên nhận dựng lại: theo ngôn ngữ của KHÁCH qua
`?lang=` (8 ngôn ngữ, lạ → tiếng Anh; nhãn ở `PointReceiptLabels`, sinh từ từ điển `points.print` của admin web), có tiêu đề,
bên bán, tuỳ chọn / ghi chú, thuế do máy chủ tính, trạng thái hoá đơn công ty, banner BẢN SAO / ĐÃ HUỶ. Test:
`PointReceiptPdfServiceTest` (6 ca), `PointAppWalletFlowIT` (2 ca).

**3 app** (family-web, teacher-web, và `PointsWalletPanel` dùng chung của 2 app RN):
- Dòng sổ ví của đơn / lần nạp (`REDEEM`, `REDEEM_VOID`, `TOPUP`, `TOPUP_VOID` có `refId`) mở biên nhận: tiền hàng, thuế suất,
  tiền thuế, tổng, số dư còn lại — mọi số lấy nguyên từ máy chủ. Nút **Tải PDF** theo ngôn ngữ app (web: `open-pdf` biết
  PWA standalone; RN: `openPdf` do từng app cấp vì expo-sharing / file-system là dependency của app, không của core).
- Lần nạp **PAID** chưa xuất hoá đơn: khách nhập tên công ty / MST / địa chỉ / email để xin hoá đơn công ty; sau đó thấy
  "đã yêu cầu — chờ kế toán" rồi "đã xuất — số …".
- Lịch sử nạp đủ PAID / VOIDED / CANCELLED (PENDING vẫn ở khối "chờ thanh toán"); dòng có số biên nhận bấm xem được.
- Banner ví khoá kèm **lý do** quầy đã ghi.
- Danh sách quà: catalog tách "Quà — chỉ điểm thưởng" và "Món — chỉ điểm nạp", có nhãn hết hàng và tên nhóm size / topping.
- i18n: 54 khoá mới × 8 ngôn ngữ × 4 catalog (family-web, teacher-web, RN family, RN teacher).
- Hai số dư tách rõ đã làm ở Đợt B (điểm nạp là số chính, điểm thưởng ghi "chỉ đổi quà").

**Kiểm:** `tsc` + lint sạch ở family-web / teacher-web; `tsc` sạch ở `packages/core` và app teacher RN; thử Chromium thật (API mock)
family-web 13 ca, teacher-web 13 ca (khoá + lý do, lịch sử nạp, biên nhận có thuế, xin hoá đơn công ty, PDF `?lang=`, biên
nhận đơn từ dòng sổ). **Chưa thử:** app RN trên máy thật / simulator (UI mới chỉ qua typecheck; **cần build mới**, vì thêm
code JS nhưng không thêm native module — OTA đủ nếu kênh update đang bật, ngược lại build lại), PDF mở bằng share sheet trên
iOS / Android. Lưu ý: `apps/family` có 2 lỗi `tsc` sẵn từ trước ở `navigation/index.tsx` (`root` có thể undefined) khi cài
không khoá lockfile — không thuộc đợt này.

### Đợt G — Offline có lưu tạm (không làm bây giờ)

Sếp chốt làm an toàn trước (mất mạng thì không trừ điểm, ở đợt E). Nếu sau này cần bán khi mất mạng thì lập plan
riêng: QR / thẻ ký số + hạn mức offline, hàng đợi IndexedDB + khoá chống trùng, endpoint đồng bộ hàng loạt, xử lý đơn
thiếu số dư, báo cáo đơn offline.

## 7. Kiểm tra

- **BE IT** (`PointRedemptionFlowIT`, `PointTopupFlowIT`, `PointAdminFlowIT`, `PointCenterChainFlowIT`, `PointConfigAccessIT`):
  bấm trùng trả cùng đơn + `receiptNo`; giỏ trộn bị chặn, F&B chỉ điểm nạp, quà chỉ điểm thưởng, huỷ trả đúng loại;
  đơn quà không tạo `Invoice`, có số `G…`, vào bảng kê quà; yêu cầu huỷ quá 15 phút → duyệt hoàn điểm + kho, từ chối
  giữ nguyên, thu ngân không tự huỷ được sau 15 phút; biên nhận nạp có thuế khi đã cài thuế suất; thu ngân nhập điểm
  tay → 403, lễ tân nhập tay thiếu lý do → 400; thẻ bé đổi quà trừ điểm thưởng và tính vào hạn mức ngày; hết
  kho 409, bán trừ kho, huỷ hoàn kho, 2 quầy tranh món cuối chỉ 1 thành công; số biên nhận không lỗ hổng, rollback không
  mất số, 2 ví × 20 luồng không deadlock; thu ngân xem đơn người khác 403; CREDIT không số; hoá đơn công ty tới ISSUED;
  ngày theo giờ VN lúc 23:30 UTC; cột bảng kê; luật điều chỉnh của kế toán; lý do khoá.
- **BE unit:** `PointMoneyTest`, `PointReceiptPdfServiceTest`.
- **Chạy:** `./gradlew test --tests "*Point*"` (buildDir riêng nếu bị khoá), full suite trước push.
- **Web:** `npm run verify:dictionaries`, `npx tsc --noEmit`, lint. RN: `tsc` core + 2 app.
- **Tay:** in 80 / 58mm trên Chrome, POS Android, Safari iOS, `--kiosk-printing`; máy quét barcode USB; món hết kho mờ;
  trừ → in → in lại "BẢN SAO"; huỷ 15 phút hoàn điểm + kho; nạp quầy → in → hoá đơn công ty → kế toán đánh dấu; rút
  mạng → POS báo, không trừ, có mạng lại thì bán tiếp; thu ngân gửi yêu cầu huỷ → quản lý
  duyệt trên hub; bật "In phiếu bếp" → ra 2 tờ.

## 8. Giải thích ngắn để trình sếp / kế toán

- Khách **nạp tiền** → **điểm nạp** (1 điểm = mệnh giá theo nước, ví dụ 1.000đ), không hết hạn. Doanh thu + hoá đơn VAT
  **lúc nạp** trên tiền thực thu; kế toán chọn thuế suất từ bảng kê lần nạp.
- Khách **tiêu điểm nạp** ở F&B, lưu niệm, dịch vụ → chỉ trừ điểm, **không tính thuế lại**, phiếu ghi "Đã xuất hoá đơn
  GTGT lúc nạp". Cuối kỳ trả gian hàng thuê: điểm nạp đã thu × mệnh giá − % hoa hồng / thuê.
- **Điểm thưởng** hết hạn 90 ngày, không đổi tiền, **chỉ đổi quà ở Quầy Đổi Quà**; quầy F&B không thấy, không trừ được.
  Quà đổi bằng điểm thưởng **không xuất hoá đơn**, chỉ in phiếu đổi quà.

**Ví dụ:**
1. Chị Lan nạp 500.000đ (gói tặng 50 điểm thưởng) → biên nhận `T26-000045`; ví 500 điểm nạp + 50 điểm thưởng; cần hoá
   đơn công ty thì lễ tân nhập tên công ty, MST.
2. Mua trà sữa size L ít đá (50) + bánh ngọt (30): thu ngân chạm món / quét mã vạch, quét QR; màn hình chỉ hiện "Số dư
   điểm nạp: 500"; "Xác nhận trừ 80 điểm" → âm báo, in `S26-000123`, kho bánh giảm 1, giỏ xoá. Còn 420 điểm nạp.
3. Bé đổi gấu bông 50 điểm thưởng ở Quầy Đổi Quà → in phiếu đổi quà `G26-000007`, không có hoá đơn; còn 0 điểm
   thưởng, điểm nạp không đổi.
4. Cuối tháng kế toán xuất hoá đơn cho lần nạp từ bảng kê, đánh dấu hoá đơn công ty, xuất bảng kê trả gian hàng thuê.

**Đã chốt hết:** mục 4.
