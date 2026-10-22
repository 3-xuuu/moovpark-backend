# C8 — Tín dụng học phí riêng

Bản backend ngày 2026-10-22, commit `d1642426`, nhánh `audit/sprint1-p0`, migration V94 nối nền V93. Trạng thái: **đang làm**, đã có phần lõi backend. Thứ tự làm tiếp được theo dõi tại [kế hoạch audit, mục 7](BUSINESS_AUDIT_2026-10-19.md#kế-hoạch-tiếp-theo-sau-c8v94).

## Đã nối

- Rút lớp chọn `TUITION_CREDIT` ghi tiền vào `tuition_credit_ledger` của học viên, đúng tiền tệ và đơn vị nhỏ nhất. Request cũ `WALLET_CREDIT` được chuẩn hoá thành `TUITION_CREDIT`; response và bản ghi mới dùng tên mới. Không tạo ví, điểm, `POINT_TOPUP` hay hoá đơn thu tiền mới. Không cần phụ huynh chính, chương trình điểm hoặc gói có ví.
- Huỷ lớp tự ghi tín dụng 100% giá trị lô chưa học vào sổ này. Lịch sử lô thiếu chứng từ vẫn phải đối soát trước khi trả giá trị. Luồng huỷ lớp hiện vẫn xử lý từng học viên và trả `failures`.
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

## Còn phải làm trước khi chốt C8/A5-02

1. Đối soát và chuyển `PointTopup.channel=CREDIT` lịch sử. V94 **không tự copy**: cần kiểm tra exit gốc, học viên, lô điểm còn lại, phần đã tiêu/hoàn/huỷ và các bút toán bù. Chỉ khi xác nhận được phần nghĩa vụ còn lại mới trừ điểm, đảo phần `POINT_TOPUP` tương ứng và ghi tín dụng trong cùng transaction. Copy nguyên amount sẽ cấp lại phần đã tiêu và vẫn để điểm cũ dùng được.
2. Thanh toán kết hợp tín dụng + tiền mới, áp một phần, học phí nạp thêm buổi và chênh lệch chuyển lớp chưa hỗ trợ. Bản này chỉ dùng tín dụng trả đủ một `TuitionCharge`.
3. Q13: cho phụ huynh chọn chuyển lớp hoặc hoàn ngoài hệ thống khi trung tâm huỷ lớp; chưa có luồng lựa chọn này. Hiện hành vẫn tự cấp tín dụng. Chưa thay quy trình đóng lớp trước khi xử lý từng học viên; lớp còn lỗi vẫn có thể đã đóng.
4. FE cần nút thanh toán bằng tín dụng và tên kết quả mới; dữ liệu lịch sử vẫn giữ `WALLET_CREDIT`. Báo cáo thu tiền phải phân biệt invoice `TUITION_CREDIT` với tiền thu mới; các báo cáo tổng invoice cũ cần được nối trong A2-07/C12.
5. Chạy Flyway/JPA/HTTP và tranh chấp thanh toán trên môi trường cho phép socket trước khi merge/deploy.

## Kiểm chứng

Main/test Java biên dịch bằng dependency cache; 153 unit test liên quan qua khi chạy JUnit trực tiếp. 30 Spring/Flyway/API integration test không khởi động được context vì EmbeddedPostgres gặp `java.net.SocketException: Operation not permitted`; chưa có assertion API nào được thực thi. SQL V0–V94 (95 migration) chạy trên PostgreSQL 16.15 single-user trong database mới; index `CONCURRENTLY` của migration cũ được dựng thường trong DB scratch offline. Fixture V94 kiểm tiền lẻ, trần số dư, sai tenant/học viên/tiền tệ/người giữ tiền và chống trùng nguồn. Đây là kiểm SQL/schema/constraint, không thay thế Flyway/JPA/API.

Test tập trung: `TuitionCreditServiceTest`, `TuitionCreditPaymentServiceTest`, `TuitionCreditRevenueTest`, `EnrollmentExitCreditTest`, `SessionLotRefundTest`; API/SQL fixtures: `EnrollmentExitIT`, `EnrollmentTransferIT`, `TuitionCreditMigrationIT`, `PointTopupFlowIT`.
