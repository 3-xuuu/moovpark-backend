# Academy v2 — kế hoạch quay video

Ngày lập: 2026-12-09. Nguồn: `scripts/academy/content/v2/manifest.json` + ngày commit gần nhất của route thực hành.

## Cách đọc

- **RECORD**: bài mới, chưa từng có video.
- **RECORD/TYPE**: bài cũ từng bị emit `ARTICLE`; dù đã có file video, player không phát. Đổi sang `VIDEO` và dán `video_url` (hoặc quay lại nếu không có master).
- **REVIEW**: bài cũ, route nguồn đã đổi sau ngày viết script cũ; xem lại flow trước khi dùng tiếp.
- **KEEP**: route không đổi sau ngày viết script cũ; giữ video nếu master còn.

> Không có DB production trong phiên này nên không đọc được `video_url` thực tế. Cột hành động là kết luận từ mã nguồn, không phải từ file video.
Tổng hợp: **21 bài mới phải quay**, **18 bài OPERATIONS cũ phải đổi type/dán video**, **51 bài cũ nên xem lại flow**, **6 bài giữ nguyên**.


## Quản lý & vận hành MoovPark (operations)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Vì sao bạn không thấy màn Lớp học | VIDEO | `/admin` | 2026-12-08 | **RECORD/TYPE** |
| Mở chi nhánh mới | VIDEO | `/admin/partners` | 2026-10-08 | **RECORD/TYPE** |
| Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh | VIDEO | `/admin/teachers` | 2026-10-08 | **RECORD/TYPE** |
| Sáu vai trò nhân viên, chọn cái nào | VIDEO | `/admin/staff` | 2026-11-27 | **RECORD/TYPE** |
| Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm | VIDEO | `/admin` | 2026-12-08 | **RECORD** |
| Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên | VIDEO | `/admin/classes` | 2026-11-23 | **RECORD** |
| Số điểm danh hình thành từ đâu | VIDEO | `/admin/attendance` | 2026-12-07 | **RECORD/TYPE** |
| Lượt MoovPass đến từ đâu | VIDEO | `/admin/moovpass` | 2026-11-02 | **RECORD/TYPE** |
| Tài khoản ngân hàng của chuỗi | VIDEO | `/admin/bank-accounts` | 2026-10-08 | **RECORD/TYPE** |
| Hai loại hoá đơn, đừng đọc nhầm | VIDEO | `/admin/invoices` | 2026-11-16 | **RECORD/TYPE** |
| Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi | VIDEO | `/admin/payroll` | 2026-10-23 | **RECORD/TYPE** |
| Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận | VIDEO | `/admin/settlements` | 2026-11-03 | **RECORD** |
| Mở ví điểm, quầy POS và xử lý biên lai | VIDEO | `/admin/points` | 2026-12-08 | **RECORD** |
| Hộp tin nhắn: nơi mọi yêu cầu đổ về | VIDEO | `/admin/inbox` | 2026-10-08 | **RECORD/TYPE** |
| Gửi thông báo đúng người | VIDEO | `/admin/notifications` | 2026-11-23 | **RECORD/TYPE** |
| Vận hành sự kiện, quét cổng và chuyển lớp học thử | VIDEO | `/admin/events` | 2026-10-21 | **RECORD** |
| Dựng mẫu báo cáo học tập | VIDEO | `/admin/reports` | 2026-10-17 | **RECORD/TYPE** |
| Hiểu cây tổ hợp và khu | VIDEO | `/admin/partners` | 2026-10-08 | **RECORD/TYPE** |
| Bản đồ phần việc được giao | VIDEO | `/admin/partners` | 2026-10-08 | **RECORD/TYPE** |
| Kiểm soát tài chính và rà soát tháng | VIDEO | `/admin/bank-accounts` | 2026-10-08 | **RECORD/TYPE** |
| Bản đồ giúp khách tìm đúng khu | VIDEO | `/admin/tenant-map` | 2026-10-08 | **RECORD/TYPE** |
| Thiết lập và xuất bản Tenant Page | VIDEO | `/admin/tenant-page` | 2026-11-23 | **RECORD/TYPE** |
| Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu | VIDEO | `/admin/subscription` | 2026-10-22 | **RECORD** |
| Chuyển dữ liệu an toàn và vận hành Moov AI | VIDEO | `/admin/migration` | 2026-11-27 | **RECORD/TYPE** |

## Điều hành chi nhánh (partner)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Tài khoản chi nhánh và phần việc được giao | VIDEO | `/admin` | 2026-12-08 | **REVIEW** |
| Xây chương trình và khóa học | VIDEO | `/admin/programs` | 2026-10-08 | **REVIEW** |
| Mở lớp, phân công và xếp lịch | VIDEO | `/admin/classes` | 2026-11-23 | **REVIEW** |
| Đăng ký, học viên, điểm danh và sự kiện | VIDEO | `/admin/registrations` | 2026-11-05 | **REVIEW** |
| Vận hành quầy: MoovPass, POS, quét cổng và lớp học thử | VIDEO | `/admin/moovpass` | 2026-11-02 | **RECORD** |
| Tài chính, đối soát và chuẩn bị lương nháp | VIDEO | `/admin/revenue` | 2026-11-27 | **REVIEW** |
| Quản lý người và dịch vụ trong đúng phần việc | VIDEO | `/admin/staff` | 2026-11-27 | **REVIEW** |
| Đánh giá và báo cáo chi nhánh | VIDEO | `/admin/reviews` | 2026-10-09 | **REVIEW** |
| Chứng chỉ và kiểm soát cuối tháng | VIDEO | `/admin/certificates` | 2026-11-27 | **REVIEW** |
| Gửi thông báo đúng lớp và duyệt bản dịch | VIDEO | `/admin/notifications` | 2026-11-23 | **RECORD** |

## Dùng Moov Family mỗi ngày (parent)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Kiểm đúng tài khoản gia đình trước khi thao tác | VIDEO | `https://family.moovpark.com/?screen=more` | 2026-11-16 | **REVIEW** |
| Đăng ký lớp và chọn gói học phí | VIDEO | `https://family.moovpark.com/?screen=class-browse` | 2026-11-16 | **REVIEW** |
| Theo dõi lịch học và gửi đơn nghỉ rõ ràng | VIDEO | `https://family.moovpark.com/?screen=schedule&view=week` | 2026-11-30 | **REVIEW** |
| Hỗ trợ con học ở nhà và đọc kết quả đúng cách | VIDEO | `https://family.moovpark.com/?screen=assignments` | 2026-07-01 | **KEEP** |
| Xem ví điểm, tải biên lai và đọc hồ sơ phát triển của con | VIDEO | `https://family.moovpark.com/?screen=wallet` | 2026-10-15 | **RECORD** |
| Học phí, MoovPass và đánh giá | VIDEO | `https://family.moovpark.com/?screen=tuition-payments` | 2026-11-27 | **REVIEW** |
| Chọn đúng kênh khi cần trao đổi với trung tâm | VIDEO | `https://family.moovpark.com/?screen=chat` | 2026-10-13 | **REVIEW** |
| Đọc thông báo và dùng trợ lý AI có kiểm chứng | VIDEO | `https://family.moovpark.com/?screen=home&panel=notifications` | 2026-11-16 | **REVIEW** |
| Đổi hồ sơ, mật khẩu, đồng ý marketing và yêu cầu xoá dữ liệu | VIDEO | `https://family.moovpark.com/?screen=more` | 2026-11-16 | **RECORD** |

## Giáo viên quản lý lớp học (teacher)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Tài khoản, hồ sơ và phạm vi giáo viên | VIDEO | `/profile/edit` | 2026-05-21 | **KEEP** |
| Lịch dạy và điểm danh | VIDEO | `/schedule` | 2026-05-20 | **KEEP** |
| Nội dung dạy và lớp học | VIDEO | `/classes` | 2026-05-20 | **KEEP** |
| Bài tập và chấm điểm | VIDEO | `/assignment/new` | 2026-05-21 | **KEEP** |
| Báo cáo học tập và liên lạc gia đình | VIDEO | `/reports` | 2026-10-16 | **REVIEW** |
| Đọc ví điểm, thưởng điểm cho học viên và dùng không gian coaching | VIDEO | `/wallet` | 2026-05-20 | **RECORD** |
| Đọc và tải Phiếu lương | VIDEO | `/payslip` | 2026-09-08 | **KEEP** |
| Thông báo, HybeLive và an toàn tài khoản | VIDEO | `/` | 2026-11-23 | **REVIEW** |
| Sửa hồ sơ, cài đặt thông báo và bảo vệ tài khoản | VIDEO | `/settings` | 2026-05-22 | **RECORD** |

## Lễ tân vận hành quầy (reception)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Dashboard và nhịp đầu ca | VIDEO | `/admin` | 2026-12-08 | **REVIEW** |
| Hồ sơ, lớp, lịch và gói học phí | VIDEO | `/admin/students` | 2026-12-07 | **REVIEW** |
| Đăng ký và khoản phải thu | VIDEO | `/admin/registrations` | 2026-11-05 | **REVIEW** |
| Giao dịch và chuyển khoản tay | VIDEO | `/admin/transactions` | 2026-11-20 | **REVIEW** |
| MoovPass keys và yêu cầu nạp buổi | VIDEO | `/admin/moovpass` | 2026-11-02 | **REVIEW** |
| Quét tại quầy và xử lý lỗi | VIDEO | `/admin/scan` | 2026-10-08 | **REVIEW** |
| Trừ điểm tại quầy, xử lý học thử và tra cứu lớp–lịch–học phí | VIDEO | `/admin/points/pos` | 2026-12-08 | **RECORD** |
| Guest Orders và Event Registrations | VIDEO | `/admin/inbox` | 2026-10-08 | **REVIEW** |
| Bàn giao, phiếu lương và bảo mật | VIDEO | `/admin/my-payslip` | 2026-10-08 | **REVIEW** |

## Học vụ vận hành chương trình (academic)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Dashboard, phạm vi Học vụ và cây nội dung | VIDEO | `/admin` | 2026-12-08 | **REVIEW** |
| Chương trình, Khóa học, Bài học và tài liệu | VIDEO | `/admin/programs` | 2026-10-08 | **REVIEW** |
| Lớp, Lịch và Tuition Plans chỉ đọc | VIDEO | `/admin/classes` | 2026-11-23 | **REVIEW** |
| Pool giáo viên, ứng tuyển và gán theo chi nhánh | VIDEO | `/admin/teachers` | 2026-10-08 | **REVIEW** |
| Gán giáo viên vào chi nhánh, lớp và lịch; xử lý ngày nghỉ | VIDEO | `/admin/teacher-assignments` | 2026-10-08 | **RECORD** |
| Học viên, trạng thái học tập và import Excel | VIDEO | `/admin/students` | 2026-12-07 | **REVIEW** |
| Giám sát điểm danh và xuất báo cáo | VIDEO | `/admin/attendance` | 2026-12-07 | **REVIEW** |
| Biểu mẫu, báo cáo và quy trình duyệt | VIDEO | `/admin/reports` | 2026-10-17 | **REVIEW** |
| Đánh giá, chứng chỉ và thông báo | VIDEO | `/admin/reviews` | 2026-10-09 | **REVIEW** |
| Theo dõi học thử, cảnh báo nghỉ học và chuẩn bị tái ghi danh | VIDEO | `/admin/trials` | 2026-11-27 | **RECORD** |
| Bàn giao, My Payslip và bảo mật | VIDEO | `/admin/my-payslip` | 2026-10-08 | **REVIEW** |

## Tư vấn tuyển sinh (sales)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Phạm vi SALES và tra cứu để tư vấn | VIDEO | `https://center.moovpark.com/catalog` | 2026-12-08 | **REVIEW** |
| Tra cứu trước khi tư vấn: học viên, lớp, lịch và học phí | VIDEO | `/admin/students` | 2026-12-07 | **RECORD** |
| Từ Consultation trong Inbox thành lead | VIDEO | `/admin/inbox` | 2026-10-08 | **REVIEW** |
| Chăm sóc lead hằng ngày | VIDEO | `https://center.moovpark.com/pipeline` | 2026-12-08 | **REVIEW** |
| Chuyển đổi lead và bàn giao đăng ký | VIDEO | `/admin/registrations` | 2026-11-05 | **REVIEW** |
| Đọc phiếu lương cá nhân và biết việc nào phải chuyển người khác | VIDEO | `/admin/my-payslip` | 2026-10-08 | **RECORD** |
| Ưu tiên công việc và tiện ích cá nhân | VIDEO | `https://center.moovpark.com/dashboard` | 2026-12-08 | **REVIEW** |

## Kế toán thu tiền và bảng lương (accountant)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Phạm vi kế toán và khoản phải thu | VIDEO | `/admin/receivables` | 2026-11-16 | **REVIEW** |
| Đối chiếu giao dịch và chuyển khoản tay | VIDEO | `/admin/transactions` | 2026-11-20 | **REVIEW** |
| Hóa đơn và yêu cầu VAT | VIDEO | `/admin/invoices` | 2026-11-16 | **REVIEW** |
| Đọc doanh thu, tiền giữ hộ và công nợ nội bộ | VIDEO | `/admin/revenue` | 2026-11-27 | **RECORD** |
| Subscription và VAT của gói nền tảng | VIDEO | `/admin/subscription` | 2026-10-22 | **REVIEW** |
| Đối soát ví điểm và kiểm soát người xác nhận tiền | VIDEO | `/admin/points` | 2026-12-08 | **RECORD** |
| Payroll root và đề xuất chi nhánh | VIDEO | `/admin/payroll` | 2026-10-23 | **REVIEW** |
| Phiếu lương cá nhân và bảo mật | VIDEO | `/admin/my-payslip` | 2026-10-08 | **REVIEW** |

## Tuyển dụng và quản lý nhân sự (hr)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Phạm vi HR, Job Post và kênh tuyển dụng | VIDEO | `/admin/recruitment` | 2026-11-27 | **REVIEW** |
| Ứng viên, Kanban, export và phỏng vấn | VIDEO | `/admin/recruitment` | 2026-11-27 | **REVIEW** |
| Hire theo Job Category và giới hạn role | VIDEO | `/admin/recruitment` | 2026-11-27 | **REVIEW** |
| Quản lý Teachers và Staff | VIDEO | `/admin/teachers` | 2026-10-08 | **REVIEW** |
| My Payslip, bảo mật và bàn giao | VIDEO | `/admin/my-payslip` | 2026-10-08 | **REVIEW** |

## Quét cổng và check-in (gate-scanner)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Dashboard, ba chế độ và quét đúng | VIDEO | `https://staff.moovpark.com/` | 2026-12-01 | **REVIEW** |
| History, lỗi mạng và bàn giao tại cổng | VIDEO | `https://staff.moovpark.com/` | 2026-12-01 | **REVIEW** |

## Thu ngân quầy điểm (cashier)

| Bài | Loại | Route | Nguồn đổi cuối | Hành động |
|---|---|---|---|---|
| Một giao dịch chuẩn tại quầy điểm | VIDEO | `/admin/points/pos` | 2026-12-08 | **RECORD** |
| Đối chiếu tiền mặt, biên lai và bảo mật quầy | VIDEO | `/admin/transactions?tab=shift` | 2026-11-20 | **RECORD** |

