# C8 — Tín dụng học phí riêng

Bản lõi backend ngày 2026-10-22, commit `d1642426`, nhánh `audit/sprint1-p0`, migration V94 nối nền V93. V96/V97 đã commit `9b16082a`: đối soát CREDIT lịch sử và chuyển phần còn lại có nguồn xác định. Bản tiếp V98 thêm chứng cứ phân bổ cho giao dịch tiêu điểm trộn nguồn. Trạng thái: **đang làm**, chưa triển khai. Thứ tự làm tiếp được theo dõi tại [kế hoạch audit, mục 7](BUSINESS_AUDIT_2026-10-19.md#kế-hoạch-tiếp-theo-sau-c8v94).

## Đã nối

- Rút lớp chọn `TUITION_CREDIT` ghi tiền vào `tuition_credit_ledger` của học viên, đúng tiền tệ và đơn vị nhỏ nhất. Request cũ `WALLET_CREDIT` được chuẩn hoá thành `TUITION_CREDIT`; response và bản ghi mới dùng tên mới. Không tạo ví, điểm, `POINT_TOPUP` hay hoá đơn thu tiền mới. Không cần phụ huynh chính, chương trình điểm hoặc gói có ví.
- Trước V100, huỷ lớp tự ghi tín dụng 100% giá trị lô chưa học. Từ V100, hệ thống chờ phụ huynh chọn chuyển lớp tương đương hoặc hoàn ngoài; không tự cấp tín dụng. Lịch sử tín dụng đã cấp giữ nguyên. Xem [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md).
- Bút toán `ENROLLMENT_REFUND` đảo đúng phần doanh thu gốc và cung cấp nguồn cho từng khoản tín dụng. Tín dụng giữ `source_revenue_id` và `custodian_node_id`; tổng tín dụng phải bằng số tiền được đảo.
- Phiếu học phí `DUE` có thể trả **toàn bộ** bằng tín dụng cùng học viên, cùng cây tenant và tiền tệ. FIFO theo lần cấp, trừ phần đã áp trước đó. Thiếu số dư thì rollback, không trừ một phần.
- Có khoá phiếu và tài khoản tín dụng ổn định trước khi đọc lại sổ để ngăn hai phiếu cùng tiêu một số dư. Unique `(charge_id, credit_entry_id)` chặn trùng nguồn. Trigger PostgreSQL kiểm tra nguồn, học viên, tenant, tiền tệ, người giữ tiền và trần số dư của từng lần cấp.
- Cấp buổi/ghi danh dùng lõi xác nhận thanh toán hiện có; invoice có `payment_method=TUITION_CREDIT`, `tuition_credit_charge_id`, giá đầy đủ của phiếu, không có ngân hàng/merchant thu mới. Doanh thu học phí mới tách theo người giữ tiền gốc. Cấp tín dụng là giảm doanh thu; dùng tín dụng là ghi doanh thu học phí mới, không thu tiền mới.
- Gửi lặp phiếu đã `PAID` trả invoice hiện có sau kiểm quyền. Xác nhận và cấp buổi lỗi sẽ rollback cả khoản trừ tín dụng. Đường huỷ đơn đảo toàn bộ bị chặn cho invoice trả bằng tín dụng; phải rút lớp qua luồng tín dụng/hoàn để không mất khoản đã trả.
- Thông báo rút/huỷ lớp ở tám ngôn ngữ nói tín dụng học phí. Bảng CSV nạp điểm/VAT bỏ các lần nạp kênh `CREDIT` lịch sử. Đã bỏ hàm tạo điểm từ rút lớp.

## API

`POST /api/app/tuition-charges/{chargeId}/pay-with-credit`: phụ huynh có quyền `PAY` trên học viên.

`POST /api/partner/tuition-charges/{chargeId}/pay-with-credit`: chủ trường/chi nhánh hoặc lễ tân/sales/kế toán, đúng phạm vi học viên và nơi bán của phiếu, có quyền xác nhận thanh toán trong cấu hình tài chính.

Hai API không nhận số tiền/root/student do client tự chọn. Response `{chargeId, invoiceId, status}`. Số tiền lấy từ phiếu đã khoá.

API xem số dư từ V93 tiếp tục cộng cả dòng cấp dương và áp học phí âm, tách theo tiền tệ; không lộ chi tiết nguồn tiền cho gia đình.

## Contract frontend C8 — 2026-10-26

Dựa trên controller và service hiện tại; chưa kiểm HTTP thật (cùng giới hạn với các mục dưới). Chỉ mục `READY`
được nối thật; mục `DRAFT` chưa có UI.

### READY — phụ huynh trả khoản học phí bằng tín dụng (đã nối `moovpark-family-web`)

- `GET /api/app/students/{studentId}/tuition-credits`: role PARENT, quyền PAY của học viên (thiếu thì 403). Trả
  `[{currencyCode, amount}]`, mỗi tiền tệ một dòng; không có tín dụng thì mảng rỗng. Không quy đổi tiền tệ.
- `POST /api/app/tuition-charges/{chargeId}/pay-with-credit`: không có body. Trả `{chargeId, invoiceId, status}`.
  Trả **toàn bộ** khoản `DUE` từ số dư cùng học viên và cùng tiền tệ của khoản; không đủ thì từ chối cả khoản. Gửi lại
  khoản đã `PAID` trả `status=PAID` và invoice cũ, không trừ lại.
- Lỗi (HTTP 400, trường `errorCode`): `TUITION_CREDIT_INSUFFICIENT` (không đủ số dư cùng tiền tệ, chưa trừ gì),
  `TUITION_CREDIT_INCONSISTENT` (lịch sử tín dụng cần đối soát, chưa trừ gì), `TUITION_CHARGE_NOT_DUE`,
  `TUITION_REGISTRATION_NOT_PAYABLE` (khoản hoặc đăng ký không còn chờ trả). HTTP 403: thiếu quyền PAY. 404: không
  thấy khoản. Mất phản hồi hoặc 5xx: chưa biết đã trừ hay chưa; tải lại khoản, không tự gửi lại.
- Ví dụ: khoản 500.000 VND, số dư `[{"currencyCode":"VND","amount":600000}]` thì trả được và còn 100.000 VND.
  Khoản 20 USD với số dư chỉ có VND thì không trả được; frontend không được tự quy đổi.

### READY — nhân viên trả trọn khoản học phí bằng tín dụng (đã nối `moovpark-web`, trang Đăng ký)

- `GET /api/partner/registrations/{registrationId}/tuition-credit-quote`: role CENTER/COMPLEX/PARTNER/RECEPTION/SALES/
  ACCOUNTANT, đúng phạm vi nơi bán của khoản và có quyền xác nhận thanh toán trong cấu hình tài chính. Chỉ đọc, không giữ
  hay trừ tín dụng. Trả `{chargeId, studentId, amount, currencyCode, availableCredit}`: khoản `DUE` của đơn và tổng tín dụng
  cùng tiền tệ của khoản. Đơn không có khoản `DUE`: HTTP 400 `TUITION_CHARGE_NOT_DUE`.
- `POST /api/partner/tuition-charges/{chargeId}/pay-with-credit`: không có body, response `{chargeId, invoiceId, status}`,
  cùng quy tắc và mã lỗi với route phụ huynh ở trên (thiếu quyền hoặc ngoài phạm vi: 403).
- `availableCredit` chỉ để hiển thị; BE vẫn kiểm lại khi trừ. Frontend chỉ cho trả khi `availableCredit >= amount` và
  `amount > 0`, không tự quy đổi tiền tệ, không tự gửi lại khi 5xx.
- Ví dụ: khoản 500.000 VND, `availableCredit` 600.000: trả được. `availableCredit` 100.000: UI khoá nút trả trọn,
  nêu có thể trả kết hợp theo hai mục `READY` bên dưới.

### READY — nhân viên trả kết hợp tín dụng + tiền mặt (đã nối `moovpark-web`, chỉ `paymentMethod=CASH`)

- `POST /api/partner/tuition-charges/{chargeId}/pay-with-credit-and-cash`, body `{creditAmount, collectedAmount, paymentMethod:"CASH"}`,
  response `{chargeId, invoiceId, status, creditAmount, collectedAmount, currencyCode}`. Hai phần dương, đúng đơn vị nhỏ nhất của
  tiền tệ (VND/IDR/JPY/KRW/ISK/XOF/XAF/GNF/CLP/PYG 0 chữ số, còn lại 2) và cộng đúng bằng khoản; tiền mặt không kèm
  `bankAccountIndex`. Thiếu tín dụng thì từ chối cả giao dịch.
- Lỗi (HTTP 400, `errorCode`): `TUITION_MIXED_AMOUNT` (không cộng đúng khoản hoặc sai đơn vị), `TUITION_MIXED_PAYMENT_MISMATCH`
  (khoản đã tất toán với cách chia khác), `TUITION_COLLECTOR_MISSING` (chưa có nơi nhận tiền mặt), `TUITION_CREDIT_INSUFFICIENT`,
  `TUITION_CHARGE_NOT_DUE`, `TUITION_REGISTRATION_NOT_PAYABLE`; 403 thiếu quyền hoặc ngoài phạm vi.
- Gửi lại đúng body cho khoản đã `PAID` trả hoá đơn cũ; khác cách chia thì `TUITION_MIXED_PAYMENT_MISMATCH`. Vì vậy frontend
  không tự gửi lại khi 5xx: tải lại báo giá rồi người vận hành quyết định.
- Frontend chỉ dùng cho ca tín dụng chỉ đủ một phần: dùng hết tín dụng (làm tròn xuống đơn vị nhỏ nhất) và nhân viên xác nhận
  đã thu phần còn lại bằng tiền mặt. Ví dụ khoản 500.000 VND, tín dụng 100.000: `{creditAmount:100000, collectedAmount:400000}`.

### READY — nhân viên chuyển lớp có báo giá, trả chênh lệch bằng tiền mặt hoặc tín dụng (đã nối `moovpark-web`, hồ sơ học viên → Ghi danh → Chuyển lớp)

- `GET /api/partner/enrollments/transfer-preview?studentId&fromClassId&toClassId[&tuitionPlanId]`: role CENTER/COMPLEX/PARTNER/RECEPTION/ACADEMIC.
  Chỉ đọc. Trả `{studentId, fromClassId, toClassId, tuitionPlanId, sessions, paidSessions, sourceValue, targetUnitPrice, catalogValue,
  destinationValue, difference, currencyCode, quoteHash}`. `difference > 0`: học viên trả thêm; `< 0`: nhận tín dụng; `0`: không có tiền.
  Học viên còn buổi đã trả tiền thì cần gói học phí của lớp đích: một gói thì tự chọn, nhiều gói mà thiếu `tuitionPlanId` trả 400
  `TRANSFER_PLAN_REQUIRED`. Danh sách gói: `GET /api/partner/tuition-plans/for-class/{classId}`.
- `POST /api/partner/enrollments/transfer` body `{studentId, fromClassId, toClassId, tuitionPlanId?, quoteHash, paymentMethod?, reason?,
  capacityOverrideReason?}`. Gửi nguyên `tuitionPlanId` và `quoteHash` của báo giá vừa lấy. Chỉ gửi `paymentMethod` khi `difference > 0`:
  `CASH` (nhân viên đã thu tiền mặt) hoặc `TUITION_CREDIT` (không kèm ngân hàng/tham chiếu). Response `EnrollmentChangeResult`:
  `{studentId, classId, status, sessionBalance, movedSessions, transferId, difference, invoiceId, tuitionCredit, currencyCode}`.
- Số dư để hiển thị lựa chọn tín dụng: `GET /api/partner/enrollments/students/{studentId}/tuition-credits`; BE kiểm lại khi trừ.
- Lỗi (HTTP 400, `errorCode`): `TRANSFER_QUOTE_CHANGED`, `TRANSFER_PLAN_REQUIRED`, `TRANSFER_PLAN_INVALID`, `TRANSFER_PAYMENT_MISMATCH`,
  `TRANSFER_CREDIT_EVIDENCE_INVALID`, `TRANSFER_CREDIT_NOT_REQUIRED`, `TUITION_CREDIT_INSUFFICIENT`, `TUITION_CREDIT_INCONSISTENT`,
  `TRANSFER_SOURCE_INACTIVE`, `TRANSFER_DESTINATION_CLOSED`, `TRANSFER_DESTINATION_ENROLLED`, `TRANSFER_SAME_CLASS`, `SESSION_LOTS_UNPRICED`,
  `SESSION_LEDGER_MISMATCH`, `SESSION_DEBT_TRANSFER`, `CANCELLATION_CHOICE_REQUIRED`; 403 thiếu quyền. Gửi lại đúng quote đã quyết toán
  trả kết quả cũ; đổi giữa tiền mặt và tín dụng trả `TRANSFER_PAYMENT_MISMATCH`.
- Mất phản hồi hoặc 5xx: chưa biết đã chuyển hay chưa. Frontend không báo thành công, bỏ báo giá và tải lại; chuyển khoản ngân hàng
  cho chênh lệch vẫn chưa có UI.
- Ví dụ: còn 8 buổi trị giá 800.000 VND, lớp đích 200.000 VND/buổi: `difference = 800000`; trả bằng tín dụng thì trừ đúng 800.000 VND.

### READY — nhân viên trả kết hợp tín dụng + chuyển khoản (đã nối `moovpark-web`, trang Đăng ký)

- `GET /api/partner/bank-accounts/for-payment`: role CENTER/COMPLEX/PARTNER/RECEPTION/SALES/ACCOUNTANT;
  trả danh sách tài khoản đang nhận tiền, mỗi dòng có `index`, `bankName`, `bankAccountNumber`, `accountHolder`,
  `active`. Chỉ chọn `index` từ danh sách này; GET này không cấp quyền sửa cấu hình ngân hàng.
- `POST /api/partner/tuition-charges/{chargeId}/pay-with-credit-and-cash`: cùng quyền, phạm vi, response và quy tắc
  chia tiền của mục CASH. Body `{creditAmount, collectedAmount, paymentMethod:"BANK_TRANSFER", bankAccountIndex,
  paymentReference}`. Hai phần dương, cộng đúng tổng khoản và đúng đơn vị tiền tệ. `paymentReference` cắt khoảng trắng
  hai đầu, không rỗng, tối đa 200 ký tự. Nhân viên chỉ xác nhận sau khi đã kiểm tra tiền đến tài khoản nhận; API
  không tự đối chiếu sao kê.
- Lỗi HTTP 400: `TUITION_BANK_EVIDENCE_REQUIRED` (thiếu tài khoản hoặc tham chiếu), `TUITION_BANK_INVALID` (tài khoản
  không còn nhận tiền), `TUITION_PAYMENT_REFERENCE_USED` (tham chiếu đã dùng cùng người giữ tiền),
  `TUITION_PAYMENT_EVIDENCE_INVALID` (chỉ số hoặc tham chiếu sai), cùng các mã lỗi của mục CASH. 403 khi thiếu quyền
  hoặc ngoài phạm vi. Gửi lại đúng body trả invoice cũ; khác cách chia, tài khoản hoặc tham chiếu trả
  `TUITION_MIXED_PAYMENT_MISMATCH`. Mất phản hồi hoặc 5xx: tải lại khoản, không tự gửi lại.
- Ví dụ khoản 500.000 VND, tín dụng 100.000 VND, đã nhận 400.000 VND: `{creditAmount:100000,
  collectedAmount:400000, paymentMethod:"BANK_TRANSFER", bankAccountIndex:0, paymentReference:"FT-123"}`.
  Backend kiểm lại tài khoản và số dư lúc ghi; `index:0` chỉ là ví dụ, không được hardcode.

### DRAFT — chưa có UI

- Báo cáo thu phân biệt invoice `TUITION_CREDIT`: chưa có contract.

### READY — nạp buổi đã duyệt bằng tín dụng (đã nối `moovpark-web` và `moovpark-family-web`)

- Phụ huynh đọc `GET /api/app/moovpass/top-up-requests?parentId={parentId}` và chỉ chọn dòng `status=APPROVED`.
  Route thanh toán `POST /api/app/moovpass/top-up-requests/{requestId}/pay-with-credit` không có body; role PARENT,
  quyền PAY trên học viên. Không dùng giá tham khảo của `top-up-quote` làm giá thanh toán.
- Nhân viên đọc `GET /api/partner/moovpass-topup-requests/approved`: role CENTER/COMPLEX/PARTNER/RECEPTION/SALES/
  ACCOUNTANT, trả `TopUpRequestSummary[]` theo phạm vi node như hàng chờ duyệt, chỉ gồm dòng `APPROVED` theo thứ tự
  `requestedAt` tăng dần. Route `POST /api/partner/moovpass-topup-requests/{requestId}/pay-with-credit` cùng role;
  service còn kiểm nơi bán và quyền xác nhận thanh toán. Quyền GET/POST này không cho duyệt hoặc từ chối yêu cầu.
- `TopUpRequestSummary` có thêm `studentId` ở cuối (2026-10-26; NULL nếu thẻ không gắn học viên), để màn nhân viên đọc số dư
  bằng `GET /api/partner/enrollments/students/{studentId}/tuition-credits`; các trường cũ giữ nguyên.
- Hai POST trả `{requestId, invoiceId, moovPassKeyId, sessions, amount, currencyCode, status:"PAID"}`. Backend lấy
  số buổi và giá đã duyệt từ request đang khoá; trừ đủ tín dụng cùng học viên, root và tiền tệ, rồi cộng buổi trong
  một transaction. Không đủ tín dụng thì từ chối toàn bộ. Gửi lại request đã trả bằng tín dụng trả invoice cũ;
  không cộng buổi lần hai. Số dư chỉ để hiển thị: phụ huynh dùng `GET /api/app/students/{studentId}/tuition-credits`,
  nhân viên dùng `GET /api/partner/enrollments/students/{studentId}/tuition-credits`.
- Lỗi HTTP 400 (`errorCode`): `TOPUP_NOT_APPROVED`, `TOPUP_CREDIT_PRICE_INVALID`,
  `TOPUP_EXTERNAL_PAYMENT_HISTORY` (đã có link thanh toán hoặc ảnh chứng từ), `TOPUP_CREDIT_CARD_INVALID`,
  `TOPUP_SESSION_LIMIT`, `TOPUP_ALREADY_PAID` (đã trả bằng phương thức khác), `TUITION_CREDIT_INSUFFICIENT`,
  `TUITION_CREDIT_INCONSISTENT`. HTTP 403 khi thiếu quyền hoặc ngoài phạm vi; 404 khi không thấy request.
  Mất phản hồi hoặc 5xx: tải lại danh sách, không tự gửi lại.
- Ví dụ request đã duyệt 5 buổi, `totalAmount=100.01`, `currencyCode="USD"`: POST không có body, kết quả
  `sessions=5`, `amount=100.01`, `status="PAID"`. Frontend không tự quy đổi tiền tệ.

### Chứng cứ phân bổ cho điều chỉnh điểm nạp (V110, 2026-10-26)

Khoản trừ điểm nạp thủ công (`ADJUST`, `paid_delta < 0`) nay đi cùng đường chứng cứ phân bổ của `REDEEM`/`REFUND`: sổ
dựng lại dừng ở dòng đó với `POINT_LOT_ALLOCATION_REQUIRED` (kể cả khi chỉ có một nguồn, vì điều chỉnh thủ công không có đơn để
giải thích) và `POST .../allocation-reviews` nhận `debitLedgerId` của dòng `ADJUST`. V110 chỉ mở rộng trigger V98 cho thêm loại
`ADJUST`; mọi ràng buộc khác giữ nguyên. `ADJUST` dương (cộng điểm nạp) không có nguồn tiền nên vẫn dừng ở
`PAID_ADJUSTMENT_REQUIRES_EVIDENCE`. Kiểm bằng `LegacyPaidPointAccountingTest` (3 ca mới) và
`LegacyPointAllocationMigrationIT` (trigger nhận `ADJUST` âm, từ chối `ADJUST` dương và loại khác).

### Sửa sau khi chạy integration thật (2026-10-26)

Lần đầu các IT C8 chạy với Flyway/JPA/HTTP thật (trước đó ghi "bị chặn socket"), phát hiện và sửa:

- **Route bị `denyAll()`**: `SecurityConfigCoverageTest` báo 7 route không khớp rule nào. Năm route
  `/api/admin/tenants/*/legacy-tuition-credits/**` (công cụ CREDIT lịch sử) và hai route nhân viên
  `/api/partner/tuition-charges/*/pay-with-credit` và `.../pay-with-credit-and-cash` đều trả 403 cho mọi vai trò. Đã đăng ký
  trong `Endpoints.SYSTEM_ADMIN_ROUTES` và `Endpoints.TUITION_CREDIT_CHARGE_PAYMENT_ROUTES`
  (CENTER/COMPLEX/PARTNER/RECEPTION/SALES/ACCOUNTANT, POST) cùng bản chép `SecurityRuleSnapshot`.
- **V103 lỗi trigger**: tham số `transfer_ref` của `assert_credit_transfer_settlement` trùng tên cột `invoices.transfer_ref`
  (V0), nên mọi trigger hoãn kiểm tra chuyển lớp bằng tín dụng ném `column reference "transfer_ref" is ambiguous` lúc commit
  (HTTP 500). `V107__fix_credit_transfer_settlement_check.sql` đổi tên tham số thành `p_transfer_id`, thân hàm giữ nguyên.
  V103 đã nằm trên origin nên sửa bằng migration mới, không sửa V103.
- **Fixture `EnrollmentTransferIT`**: hoá đơn đăng ký mẫu thiếu `custodianNodeId` (khoản tín dụng mất người giữ tiền) và ca
  trả bằng tín dụng rồi rút lớp thiếu stub `planQuotaValidator.isFeatureAllowed` nên không cấp thẻ MoovPass. Chỉ sửa test.

`EnrollmentTransferIT` 20/20 và `LegacyTuitionCreditIT` 12/12 qua; trước đó 7 và 3 ca lỗi trên HEAD.

## Còn phải làm trước khi chốt C8/A5-02

1. Đối soát và chuyển `PointTopup.channel=CREDIT` lịch sử. **V96–V98 có công cụ đối soát, chuyển phần còn lại và ghi nhận phân bổ có chứng cứ cho REDEEM/REFUND trộn nguồn**, xem bên dưới. Điều chỉnh điểm nạp ADJUST, bút toán mồ côi và lịch sử thiếu chứng từ vẫn cần xử lý riêng; chưa tự chuyển các trường hợp đó. Copy nguyên amount sẽ cấp lại phần đã tiêu và vẫn để điểm cũ dùng được.
2. V101 bên dưới có backend trả kết hợp cho một phiếu DUE tại quầy, áp tín dụng một phần và xác nhận đủ tiền mới trong cùng transaction. V102 có trả đủ yêu cầu nạp buổi đã duyệt bằng tín dụng. Còn thanh toán kết hợp online/nạp buổi, công nợ nhiều đợt. V103 bên dưới nối trả đủ chênh lệch chuyển lớp bằng tín dụng.
3. Q13 đã có backend V100 cho lựa chọn chuyển lớp hoặc hoàn ngoài; phần tiếp có API lớp đích và trạng thái huỷ. Còn UI, sửa lựa chọn, dữ liệu cần đối soát và kiểm chứng integration. Xem [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md); chưa coi Q13 đã hoàn tất.
4. FE cần nút thanh toán bằng tín dụng và tên kết quả mới; dữ liệu lịch sử vẫn giữ `WALLET_CREDIT`. Báo cáo thu tiền phải phân biệt invoice `TUITION_CREDIT` với tiền thu mới; các báo cáo tổng invoice cũ cần được nối trong A2-07/C12.
5. Chạy Flyway/JPA/HTTP và tranh chấp thanh toán trên môi trường cho phép socket trước khi merge/deploy.

## Tiếp tục C8 — thanh toán kết hợp tại quầy, V101

Bản backend trên `audit/sprint1-p0`, chưa commit hoặc triển khai. V101 chỉ thêm
hai cột nullable và các ràng buộc; không chuyển dữ liệu cũ, không sửa số dư lúc
khởi động. Request và response của hai API trả toàn bộ bằng tín dụng giữ nguyên.

API mới dành cho chủ trung tâm/chi nhánh, lễ tân, sales hoặc kế toán có quyền xác
nhận thanh toán, đúng phạm vi học viên và nơi bán:

`POST /api/partner/tuition-charges/{chargeId}/pay-with-credit-and-cash`

```json
{
  "creditAmount": 30,
  "collectedAmount": 70.01,
  "paymentMethod": "CASH"
}
```

Ví dụ phiếu 100,01 USD: trừ đúng 30 USD tín dụng và ghi nhận 70,01 USD nhân viên
đã thu. Cả hai phần phải dương, đúng đơn vị tiền tệ của phiếu và cộng đúng tổng
phiếu đang khoá. Thiếu tín dụng thì từ chối toàn bộ; không tự giảm phần tín dụng
hoặc tạo công nợ. Phụ huynh không có API tự xác nhận tiền mới đã thu.

`BANK_TRANSFER` cần thêm `bankAccountIndex` và `paymentReference` không rỗng, tối
đa 200 ký tự. Danh sách tài khoản lấy tại node của caller theo quy tắc hiện hành
của `BankAccountService`; tài khoản phải đang nhận thanh toán. Biên nhận chụp
thông tin ngân hàng và người giữ tiền thực tế. Tham chiếu được cắt khoảng trắng
hai đầu; không dùng lại một tham chiếu cho hai thanh toán kết hợp cùng người giữ
tiền. Đây là xác nhận thủ công, không phải tự đối chiếu sao kê ngân hàng.

Response có `chargeId`, `invoiceId`, `status`, `creditAmount`, `collectedAmount`,
`currencyCode`. Một invoice giữ toàn bộ giá trị học phí; `payment_method` ghi
CASH/BANK_TRANSFER cho phần tiền mới, `tuition_credit_charge_id` nối sổ tín dụng,
`tuition_credit_amount` chụp phần tín dụng và `tuition_credit_payment_hash` giữ
dấu vân tay request. Không tạo enum thanh toán mới. Không được coi toàn bộ
`invoice.amount` của bản này là tiền mới thu được.

Nguồn tín dụng vẫn được trừ FIFO và giữ `source_revenue_id`/`custodian_node_id`
gốc. Doanh thu học phí được chia thành các phần tín dụng ở người giữ tiền gốc và
phần tiền mới ở nơi nhận, tổng đúng giá trị invoice. Vẫn dùng lõi xác nhận đăng
ký/cấp buổi hiện có. Lỗi xác nhận hoặc cấp buổi làm rollback cả khoản trừ tín
dụng, chứng từ và trạng thái phiếu.

Gửi lại cùng phiếu, node thu và request đã chuẩn hoá trả invoice cũ, không trừ
lại tín dụng. Đổi cách chia tiền, phương thức, tài khoản hoặc tham chiếu trả
`TUITION_MIXED_PAYMENT_MISMATCH`. Đổi nhân viên trong cùng node vẫn gửi lại
được nếu còn quyền xác nhận. Cấu hình ngân hàng thay đổi sau quyết toán không
làm mất khả năng gửi lại đúng request cũ. Hai phiếu của một học viên dùng chung
khoá tài khoản tín dụng; các nguồn được đọc lại sau khoá.

Không huỷ toàn bộ đơn có invoice dùng tín dụng bằng luồng đảo doanh thu cũ,
kể cả invoice kết hợp đang ghi CASH/BANK_TRANSFER. Dùng luồng rút lớp để quyết
toán từ các lô/nguồn mới. C8 kết hợp online, nạp thêm buổi, chuyển lớp và báo cáo
C12 vẫn còn trong kế hoạch riêng.

### Schema và rollback V101

- V101 giữ nguyên các dòng V94/V96–V100. Invoice cũ có hai trường mới NULL.
- Check/trigger kiểm split dương, phiếu/đăng ký đúng học viên/lớp/nơi bán, tổng
  tiền/tiền tệ đúng sổ và liên kết PAID đúng invoice tại cuối transaction.
- Chứng cứ quyết toán, ghi nợ và nguồn tín dụng đã dùng cho invoice kết hợp là
  bất biến. Không xoá chứng từ/phiếu hoặc đổi lại phiếu PAID thành DUE. Thêm ghi
  nợ vào phiếu đã quyết toán làm lệch tổng cũng bị từ chối.
- Unique index chặn cùng tham chiếu ngân hàng ở cùng người giữ tiền cho các
  invoice kết hợp, kể cả hai request đua nhau qua bước kiểm service.
- Triển khai schema trước writer mới. Không drop cột, trigger hoặc cộng lại tín
  dụng khi rollback: tín dụng có thể đã được dùng để cấp buổi. Reader cũ vẫn đọc
  được enum và invoice, nhưng có thể hiểu sai toàn bộ amount là tiền mới. Writer
  cũ chưa chặn huỷ toàn bộ invoice CASH có tín dụng. Vì vậy sau khi đã tạo invoice
  kết hợp, phải giữ bản writer tương thích cho luồng huỷ/rút/hoàn và reader biết
  tách tiền; không coi rollback ứng dụng cũ nguyên trạng là an toàn.

Spec và phạm vi kiểm chứng: [tuition-credit-mixed/spec.md](../.specs/features/tuition-credit-mixed/spec.md).

### Kiểm chứng V101

Toàn bộ Java main/test đã biên dịch từ source bằng dependency cache; các file
thay đổi sau lần biên dịch toàn bộ được biên dịch lại. **213 unit test của 16 lớp
liên quan qua** bằng JUnit trực tiếp với Mockito agent, gồm luồng cũ trả toàn bộ
bằng tín dụng, xác nhận đăng ký/cấp buổi và luồng kết hợp mới.

**101 migration hiện có từ V0 đến V101, không có V95**, cùng fixture V101 qua
PostgreSQL 16.15 single-user trong database tạm. Các index CONCURRENTLY cũ được
dựng thường ở DB scratch; kiểm tra này không thay thế Flyway. Fixture kiểm split
30/70,01 USD, giữ receipt V94, thiếu/lệch nguồn, sai học viên/tiền tệ/tổng tiền/
đơn đăng ký/nơi bán, thiếu liên kết PAID, tham chiếu ngân hàng trùng, cấm sửa/xoá
quyết toán và cấm đưa bút toán cũ vào phiếu đã chốt bằng UPDATE.

**12 integration test** trong `EnrollmentTransferIT` và `TuitionCreditMigrationIT`
đã được chọn chạy nhưng không khởi động context: EmbeddedPostgres gặp
`java.net.SocketException: Operation not permitted`. Chưa có assertion HTTP,
rollback qua Spring hay tranh chấp hai phiếu nào được thực thi lần này.

Rà soát độc lập đã xác nhận bản vá UPDATE và các ca lệch tổng/liên kết, chạy lại
58 unit test trọng tâm và kiểm tra test phát hiện đủ 7/7 lỗi thử nghiệm trong
bản sao tạm. Báo cáo [validation.md](../.specs/features/tuition-credit-mixed/validation.md)
ghi rõ từng tiêu chí, bằng chứng và giới hạn runtime; kết quả không thay thế
integration hoặc xác nhận sẵn sàng triển khai.

Trên môi trường cho phép socket, chạy lại trước khi merge/deploy:

```bash
bash gradlew test --tests '*TuitionCredit*' --tests '*EnrollmentTransferIT' \
  --tests '*RegistrationServiceImplConfirmInvoiceTest' \
  --tests '*RegistrationServiceImplLifecycleTest'
```

## Tiếp tục C8 — nạp buổi bằng tín dụng, V102

Bản backend trên `audit/sprint1-p0`, chưa commit hoặc triển khai. V102 trả **toàn
bộ** yêu cầu nạp buổi APPROVED bằng tín dụng học phí. API không nhận số tiền,
số buổi, học viên hoặc root do client chọn:

- `POST /api/app/moovpass/top-up-requests/{requestId}/pay-with-credit`: người giám hộ có quyền PAY.
- `POST /api/partner/moovpass-topup-requests/{requestId}/pay-with-credit`: chủ trường/chi nhánh, lễ tân, sales hoặc kế toán đúng phạm vi và có quyền xác nhận tiền.

Quyền thu tiền bổ sung chỉ áp cho endpoint thanh toán này, không mở quyền duyệt
nạp buổi cho sales/kế toán. Response gồm `requestId`, `invoiceId`,
`moovPassKeyId`, `sessions`, `amount`, `currencyCode`, `status`.

Giá và số buổi lấy từ bản duyệt đang khoá. Ví dụ 5 buổi, 100,01 USD: trừ đúng
100,01 USD tín dụng cùng học viên/root/tiền tệ, cộng đúng 5 vào tổng và số dư
buổi hiện tại. Số dư âm được cộng tiếp, không xoá nợ. Thẻ phải là Session Pass
chưa thu hồi, đúng nơi bán/học viên, ghi danh ACTIVE và lớp còn nhận học. Thiếu
số dư hoặc dữ liệu giá không hợp lệ thì từ chối toàn bộ.

Sổ tín dụng ghi `TOPUP_APPLICATION`, giữ nguồn doanh thu và người giữ tiền của
mỗi lần cấp. PURCHASE mới có `ref_type=TOPUP_TUITION_CREDIT`, chụp đúng tổng giá
và tiền tệ. Doanh thu MOOVPASS_TOPUP chia theo các nguồn gốc; invoice CONFIRMED
TUITION_CREDIT nối `tuition_credit_topup_id`, không ghi tiền mới hoặc ngân hàng.
Lô này được luồng rút lớp hiện có định giá và hoàn/tín dụng theo nguồn đã ghi.
Giới hạn C2 vẫn còn: nhiều lần nạp dùng nhóm doanh thu theo thẻ, chưa đối chiếu
riêng từng chứng từ nạp trong cùng nhóm.

Gửi lại cùng yêu cầu đã trả tín dụng trả invoice cũ sau khi kiểm quyền, kể cả
thẻ đã chuyển hoặc thu hồi; không cộng buổi/trừ tín dụng lần nữa. Yêu cầu PAID
bằng phương thức khác trả `TOPUP_ALREADY_PAID`. Có **bất kỳ** payment intent
hoặc ảnh chứng từ nào, kể cả CANCELLED/REJECTED, trả
`TOPUP_EXTERNAL_PAYMENT_HISTORY`. Cần đối soát riêng trước; bản này không tự
huỷ link, xoá chứng từ hoặc suy đoán tiền chưa đến.

Khoá request rồi tài khoản tín dụng rồi thẻ. Writer intent/proof cũng khoá
request khi INSERT/UPDATE: một bên quyết toán thì bên còn lại không thể ghi
lịch sử thanh toán cạnh tranh. Online/manual/direct staff top-up cũng khoá thẻ
trước khi đọc số dư, tránh ghi đè buổi khi nhiều yêu cầu cùng nạp. Cấm huỷ toàn
bộ đăng ký qua đường đảo doanh thu cũ khi thẻ có credit top-up; phải rút lớp
qua quyết toán lô. Lỗi ghi sổ/chứng từ/trạng thái làm rollback toàn bộ.

### Schema, tương thích và rollback V102

V102 thêm hai source link nullable trên sổ tín dụng/invoice, mở rộng loại ghi nợ
và không backfill hoặc đổi số dư cũ. Trigger kiểm tổng ghi nợ/chứng từ/lô/số
buổi/tiền tệ/học viên/root/nơi bán và request PAID tại cuối transaction; kiểm
trần nguồn cấp qua mọi loại ghi nợ. Sổ tín dụng trở thành append-only tại DB,
phù hợp writer hiện có chỉ thêm dòng. Chứng từ, snapshot yêu cầu và lô đã quyết
toán không được sửa/xoá, kể cả UPDATE đưa dòng khác vào nguồn đã chốt.

Triển khai schema trước writer. Giữ schema và chứng từ khi rollback; không tự
cộng lại tín dụng hoặc xoá buổi đã mua. Reader số dư cũ vẫn cộng mọi dòng âm,
nhưng writer cũ thiếu bảo vệ huỷ đăng ký và khóa thẻ. Sau khi có credit top-up,
phải giữ writer tương thích cho nạp/rút/huỷ; không lùi nguyên ứng dụng cũ.

### Kiểm chứng V102

Java main/test đã biên dịch toàn bộ; các file sửa tiếp được biên dịch lại.
**259 unit test của 19 lớp qua**, gồm nạp theo giá duyệt, quyền, nguồn tiền,
gửi lặp, nợ buổi và hồi quy các luồng nạp/đăng ký cũ. **102 migration V0–V102,
không V95**, cùng fixture V101/V102 qua PostgreSQL 16.15 single-user trong DB
tạm. SQL kiểm conservation, các loại nguồn cũ, bất biến OLD/NEW, trần nguồn
kết hợp và chặn cả INSERT/UPDATE intent/proof sau quyết toán. Index
CONCURRENTLY cũ được dựng thường ở DB scratch; chưa phải Flyway.

**18 integration test** trong `EnrollmentTransferIT` và `TuitionCreditMigrationIT`
được chọn nhưng chưa chạy assertion: context thất bại khi EmbeddedPostgres mở
socket (`java.net.SocketException: Operation not permitted`). Đã có ca HTTP,
quyền, gửi lặp, rút sau nạp, rollback và hai request cạnh tranh trong source;
chưa có bằng chứng runtime cho các ca này. Gradle cũng chưa khởi động được
trong sandbox. Rà soát độc lập không phát hiện lỗi production; 12/12 tiêu chí
có assertion, 15/15 lỗi thử nghiệm bị phát hiện trong bản sao tạm (11 Java,
4 SQL). Báo cáo [validation.md](../.specs/features/tuition-credit-topup/validation.md)
ghi giới hạn runtime; chưa chốt merge/deploy.

Spec: [tuition-credit-topup/spec.md](../.specs/features/tuition-credit-topup/spec.md).

### Bổ sung tương thích V102 — nạp bằng điểm, ngày 2026-10-23

Luồng `PointMoovPassPayService` cũng cần khoá thẻ. Đã thêm khoá trước khi đọc
số dư, refresh request sau khi lấy khoá và kiểm lại phụ huynh sau refresh.
Request chuyển sang PAID trong lúc chờ không được dùng bản APPROVED cũ trong
JPA cache để trừ điểm; request đổi chủ cũng bị từ chối. Thứ tự request → thẻ
→ ví, giữ công thức điểm, receipt POINTS và cách nạp bù vào nợ buổi hiện có.
Quote vẫn chỉ đọc. Lỗi ví không cộng buổi/ghi receipt.

Main/test Java biên dịch; **302 unit test qua**, gồm 5 ca khóa/ownership/điểm/
receipt/nợ/rollback boundary mới. Rà soát độc lập phát hiện **9/9 lỗi thử
nghiệm** bằng assertion trong bản sao đã biên dịch. **36 integration test**,
gồm các ca MoovPass điểm hiện có, chưa chạy assertion do chặn socket. Chưa
có bằng chứng runtime tranh chấp, HTTP hoặc rollback đầy đủ. Chi tiết trong
[validation.md](../.specs/features/tuition-credit-topup/validation.md#independent-follow-up-point-funded-top-up-locking).

## Tiếp tục C8 — trả chênh lệch chuyển lớp bằng tín dụng, V103

Backend chưa commit/triển khai. Dùng `POST /api/partner/enrollments/transfer`
hiện có với `paymentMethod=TUITION_CREDIT` và `quoteHash` từ bước preview.
Không gửi ngân hàng/tham chiếu; số tiền lấy đúng chênh lệch dương của báo giá.
Phạm vi quản lý ghi danh/ủy quyền giữ nguyên; người gọi phải có quyền xác nhận
thanh toán, kể cả gửi lặp. Chưa có API phụ huynh tự xác nhận chuyển lớp.

Ví dụ còn 8 buổi trị giá 800.000 VND, lớp đích 200.000 VND/buổi: trừ đúng
800.000 VND tín dụng và tạo một invoice CONFIRMED TUITION_CREDIT cho chênh
lệch. Không thu thêm tiền mới. Lô đích giữ 8 buổi với giá trị 1.600.000 VND;
điều khoản ghi danh cũ giữ nguyên. Thiếu tín dụng thì rollback toàn bộ, không
trừ một phần hoặc chuyển lớp trước rồi để nợ.

Nguồn mới `TRANSFER_APPLICATION` dùng `applied_transfer_id`; `transfer_id` cũ
vẫn chỉ việc cấp tín dụng khi chuyển xuống giá thấp. Bộ phân bổ FIFO dùng chung
ngân sách với phiếu học phí và nạp buổi. Nguồn cấp/doanh thu/người giữ tiền của
mỗi khoản được giữ nguyên. Doanh thu đích gồm phần giá trị mang theo và phần
tín dụng áp thêm, không gán tín dụng cho quầy thu tiền. Rút lớp sau chuyển dùng
các lô/doanh thu đích hiện có để hoàn hoặc cấp tín dụng.

Khoá tài khoản tín dụng trước hai lớp theo ID, rồi thẻ và ghi danh. Đọc lại thẻ
đã khoá trước khi tính báo giá, tránh dùng số buổi cũ khi nạp/điểm danh tranh
chấp. Gửi lại quote đã quyết toán trả transfer/invoice cũ, kể cả đã rút lớp;
đổi qua lại tín dụng và tiền thủ công trả `TRANSFER_PAYMENT_MISMATCH`. Kèm bằng
chứng ngân hàng trả `TRANSFER_CREDIT_EVIDENCE_INVALID`; chọn tín dụng cho chênh
lệch không dương trả `TRANSFER_CREDIT_NOT_REQUIRED`.

V103 chỉ thêm source link nullable, mở rộng loại ghi nợ và ràng buộc; không
backfill/sửa tiền cũ. Trigger kiểm receipt/chênh lệch/số tiền áp/học viên/root/
tiền tệ/nơi bán/lô đích, dùng chung trần cấp với charge/top-up. Chứng từ, quote
và lô credit transfer không được sửa/xoá, kể cả UPDATE đưa dòng cũ vào quyết
toán đã chốt. Giá trị lịch sử có phần lẻ VND vẫn được mang nguyên sang lô đích;
chỉ số tiền tín dụng trả thêm phải đúng đơn vị nhỏ nhất.

Rollout schema trước writer. Reader/bộ phân bổ cũ vẫn cộng mọi dòng âm, nhưng
writer cũ chưa hiểu lựa chọn trả chênh lệch bằng tín dụng hoặc chống gửi lặp
khác phương thức. Giữ schema và writer tương thích sau khi phát sinh giao
dịch; không xoá ghi nợ/cộng tín dụng hoặc lùi nguyên ứng dụng cũ.

### Kiểm chứng V103

Toàn bộ Java main/test biên dịch được; **268 unit test/19 lớp qua**. **103
migration V0–V103 (không V95)** và fixture V101/V102/V103 qua PostgreSQL 16.15
single-user ở DB tạm, gồm giữ phần lẻ VND, bảo toàn nguồn, trần dùng chung,
receipt/lô/quote bất biến và hồi quy các settlement cũ. Index CONCURRENTLY cũ
được dựng thường trong DB scratch; chưa thay Flyway.

**24 integration test** được chọn trong `EnrollmentTransferIT` và
`TuitionCreditMigrationIT` đều chưa chạy assertion vì EmbeddedPostgres bị chặn
socket. Ca source có HTTP/quyền/gửi lặp/rút sau chuyển, rollback và tranh chấp
credit transfer với top-up; các bảo đảm này vẫn cần kiểm runtime trên môi
trường cho phép socket. Rà soát độc lập phát hiện 20/20 lỗi thử nghiệm trong
bản sao tạm (13 Java, 7 SQL); chưa chốt merge/deploy.

Spec: [tuition-credit-transfer/spec.md](../.specs/features/tuition-credit-transfer/spec.md).
Rà soát: [validation.md](../.specs/features/tuition-credit-transfer/validation.md).
Hai khoảng trống test đã được vá: nguồn/người giữ tiền sau thay trigger, và
ngân hàng/tham chiếu gửi riêng. Bộ cuối phát hiện đủ cả hai dạng lỗi.

## Contract frontend CREDIT lịch sử — READY, 2026-10-26

Chỉ `SYSTEM_ADMIN`; mọi route dưới đây cần đăng nhập, không mở cho chủ trung tâm. Đây là công cụ đối soát từng khoản,
không có thao tác chuyển hàng loạt. Backend đã có controller, service và kiểm thử integration trong source; contract
chưa được xác nhận bằng HTTP xuyên ứng dụng trong lượt này. Frontend chỉ cho chuyển khi preview hiện tại là `READY`.

- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits?page=0&size=50`: Spring `Page<Review>` với `content`,
  `number`, `size`, `totalElements`, `totalPages`; `page >= 0`, `1 <= size <= 100`. Chỉ lấy `PointTopup.channel=CREDIT`
  thuộc root đã chọn, sắp `topupId` tăng dần. Mỗi `Review` là `{topupId, exitId, studentId, status, reason, points,
  amount, currencyCode, quoteHash}`. Không suy tổng tín dụng học viên từ trang này.
- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}`: preview lại một khoản trước mọi thao tác.
  `status=READY` mới có `quoteHash` và `points`/`amount` có thể chuyển **lần này**. `REVIEW_REQUIRED` có `reason`,
  không cho chuyển; `NO_REMAINING` có `points=0`, `amount=0`; `MIGRATED` là biên nhận gần nhất, không nhất thiết là
  tổng đã chuyển hoặc số dư tín dụng. Với `REVIEW_REQUIRED`, `points`/`amount` là giá trị lần nạp gốc, **không phải**
  phần được phép chuyển. `exitId` và `studentId` có thể `null` ở các trạng thái này.
- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/point-history`: trả `{walletId, accounting,
  reviewHash, reviews}`. `accounting` gồm `{remainingByTopup, reason, entryId, availableAtEntry}`; `reason=null` khi
  dựng lại sổ hoàn tất. `reviews[]` gồm `{debitLedgerId, topupId, points, evidenceRef, actorUserId, createdAt}`.
  Khi `reason=POINT_LOT_ALLOCATION_REQUIRED`, chỉ đối soát `entryId` mơ hồ đầu tiên; `availableAtEntry` là các nguồn
  còn khả dụng tại dòng đó, không phải phân bổ đã được xác nhận.
- `POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/allocation-reviews`: body `{reviewHash,
  evidenceRef, debitLedgerId, portions:[{topupId,points}]}`. Dùng `reviewHash` mới nhất từ `point-history`, `debitLedgerId`
  bằng `accounting.entryId`. `evidenceRef` là tham chiếu chứng từ đã kiểm, tối đa 500 ký tự; tối đa 100 nguồn,
  mỗi `points > 0`, không lặp `topupId`. Tổng điểm phải bằng dòng trừ; backend kiểm nguồn cùng ví/root, số dư tại dòng
  đó và snapshot. Trả `{walletId, reviewHash, accounting, reviews}` mới. API này **chỉ ghi chứng cứ**, chưa chuyển
  điểm hoặc cấp tín dụng. Gửi lại cùng nội dung trả kết quả hiện có; đổi chứng cứ đã ghi bị từ chối.
- `POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/migrate`: body `{quoteHash}` lấy từ preview
  `READY` mới nhất, 64 ký tự hex chữ thường. Không gửi số tiền hoặc điểm từ client. Trả `Review` với `status=MIGRATED`
  khi thành công; backend khoá và kiểm lại sổ trước khi chuyển. Gửi lại cùng quote đã chuyển trả biên nhận cũ;
  `LEGACY_CREDIT_QUOTE_CHANGED` yêu cầu preview lại. Không tự gửi lại khi mất phản hồi hoặc 5xx: tải lại preview và
  lịch sử trước khi cho người vận hành quyết định.
  Từ V113, biên nhận chuyển toàn bộ mới lưu `quoteHash` để từ chối gửi lại bằng hash khác. Biên nhận tạo trước
  V113 không có hash gốc nên vẫn trả trạng thái `MIGRATED` theo top-up; không thể xác minh hash lịch sử bằng suy đoán.
- Lỗi HTTP 400 có `errorCode=LEGACY_CREDIT_REVIEW_REQUIRED` hoặc `LEGACY_CREDIT_QUOTE_CHANGED` khi chuyển;
  `LEGACY_POINT_ALLOCATION_REVIEW` khi chứng cứ sai, đã có, snapshot đổi, hoặc chưa tới dòng cần đối soát.
  Hiển thị `reason`/message để đối soát; không tự sửa hoặc bỏ qua chứng cứ. 403 thiếu role; 404 khi topup không thuộc
  root hoặc không tồn tại. Báo cáo có tham số phân trang sai trả 400.
- Ví dụ: CREDIT gốc 100 điểm trị giá 10,01 USD, đã tiêu có chứng cứ 40 điểm. Preview `READY` có thể cho chuyển
  `points=60`, `amount=6.00`, `currencyCode="USD"`. `MIGRATED` sau đó có thể chỉ thể hiện 60 điểm/6,00 USD;
  không suy rằng toàn bộ 100 điểm đã chuyển.

## Tiếp tục ngày 2026-10-22 — CREDIT lịch sử, V96

Đã thêm `LegacyTuitionCreditService` và API vận hành, chỉ dành cho `SYSTEM_ADMIN`. V95 thuộc nhánh Talent Wallet riêng, không có trên `audit/sprint1-p0`; V96–V98 không phụ thuộc V95. Không chạy chuyển số dư lúc khởi động hoặc tự copy dữ liệu trong migration.

- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits?page=0&size=50`: báo cáo phân trang, tối đa 100 dòng/trang, lọc `CREDIT` đúng root. Trạng thái `READY`, `REVIEW_REQUIRED` (kèm lý do), `MIGRATED`.
- `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}`: xem từng khoản và lấy `quoteHash` khi đủ điều kiện.
- `POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/migrate`, body `{"quoteHash":"<hash từ preview>"}`: kiểm tra lại sau khi khoá lần nạp và đọc mới ví có khoá. Không nhận số tiền, học viên hay mệnh giá từ client. Quote cũ bị từ chối nếu lịch sử/số dư đã đổi; khoản đã chuyển trả kết quả cũ.

Điều kiện chuyển: lần nạp CREDIT/PAID không có thưởng; đúng một dòng TOPUP khớp số điểm; sổ khớp số dư qua từng dòng; đúng một exit WALLET_CREDIT cùng học viên/root và số tiền. Phải có POINT_TOPUP đúng tiền/người giữ tiền và ENROLLMENT_REFUND gốc đủ số tiền, chưa có tín dụng hoặc xử lý nguồn trùng. Tiền tệ lấy bản chụp lần nạp, giữ đủ đơn vị nhỏ nhất, không đọc mệnh giá điểm hiện tại.

**Giới hạn tại V96, trước bản V97 bên dưới:** sổ cũ chỉ lưu lô điểm thưởng, không lưu điểm nạp đã tiêu từ lần nạp nào. Do đó bất kỳ hoạt động trừ điểm nạp sau lúc cấp CREDIT đều vào `PAID_ACTIVITY_REQUIRES_LOT_EVIDENCE`, kể cả tiêu rồi huỷ đơn, hoàn hết, huỷ nạp hoặc số dư được nạp bù. Không suy FIFO lịch sử hay lấy `min(số dư ví, số điểm CREDIT)`. Trừ thưởng riêng không ảnh hưởng; chuyển khoản CREDIT khác đã đối soát cũng không tiêu nguồn này. Các trường hợp thiếu chứng từ, sai tài khoản, sai tiền tệ hoặc sai nguồn có lý do riêng. Chưa có API nhập chứng cứ hay chuyển phần còn lại của lô đã tiêu; mục CREDIT lịch sử vẫn **đang làm**.

Một transaction ghi ba sổ: trừ đúng điểm nạp bằng `CREDIT_MIGRATION`, đảo POINT_TOPUP bằng `POINT_CREDIT_MIGRATION` và cấp `EXIT_CREDIT` theo học viên. Không đảo ENROLLMENT_REFUND lần nữa, không tạo invoice/thu tiền mới, không thay exit hoặc topup lịch sử. Ví đang khoá/chương trình điểm đã tắt vẫn xử lý được. Biên nhận `legacy_tuition_credit_migrations` nối ba bút toán; PK/unique và trigger kiểm tra nguồn, số điểm, số tiền, tiền tệ, học viên, người giữ tiền và actor. Lỗi ghi sổ làm rollback toàn bộ; gửi đồng thời khoá cùng topup/ví. Đây là chuyển doanh thu điểm thành nghĩa vụ tín dụng; tách tiền thu/thực hiện doanh thu trên báo cáo vẫn thuộc C12.

Kiểm chứng bản V96: main/test Java biên dịch bằng dependency cache, **180 unit test qua** (27 ca mới về policy/service/ví, 153 ca hồi quy). **97 migration V0–V96** và fixture V96 qua PostgreSQL 16.15 single-user trong database mới; chỉ mục CONCURRENTLY cũ được dựng thường trong DB scratch. Fixture chặn sai tài khoản/tiền tệ/số tiền/custodian/actor, điểm trừ sai, nguồn đảo sai, topup đã huỷ và biên nhận trùng. SQL offline không thay thế Flyway/JPA/API.

Đã thêm 5 integration test cho HTTP/quyền admin, gửi lặp, rollback, hai yêu cầu đồng thời và fixture SQL. Cả 5 chưa chạy assertion vì Spring context không tạo được EmbeddedPostgres: `java.net.SocketException: Operation not permitted`. Gradle wrapper còn không ghi được lock trong cache read-only. Cần chạy lại ở môi trường cho phép socket/cache ghi trước khi merge:

```bash
bash gradlew test --tests '*LegacyTuitionCredit*' --tests '*TuitionCredit*' \
  --tests '*PointWalletServiceIntegrationTest' --tests '*EnrollmentExitIT'
```

## Tiếp tục ngày 2026-10-22 — phần còn lại có nguồn xác định, V97

`LegacyPaidPointAccounting` dựng lại điểm nạp từ sổ bất biến, kiểm tra từng số dư và giữ nguồn TOPUP. Chỉ phân bổ tự động khi có đúng một nguồn điểm khả dụng tại thời điểm trừ, hoặc thao tác trừ lấy hết mọi nguồn. Không áp FIFO ngược cho dữ liệu cũ.

- REDEEM/REFUND trừ đúng nguồn khi chứng minh được; trừ điểm thưởng riêng không đổi điểm nạp.
- REDEEM_VOID khôi phục đúng nguồn của đơn gốc và đúng số điểm đã trừ. Thiếu đơn gốc, sai số điểm hoặc trả cùng đơn hai lần thì dừng đối soát.
- TOPUP_VOID và CREDIT_MIGRATION chỉ trừ nguồn được chỉ định, không lấy bù từ nguồn khác. Bút toán CREDIT_MIGRATION phải có biên nhận V96/V97 khớp; bút toán mồ côi không được dùng làm chứng cứ.
- Tại V97, nhiều nguồn và chỉ tiêu một phần trả `POINT_LOT_ALLOCATION_REQUIRED`; V98 bên dưới bổ sung API chứng cứ cho trường hợp này. Điều chỉnh điểm nạp vẫn trả `PAID_ADJUSTMENT_REQUIRES_EVIDENCE` và chưa tự phân bổ.

API preview/migrate hiện có giữ đường dẫn và request. `READY.points`/`READY.amount` là phần có thể chuyển lần này. Không còn điểm được xác minh thì `NO_REMAINING`, amount/points bằng 0. Đã có biên nhận và hiện không còn phần để chuyển thì trả `MIGRATED` theo biên nhận gần nhất; đây không phải tổng số dư tín dụng. Số dư theo học viên vẫn đọc từ sổ tín dụng.

Thêm `GET /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/point-history`, chỉ SYSTEM_ADMIN. Response có `walletId` và `accounting`: số điểm còn lại theo topup nếu đủ chứng cứ, hoặc `reason`, `entryId` gây mơ hồ và `availableAtEntry` để đối chiếu chứng từ. Không trả bản phân bổ giả khi dựng lại chưa hoàn tất; kiểm root của cả topup và ví trước khi trả lịch sử.

V97 thêm `legacy_tuition_credit_conversions` với biên nhận theo từng dòng trừ điểm và quoteHash; lần chuyển tiếp giữ nguyên exit/topup lịch sử. Cấp `LEGACY_POINT_CREDIT` dương, liên kết `point_migration_ledger_id`; dùng tín dụng trả học phí vẫn qua bộ phân bổ V94. Trừ điểm, đảo phần POINT_TOPUP tương ứng và cấp tín dụng cùng transaction. Biên nhận V96 tiếp tục dùng nguyên trạng cho khoản chuyển đủ chưa từng tiêu.

Ví dụ: CREDIT 100 điểm có giá trị 10,01 USD, đã tiêu 40 điểm từ nguồn duy nhất. Chuyển 60 điểm còn lại thành 6,00 USD. Sau đó đơn cũ bị huỷ, 40 điểm trả về nguồn cũ; preview mới chuyển tiếp 4,01 USD. Gửi lại quote đầu chỉ trả biên nhận 6,00 USD, không trừ 40 điểm mới về. Tổng tiền qua mọi lần bằng 10,01 USD, tổng điểm không vượt 100. Tiền từng lần bằng phần nguyên theo đơn vị nhỏ nhất của giá trị **tổng điểm đã chuyển**, trừ tổng tiền đã cấp; không làm tròn riêng từng lần rồi mất phần lẻ. Phần dương nhỏ hơn đơn vị tiền tệ trả `POINT_VALUE_BELOW_MINOR_UNIT`, không tự trừ điểm với số tiền 0.

### Tương thích và rollback V97

- Readers: số dư gia đình và bộ phân bổ tín dụng V94 đọc mọi dòng cấp dương, kể cả LEGACY_POINT_CREDIT. Writers: service V97 ghi biên nhận từng phần; lõi ví giữ quyền đổi số dư; luồng V96 giữ biên nhận chuyển đủ.
- Schema chỉ mở rộng cột/bảng/kind. Không sửa hoặc xoá bút toán, exit, topup và biên nhận V96. Unique cho EXIT_CREDIT vẫn giữ; loại cấp từng phần có khoá riêng theo dòng trừ điểm.
- Rollout: dựng V96 rồi V97, kiểm schema/JPA/API và đối soát trước khi gọi migrate trên dữ liệu thật. Đây chưa phải triển khai đã chạy.
- Nếu cần lùi ứng dụng về V96, giữ schema V97 cùng các dòng tín dụng/biên nhận đã ghi. Reader/bộ phân bổ V96 vẫn đọc tiền đã cấp; writer cũ dừng khoản có lịch sử tiêu/chuyển thay vì cấp trùng. Không drop V97 hoặc cộng điểm ngược tự động: tín dụng có thể đã được dùng trả học phí. Sửa giao dịch tiền cần quy trình đối soát riêng.

### Kiểm chứng V97

Main/test Java đã biên dịch bằng dependency cache; **202 unit test qua**, gồm 22 ca mới so với V96. **98 migration V0–V97** qua PostgreSQL 16.15 single-user trong database mới; CONCURRENTLY cũ dựng thành index thường trong DB scratch. Fixture V96/V97 qua: giữ biên nhận V96, chặn chuyển lại khoản V96, giữ cent cuối qua hai lần chuyển, chặn sai tài khoản/nguồn/điểm/tiền và vượt trần gốc. Kiểm SQL này không thay thế Flyway/JPA/API.

Có 10 integration test về API/quyền, gửi lặp, hoàn điểm sau chuyển từng phần, rollback, hai yêu cầu đồng thời và schema V96/V97. Cả 10 không chạy được assertion vì Spring context thất bại khi EmbeddedPostgres mở socket: `java.net.SocketException: Operation not permitted`. Cần chạy lại trong môi trường cho phép socket PostgreSQL trước khi merge/deploy.

```bash
bash gradlew test --tests '*LegacyTuitionCredit*' --tests '*LegacyPaidPointAccountingTest' \
  --tests '*TuitionCredit*' --tests '*PointWalletCreditMigrationTest' \
  --tests '*PointWalletServiceIntegrationTest' --tests '*EnrollmentExitIT'
```

## Tiếp tục ngày 2026-10-22 — chứng cứ phân bổ điểm trộn nguồn, V98

Nhánh thực hiện: `audit/sprint1-p0`. V96/V97 được đưa sang nhánh này tại `9b16082a`; các thay đổi Talent Wallet nằm ở nhánh riêng. V98 chỉ thêm chứng cứ vận hành, không sửa lịch sử tài chính và không tự chuyển số dư lúc khởi động.

`point-history` trả thêm `reviewHash` và danh sách `reviews` có dòng trừ điểm, nguồn topup, số điểm, mã chứng từ, người xác nhận và thời điểm. Khi `accounting.reason=POINT_LOT_ALLOCATION_REQUIRED`, người vận hành đối chiếu chứng từ thật rồi xác nhận phân bổ của **giao dịch mơ hồ đầu tiên**. Phần mềm kiểm tra bảo toàn số điểm và phạm vi tài khoản; người xác nhận chịu trách nhiệm nội dung chứng từ. API lưu tham chiếu `evidenceRef`, không tải hay xác thực nội dung tài liệu bên ngoài.

`POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/allocation-reviews`, chỉ SYSTEM_ADMIN:

```json
{
  "reviewHash": "<64 ký tự hex từ point-history mới nhất>",
  "evidenceRef": "archive/receipt-12345",
  "debitLedgerId": 300,
  "portions": [
    { "topupId": 10, "points": 30 },
    { "topupId": 11, "points": 50 }
  ]
}
```

Trong ví dụ, giao dịch 300 thực trừ 80 điểm nạp; chứng từ xác nhận lấy 30 điểm từ CREDIT 10 và 50 điểm từ lần nạp 11. Tổng phải đúng 80, mỗi phần dương, không trùng nguồn và không vượt số điểm nguồn còn có tại thời điểm trừ. Nguồn phải đã tồn tại trước dòng trừ, thuộc cùng ví/root và khớp TOPUP gốc. Snapshot thay đổi thì mở lại `point-history`; không gửi số tiền hoặc phần tín dụng muốn được cấp.

Một request nhận tối đa 100 nguồn. Nhiều giao dịch mơ hồ được xác nhận lần lượt; response có thể chỉ ra giao dịch tiếp theo còn thiếu chứng cứ. Cần xác nhận hết các giao dịch mơ hồ liên quan trước khi preview có thể cấp quote chuyển. Sổ điểm được kiểm tra toàn bộ chuỗi số dư, kể cả các dòng sau chỗ chưa phân bổ.

Request chỉ ghi `legacy_point_allocation_reviews`, **không đổi số dư điểm, tín dụng hoặc doanh thu**. Gửi lại đúng phân bổ và mã chứng từ trả dữ liệu hiện có, giữ người xác nhận đầu tiên. Thay phân bổ/mã chứng từ đã ghi bị từ chối. Trigger PostgreSQL chặn UPDATE/DELETE, kiểm cùng nguồn/tenant/người xác nhận và kiểm tổng các phần đúng số điểm trừ khi commit; khoá dòng trừ bảo vệ cả người ghi ngoài service. Ghi một phần rồi lỗi sẽ rollback cả nhóm.

Sau khi đối soát, gọi preview/migrate cũ để chuyển tiền qua transaction tài chính V97. Dựng lại sổ dùng phân bổ đã xác nhận thay cho việc đoán FIFO. REDEEM_VOID khôi phục đúng các nguồn trong chứng cứ, không dùng số dư mới để suy ngược. Ví có CREDIT 100 điểm giá 10,01 USD và 100 điểm nạp khác; đơn tiêu 80 điểm được xác nhận lấy 30/50. Lần chuyển đầu chỉ lấy 70 điểm CREDIT, cấp 7,00 USD và còn 50 điểm nạp khác. Khi đơn bị huỷ, 30 điểm CREDIT và 50 điểm nạp khác được trả đúng nguồn; lần chuyển tiếp lấy 30 điểm, cấp 3,01 USD, giữ nguyên 100 điểm của nguồn nạp khác.

### Phạm vi còn lại và rollback V98

- Chỉ nhận chứng cứ cho REDEEM/REFUND trộn nguồn. ADJUST điểm nạp, trả đơn sai số điểm, khoản trừ mồ côi, lịch sử thiếu giá hoặc sai số dư vẫn dừng để đối soát riêng. Chứng cứ không dùng để bỏ qua các kiểm tra tiền tệ/exit/nguồn doanh thu của V96/V97.
- Chưa có thao tác sửa hoặc thu hồi chứng cứ. Phát hiện chứng cứ sai thì dừng chuyển khoản liên quan và đối soát riêng; không sửa sổ cũ hoặc tự cộng lại điểm, vì tín dụng có thể đã được dùng.
- Có thể lùi ứng dụng về V97 trong khi giữ schema/chứng cứ V98. Reader tín dụng vẫn đọc tiền đã cấp; writer V97 không hiểu chứng cứ mới sẽ dừng ở giao dịch trộn nguồn thay vì tự cấp lại. Không drop bảng hoặc xoá biên nhận/tín dụng đã tạo khi rollback.
- C8 vẫn chưa chốt: còn xử lý dữ liệu thật, các trường hợp nêu trên, Q13, thanh toán kết hợp, FE/báo cáo và xác minh integration.

### Đường sửa chứng cứ phân bổ — thiết kế và lát đóng băng

Chứng cứ V98/V110 là bản ghi bất biến. Không UPDATE/DELETE hàng cũ, không sửa
`point_ledger`, biên nhận chuyển hoặc tín dụng đã cấp. Một lần đánh dấu tranh
chấp phải lưu debit, toàn bộ chứng cứ cũ, người thực hiện, thời điểm, lý do và
tham chiếu tài liệu mới. `point-history` phải hiển thị cả bản cũ và trạng thái
tranh chấp; người vận hành không được nhầm chứng cứ cũ còn hiệu lực.

Quy tắc an toàn cho contract kế tiếp:

1. Khi chứng cứ bị tranh chấp, chặn mọi lần chuyển CREDIT mới của **cả ví**.
   Phân bổ của một debit có thể ảnh hưởng nhiều top-up trong cùng ví.
2. Nếu ví chưa từng có biên nhận V96/V97, cho phép ghi bản sửa dạng append-only.
   Dựng lại toàn bộ chuỗi điểm với phân bổ mới; chỉ mở chuyển khi mọi dòng đều
   hợp lệ. Giữ bản cũ để kiểm toán, nhưng replay chỉ dùng bản đang có hiệu lực.
3. Nếu ví đã có biên nhận V96/V97, không tự thay phân bổ hoặc hoàn tín dụng.
   Cần đối soát tác động của tín dụng đã cấp, đã tiêu và doanh thu đã đảo trước
   khi quyết định bút toán bù trừ riêng. Trong thời gian đó giữ chặn chuyển mới.
4. Gửi lặp cùng quyết định phải trả kết quả cũ. Quyết định khác phải dùng hash
   trạng thái mới và ghi lý do mới; không được âm thầm ghi đè người duyệt trước.

Quy tắc thay phân bổ và bút toán bù trừ vẫn là đề xuất. V115 bên dưới chỉ ghi
tranh chấp và chặn chuyển mới; chưa có đường sửa hoặc gỡ tranh chấp.

#### Lát V115: ghi tranh chấp và đóng băng chuyển mới

`V115__legacy_point_allocation_disputes.sql` thêm một biên bản bất biến cho mỗi
ví. Chỉ SYSTEM_ADMIN được gọi
`POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/allocation-disputes`
với `{debitLedgerId, evidenceRef, reason}`. Debit phải có review phân bổ trong
cùng ví. Lưu người ghi, thời điểm, lý do và tham chiếu chứng từ; không sửa
review, điểm, doanh thu hay tín dụng. Gửi lại đúng nội dung trả biên bản cũ;
nội dung khác trả `ALLOCATION_DISPUTE_ALREADY_RECORDED`. Debit chưa có review
trả `ALLOCATION_REVIEW_NOT_FOUND`; thiếu hoặc sai dữ liệu trả
`INVALID_ALLOCATION_DISPUTE`.

Sau khi ví bị đánh dấu, preview trả `REVIEW_REQUIRED` với reason
`LEGACY_CREDIT_DISPUTED`; migrate mới trả lỗi `LEGACY_CREDIT_DISPUTED`. Hai
writer tranh chấp và chuyển dùng cùng thứ tự khoá top-up rồi ví, nên chúng
không vượt qua nhau. Replay của biên nhận đã ghi vẫn trả biên nhận cũ. V115 chưa có
đường gỡ đóng băng hoặc thay phân bổ; cần đối soát theo quy tắc phía trên trước
khi mở bước kế tiếp. Contract này là backend mới, UI chưa nối.

`GET .../{topupId}/point-history` trả thêm `dispute` (NULL nếu chưa tranh chấp),
gồm `walletId`, `debitLedgerId`, `evidenceRef`, `reason`, `actorUserId`,
`createdAt`. Bản cũ trong `reviews` vẫn hiển thị để đối soát. Khi ví bị đóng
băng, POST review phân bổ mới trả `LEGACY_POINT_ALLOCATION_REVIEW` với message
`LEGACY_CREDIT_DISPUTED`; gửi lại review đã ghi đúng nội dung vẫn trả bản cũ.

Gate ngày 2026-10-27 chạy Flyway đủ 124 migration đến V115 và khởi tạo JPA
trên EmbeddedPostgres. `LegacyTuitionCreditIT` 13/13,
`LegacyPointAllocationServiceTest` 13/13 và
`LegacyTuitionCreditServiceTest` 21/21 qua. Các ca này bao phủ quyền
SYSTEM_ADMIN, replay cùng/khác nội dung, GET tranh chấp và chặn chuyển mới.

#### Lát V116: sửa chứng cứ trước khi phát sinh biên nhận

`V116__legacy_point_allocation_corrections.sql` thêm bản sửa append-only cho
debit đang tranh chấp. Chỉ SYSTEM_ADMIN gọi
`POST /api/admin/tenants/{rootId}/legacy-tuition-credits/{topupId}/allocation-corrections`
với `{reviewHash,evidenceRef,reason,portions:[{topupId,points}]}`. Request phải
thay toàn bộ phân bổ của debit. `reviewHash` lấy từ `point-history` hiện tại.

Chỉ ví chưa có bất kỳ biên nhận V96/V97 nào được sửa. Nếu đã có biên nhận,
API trả `ALLOCATION_CORRECTION_REQUIRES_COMPENSATION` và giữ ví đóng băng.
Quy tắc này áp dụng cho mọi top-up trong ví, không chỉ top-up trên URL.

Hiện chưa có user hoặc dữ liệu thật cần bù trừ. Vì vậy không tạo trước cơ chế
số dư tín dụng âm, khoản phải thu hoặc bút toán bù trừ suy đoán. Quy trình vận
hành phải hoàn tất review và correction trước lần cấp tín dụng đầu tiên. Nếu
tương lai phát hiện sai sau khi đã có biên nhận, hệ thống tiếp tục giữ ví đóng
băng và yêu cầu một spec bù trừ dựa trên chứng từ thực tế; không tự thu hồi
tín dụng đã dùng hoặc sửa các sổ cũ.

Bản sửa không đổi hoặc xoá review, dispute, điểm, doanh thu hay tín dụng cũ.
Replay sau đó dùng portions mới cho debit bị tranh chấp. Gửi lại đúng nội dung
trả bản đã lưu; nội dung khác trả `ALLOCATION_CORRECTION_ALREADY_RECORDED`.
Sai snapshot trả `ALLOCATION_SNAPSHOT_CHANGED`; phân bổ không hợp lệ trả
`INVALID_ALLOCATION_CORRECTION`. `point-history` trả thêm `correction` để UI
hiển thị rõ chứng cứ cũ đã bị thay thế. UI chưa nối.

### Kiểm chứng trên nhánh audit

Toàn bộ Java main/test biên dịch bằng dependency cache. **221 unit test qua** (19 ca thêm so với V97). **98 migration hiện có trên `audit/sprint1-p0`, từ V0 đến V98 và không có V95**, cùng fixture V96/V97/V98 qua PostgreSQL 16.15 single-user trong database mới. Các số 97/98 migration ở phần kiểm chứng V96/V97 trước đó bao gồm V95 của cây Talent lúc kiểm tra; lần này kiểm lại đúng nhánh audit. Chỉ mục CONCURRENTLY cũ được dựng thường trong DB scratch; V98 chạy nguyên văn.

Fixture V98 kiểm phân bổ đủ/thiếu/thừa, sai root/ví/nguồn, nguồn chưa tồn tại lúc tiêu, metadata nhóm không khớp, trùng nguồn và cấm sửa/xoá chứng cứ. Unit test kiểm snapshot cũ, gửi lặp, thứ tự đối soát, không đổi sổ tài chính và trả đơn về nguồn đã xác nhận. Bộ chọn **15 integration test** cho HTTP/phân quyền, chứng cứ đồng thời/rollback, chuyển tín dụng và schema không khởi động được context vì `java.net.SocketException: Operation not permitted`; chưa có assertion Spring/API nào chạy. Cần môi trường cho phép socket trước khi merge/deploy.

```bash
bash gradlew test --tests '*LegacyPointAllocation*' --tests '*LegacyTuitionCredit*' \
  --tests '*LegacyPaidPointAccountingTest' --tests '*TuitionCredit*' \
  --tests '*PointWalletCreditMigrationTest' --tests '*PointWalletServiceIntegrationTest'
```

## Kiểm chứng bản lõi V94

Main/test Java biên dịch bằng dependency cache; 153 unit test liên quan qua khi chạy JUnit trực tiếp. 30 Spring/Flyway/API integration test không khởi động được context vì EmbeddedPostgres gặp `java.net.SocketException: Operation not permitted`; chưa có assertion API nào được thực thi. SQL V0–V94 (95 migration) chạy trên PostgreSQL 16.15 single-user trong database mới; index `CONCURRENTLY` của migration cũ được dựng thường trong DB scratch offline. Fixture V94 kiểm tiền lẻ, trần số dư, sai tenant/học viên/tiền tệ/người giữ tiền và chống trùng nguồn. Đây là kiểm SQL/schema/constraint, không thay thế Flyway/JPA/API.

Test tập trung: `TuitionCreditServiceTest`, `TuitionCreditPaymentServiceTest`, `TuitionCreditRevenueTest`, `EnrollmentExitCreditTest`, `SessionLotRefundTest`; API/SQL fixtures: `EnrollmentExitIT`, `EnrollmentTransferIT`, `TuitionCreditMigrationIT`, `PointTopupFlowIT`.

## Giữ tín dụng khi trả online phần còn lại (V119)

### Contract backend `READY` (2026-10-29)

`POST /api/app/tuition-charges/{id}/mixed-payment-intent?parentId=...`
— role `PARENT`, chỉ phụ huynh sở hữu khoản phí hoặc có quyền `PAY`.

Request: `{"creditAmount": 30.00}`. Số tín dụng phải dương, nhỏ hơn tổng
khoản phí, đúng số lẻ của tiền tệ và không vượt tín dụng chưa bị giữ.

Response: `PaymentIntentResponse` hiện có (`intentId`, `checkoutUrl`, `qrCode`)
cho phần tiền còn lại; ví dụ khoản 100.01 USD, giữ 30.00 USD thì cổng thu
70.01 USD.

| Mã lỗi | Khi nào |
| --- | --- |
| `TUITION_ONLINE_CREDIT_AMOUNT` | Số tín dụng không dương, không đúng số lẻ, hoặc không nhỏ hơn tổng khoản phí |
| `TUITION_ONLINE_CREDIT_HOLD_MISMATCH` | Đã có checkout PENDING cho khoản phí với số tín dụng khác |
| `TUITION_CREDIT_INSUFFICIENT` | Tín dụng khả dụng (đã trừ khoản đang giữ) không đủ |
| `TUITION_ONLINE_CREDIT_SETTLEMENT_FAILED` | Hoá đơn không xác nhận được sau khi cổng báo thu tiền; transaction hoàn tác, hold giữ ACTIVE |
| `LEGACY_CREDIT_DISPUTED` | Ví đang đóng băng do tranh chấp (áp dụng cho cả hold) |

### Bất biến

- Một hold ACTIVE chặn mọi đường tiêu tín dụng khác: trả toàn bộ bằng tín
  dụng, trả kết hợp tại quầy, nạp buổi, chuyển lớp và số dư hiển thị đều trừ
  phần đã giữ. Nếu không trừ, phụ huynh có thể vừa mở checkout vừa trả tại
  quầy và tiêu cùng một khoản tín dụng hai lần.
- `tuition_credit_holds` và `tuition_credit_hold_parts` bất biến sau khi tạo;
  chỉ đúng một lần chuyển `ACTIVE` → `CONSUMED`/`RELEASED` kèm `settled_at`.
- Tổng các phần phải bằng số giữ; mỗi phần phải thuộc đúng học viên, root,
  tiền tệ và còn đủ chỗ trong nguồn cấp (đã trừ phần đã tiêu).
- Hold chỉ áp cho intent `TUITION_CHARGE` đang PENDING với `intent.amount +
  hold.amount = charge.total_amount` và cùng hạn dùng với intent.
- Webhook thu đúng số còn lại: ghi `CHARGE_APPLICATION` bất biến, hoá đơn, và
  chuyển intent/hold sang PAID/CONSUMED trong cùng transaction. Sai số tiền,
  hold đã RELEASED hoặc hoá đơn không xác nhận được thì không ghi sổ.
- Intent huỷ/hết hạn: job dọn link gọi `release`, không ghi bút toán nào.

UI chưa nối; mobile/web cần thêm bước chọn số tín dụng trước khi mở checkout.

### Kiểm chứng V119 (2026-10-29)

`bash gradlew --offline test` (phải gọi qua `bash`: `gradlew` trong repo không
có quyền thực thi): **2343 test, 2341 qua, 1 bỏ qua, 1 lỗi** ở
`PointRewardsW6bFlowIT`; ca đó qua khi chạy riêng nên là flaky có sẵn, không
liên quan tín dụng học phí. Flyway áp V119 và JPA khởi tạo qua trên
EmbeddedPostgres.

Test tập trung: `TuitionCreditHoldServiceTest` 4/4 (FIFO sau phần đã tiêu và
hold ACTIVE, replay cùng/khác nội dung, thiếu tín dụng khả dụng),
`TuitionChargeServiceImplTest` 33/33 (thêm 4 ca hold: consume + hoá đơn,
hoá đơn thiếu → rollback, hold RELEASED, provider chưa map),
`TuitionCreditServiceTest` (hold ACTIVE không khả dụng),
`RegistrationPaymentCleanupTest` (release khi huỷ, không đụng intent PAID),
`TuitionCreditMigrationIT` với `v119-fixture.sql` + `v119-assert.sql`.

Chưa kiểm: HTTP checkout/webhook thật, hai intent tranh khoản tín dụng cuối,
thử thiết bị thật. Không tính các ca đó là đã qua.

### Hoá đơn trả kết hợp bằng cổng thanh toán (V120)

Kiểm HTTP thật cho V119 phát hiện V101 chỉ cho hoá đơn trả kết hợp dùng
`CASH`/`BANK_TRANSFER` và bắt `payment_provider IS NULL`. Vì vậy luồng "tín
dụng + phần còn lại qua cổng" **không ghi được hoá đơn**: DB từ chối. Cùng
lúc, `recordRegistrationRevenue` chỉ chấp nhận phần tiền còn lại là tiền mặt/
chuyển khoản, và `MixedCreditEvidence` làm rơi mất `payment_provider`.

`V120__mixed_tuition_online_receipts.sql` mở constraint theo hướng chỉ thêm:
hoá đơn trả kết hợp được dùng `PAYOS`/`VNPAY`/`STRIPE` khi có
`payment_provider`, `payment_reference` (mã giao dịch cổng), không có
`bank_info_snapshot`, và thêm unique index `(payment_provider,
payment_reference)` để một giao dịch cổng không thể settle hai hoá đơn.
Nhánh `CASH`/`BANK_TRANSFER` giữ nguyên điều kiện cũ.

Kèm theo: `MixedCreditEvidence` mang thêm `paymentProvider`;
`hasMixedRemainderEvidence` chấp nhận chứng cứ cổng (provider + reference)
bên cạnh chứng cứ quầy; `custodian_node_id` của hoá đơn đặt về root của học
viên vì V101/V120 yêu cầu người giữ tiền thuộc tenant của học viên, còn
merchant của cổng có thể nằm ở node khác.

Kiểm chứng `TuitionCreditOnlineHoldIT` 5/5 trên HTTP + PostgreSQL thật:
tạo checkout giữ 30.000 trong khoản 100.000, trả toàn bộ bằng tín dụng bị
chặn `TUITION_CREDIT_INSUFFICIENT` (chỉ còn 20.000 khả dụng), replay cùng nội
dung trả lại đúng intent, khác số tín dụng trả
`TUITION_ONLINE_CREDIT_HOLD_MISMATCH`, webhook 70.000 ghi đúng một
`CHARGE_APPLICATION` -30.000 + một hoá đơn và chuyển hold `CONSUMED`, webhook
lặp không ghi thêm, huỷ intent chuyển hold `RELEASED` không ghi sổ, và webhook
đến sau khi hold đã `RELEASED` để charge ở `DUE`.

### Tranh chấp và hết hạn (2026-10-29)

`TuitionCreditHoldRaceIT` buộc hai checkout của cùng một học viên tranh đúng
khoản tín dụng cuối, chạy song song trong hai transaction thật: một bên giữ
được, bên kia nhận `TUITION_CREDIT_INSUFFICIENT` trước khi gọi cổng; chỉ một
hold ACTIVE tồn tại và tổng phần bằng đúng số giữ. Kết quả lặp lại 3/3 lần.

Hold hết hạn **thôi giữ tín dụng ngay** (`activeHeldByCreditEntry` lọc
`expires_at > now`), nên phụ huynh không bị chặn nếu job chưa chạy.
`TuitionCreditHoldExpiryJob` chỉ dọn dòng: chuyển `ACTIVE` quá hạn sang
`RELEASED` với `FOR UPDATE SKIP LOCKED` (không giành row mà webhook đang tiêu),
batch 500, mặc định 5 phút/lần. Job **không** huỷ intent: link đã phát hành vẫn
có thể được trả, và khi đó webhook trả `false` rồi ghi `unapplied_payments`
(`NOT_APPLIED`, hoặc `INTENT_CANCELLED` nếu intent đã huỷ) để kế toán xử lý.

Chưa làm: job hết hạn chưa có test theo lịch (`@Scheduled`) — chỉ test hàm
`releaseExpired` và hành vi của hold; UI chọn tín dụng; công nợ nhiều đợt.

### UI chọn tín dụng (2026-10-29)

Hai app phụ huynh đã nối contract V119. Điều kiện hiện nút: khoản `DUE`, số dư
tín dụng cùng tiền tệ **lớn hơn 0 nhưng nhỏ hơn tổng khoản** (đủ trọn khoản thì
vẫn dùng nút "trả bằng tín dụng" cũ), và còn ít nhất 1 đơn vị tiền tệ cho cổng.

Panel tại chỗ gồm: nhãn hiển thị + ô nhập số (bàn phím số, lọc ký tự, tối đa
đúng số lẻ của tiền tệ), nút "Tối đa", dòng "Còn lại trả online" cập nhật ngay,
lỗi tại ô nhập (`aria-describedby`/`accessibilityLabel`, `role=alert`/live
region), CTA mở link cổng, và nút huỷ. Không đánh dấu đã trả tại client.

Lỗi hiển thị theo mã: `TUITION_ONLINE_CREDIT_AMOUNT` (số không hợp lệ),
`TUITION_CREDIT_INSUFFICIENT` (vượt khả dụng, tải lại),
`TUITION_ONLINE_CREDIT_HOLD_MISMATCH` (đã có link khác, tải lại),
`TUITION_ONLINE_CREDIT_SETTLEMENT_FAILED` và `LEGACY_CREDIT_DISPUTED`
(cần đối soát), còn lại theo `paymentErrorMessage`.

Đã kiểm: `tsc --noEmit`, `eslint`, `next build` (family-web); `tsc` family app
chỉ còn lỗi có sẵn ở `navigation/index.tsx:252`. Browser thật cho family-web:
`npm run verify:tuition-credit-panel` dựng `next start` + mock `/api/**` +
Chromium, **14/14 check** — panel điền sẵn số tối đa, hiện khả dụng cạnh nhãn,
"Còn lại trả online" đổi theo số gõ, số vượt tổng khoản bị chặn tại chỗ và
không gửi request, submit gửi đúng một `POST .../mixed-payment-intent` với
`{creditAmount:30000}` + `parentId`, mở link cổng ở tab mới.

Chưa kiểm: panel trên máy thật/RN, lỗi mạng khi tạo hold. Finding a11y có sẵn
toàn app đã sửa: `--mp-primary #b0d6f7` + chữ trắng chỉ 1.52:1; thêm
`--mp-on-primary #0F172A` (11.7:1) cho chữ trên nền primary và
`--mp-primary-text #1F6FB2` (5.3:1) cho primary làm chữ, dark `#8CC3EE`; harness
đo contrast thật và giữ ≥ 4.5:1 ở cả light/dark.
