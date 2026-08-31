import fs from "node:fs/promises";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const centerFile = path.join(__dirname, "content", "center.mjs");

const updatedCourseCopy = {
  summary:
    "Nắm cách điều hành trung tâm trên MoovPark: mở chi nhánh, quản người dùng chung, theo dõi vận hành, tài chính, thông báo, báo cáo và chất lượng.",
  description:
    "Khoá này dành cho chủ trung tâm hoặc quản lý chuỗi. Nội dung được viết theo cách thực hành: mỗi bài chỉ rõ màn hình cần mở, thông tin cần kiểm, thao tác nên làm và lỗi thường gặp. Một số tính năng như MoovPass, Inbox, Tenant Content hoặc Moov AI chỉ hiện khi tài khoản/gói vận hành được bật.",
};

const lessonUpdates = {
  "why-you-dont-see-classes-menu": {
    practicePath: "/admin",
    content: `## Vì sao bạn không thấy màn Lớp học

Tài khoản chủ trung tâm dùng để nhìn và điều phối cả chuỗi. Vì vậy bạn sẽ thấy các nhóm như Chi nhánh, Giáo viên, Học viên, Nhân sự, Báo cáo, Tài chính, Thông báo và Cài đặt. Những việc hằng ngày như mở lớp, xếp lịch, nhận đăng ký hoặc phân công giáo viên thường nằm ở tài khoản chi nhánh.

Điểm quan trọng là: không thấy menu Lớp học không có nghĩa là tài khoản bị lỗi. MoovPark đang tách hai tầng công việc. Trung tâm giữ dữ liệu gốc, cấp quyền và kiểm soát chất lượng. Chi nhánh xử lý lớp cụ thể: lớp nào học phòng nào, giáo viên nào dạy, học viên nào đăng ký.

### Khi nào dùng bài này

Dùng khi bạn hoặc nhân viên hỏi: "Sao tài khoản chủ trung tâm không có màn Lớp học?". Câu trả lời đúng là kiểm lại vai trò đăng nhập trước, sau đó chuyển sang tài khoản chi nhánh nếu cần thao tác lớp.

### Quy trình thao tác

- Mở trang Tổng quan từ menu chính.
- Rà menu bên trái để xác định đây là tài khoản chủ trung tâm.
- Nếu cần mở lớp, vào tài khoản chi nhánh hoặc cấp tài khoản quản lý cho chi nhánh.
- Không tự tìm đường dẫn lạ để vào màn không thuộc vai trò.

### Lỗi cần tránh

Đừng tạo lớp ở nơi không đúng vai trò chỉ để làm nhanh. Dữ liệu lớp, đăng ký, lịch học và điểm danh cần nằm đúng chi nhánh để báo cáo sau này không bị lệch.`,
  },
  "reading-the-chain-dashboard": {
    practicePath: "/admin",
    content: `## Đọc Tổng quan chuỗi

Tổng quan là màn xem nhanh mỗi ngày. Với tài khoản chủ trung tâm, các con số thường phản ánh phạm vi toàn chuỗi hoặc phạm vi mà tài khoản đang quản lý, không phải một lớp riêng lẻ. Màn này giúp bạn phát hiện vấn đề sớm: chi nhánh nào ít hoạt động, doanh thu có giảm không, điểm danh có bất thường không.

Bạn không nên dùng Tổng quan làm báo cáo cuối cùng. Khi cần số chính thức để họp, tính lương, đối soát tiền hoặc đánh giá chi nhánh, hãy mở màn chi tiết như Báo cáo, Điểm danh, Doanh thu hoặc Hoá đơn.

### Khi nào dùng bài này

Dùng vào đầu ngày hoặc đầu tuần để biết chuỗi đang ổn hay cần kiểm tra sâu. Nếu thấy số tăng giảm bất thường, đừng kết luận ngay; hãy mở màn chi tiết để xem nguồn dữ liệu.

### Quy trình thao tác

- Mở Tổng quan.
- Kiểm bộ lọc thời gian nếu màn hình có.
- Nhìn các nhóm số chính: chi nhánh, học viên, doanh thu, điểm danh hoặc cảnh báo.
- Chọn một số bất thường rồi mở màn chi tiết liên quan để kiểm.

### Ví dụ dễ hiểu

Nếu doanh thu tăng nhưng điểm danh giảm, có thể trung tâm đang thu tiền tốt nhưng lớp học chưa diễn ra đều. Trường hợp này cần kiểm lịch, điểm danh và lớp đang hoạt động, không chỉ nhìn doanh thu.`,
  },
  "opening-a-new-branch": {
    practicePath: "/admin/partners",
    content: `## Mở chi nhánh mới

Mở chi nhánh mới là bước bắt đầu cho một điểm vận hành. Việc này không chỉ là tạo tên chi nhánh. Chi nhánh cần có thông tin cơ bản, trạng thái rõ ràng và người quản lý có thể đăng nhập để vận hành lớp, lịch, đăng ký và học viên.

Trên màn Chi nhánh, bạn có thể xem tổng số chi nhánh, chi nhánh đang hoạt động, chi nhánh chờ xử lý hoặc tạm ngưng. Những số này giúp chủ trung tâm biết chuỗi đang mở rộng thật hay chỉ có dữ liệu nháp.

### Khi nào dùng bài này

Dùng khi trung tâm mở thêm cơ sở, chuyển một cơ sở thử nghiệm thành cơ sở chính thức hoặc cần tạo tài khoản quản lý cho một chi nhánh mới.

### Quy trình thao tác

- Mở Chi nhánh.
- Bấm thêm chi nhánh mới.
- Nhập tên chi nhánh, thông tin liên hệ, địa chỉ và người quản lý nếu form yêu cầu.
- Lưu lại rồi kiểm chi nhánh có xuất hiện trong danh sách.
- Dùng tìm kiếm hoặc bộ lọc trạng thái để kiểm lại.

### Lỗi cần tránh

Đừng xoá chi nhánh đã có học viên, hoá đơn, điểm danh hoặc lịch sử lớp. Nếu một cơ sở ngừng hoạt động, hãy đổi trạng thái và giữ dữ liệu để còn tra cứu.`,
  },
  "delegating-modules-to-branches": {
    practicePath: "/admin/partners",
    content: `## Uỷ quyền từng phần cho chi nhánh

Uỷ quyền nghĩa là cho chi nhánh tự xử lý một phần công việc. Không phải chi nhánh nào cũng cần thấy tất cả menu. Có nơi chỉ cần tự quản học viên và đăng ký; có nơi cần thêm tuyển dụng, tài khoản ngân hàng, báo cáo, chứng chỉ, MoovPass, chuẩn bị bảng lương hoặc thông báo.

Màn Chi nhánh có phần phân quyền cho từng chi nhánh. Khi bật một quyền, tài khoản chi nhánh mới thấy menu tương ứng hoặc được phép thao tác phần đó. Khi tắt quyền, lịch sử cũ vẫn giữ nguyên, nhưng chi nhánh không tiếp tục thao tác mới.

### Khi nào dùng bài này

Dùng khi một chi nhánh xin thêm quyền, khi bạn mở chi nhánh mới, hoặc khi muốn thu hồi bớt quyền vì quy trình thay đổi.

### Quy trình thao tác

- Mở Chi nhánh.
- Chọn chi nhánh cần kiểm.
- Mở phần phân quyền.
- Bật đúng quyền theo công việc thực tế.
- Lưu lại và nhắc chi nhánh tải lại trang hoặc đăng nhập lại.

### Lỗi cần tránh

Đừng cấp quyền theo cảm tính. Với các phần nhạy cảm như tài khoản ngân hàng, bảng lương, chứng chỉ và thông báo, hãy xác định rõ ai chịu trách nhiệm trước khi bật.`,
  },
  "teachers-and-students-belong-to-chain": {
    practicePath: "/admin/teachers",
    content: `## Giáo viên và học viên thuộc chuỗi, không thuộc chi nhánh

Giáo viên và học viên là dữ liệu dùng chung của cả chuỗi. Một giáo viên có thể dạy ở nhiều chi nhánh. Một học viên có thể chuyển lớp, học thử ở cơ sở khác hoặc tham gia nhiều dịch vụ trong cùng hệ thống. Vì vậy MoovPark giữ hồ sơ người ở tầng trung tâm để tránh mất lịch sử.

Nếu mỗi chi nhánh tự tạo lại giáo viên hoặc học viên, hệ thống sẽ xuất hiện hồ sơ trùng. Khi đó điểm danh, chứng chỉ, báo cáo học tập, hoá đơn và lịch sử liên hệ có thể bị chia nhỏ, rất khó đối soát sau này.

### Khi nào dùng bài này

Dùng khi bạn chuẩn bị tạo giáo viên/học viên mới, hoặc khi chi nhánh báo không tìm thấy người trong danh sách.

### Quy trình thao tác

- Mở Giáo viên và tìm bằng tên, số điện thoại hoặc email.
- Mở Học viên và tìm trước khi tạo mới.
- Nếu đã có hồ sơ, dùng hồ sơ đó để phân công, ghi danh hoặc cập nhật thông tin.
- Chỉ tạo mới khi chắc chắn chưa có hồ sơ trùng.

### Lỗi cần tránh

Đừng tạo người mới chỉ vì tìm lần đầu không thấy. Hãy thử nhiều từ khoá, hỏi lại chi nhánh và kiểm thông tin liên hệ trước khi tạo hồ sơ mới.`,
  },
  "six-staff-roles": {
    practicePath: "/admin/staff",
    content: `## Sáu vai trò nhân viên, chọn cái nào

Vai trò nhân viên quyết định người đó thấy menu nào và được thao tác gì. Trong vận hành trung tâm, các vai trò thường gặp gồm lễ tân, học vụ, tư vấn tuyển sinh, kế toán, nhân sự và nhân viên quét cổng. Mỗi vai trò phục vụ một nhóm việc khác nhau.

Chọn vai trò theo công việc hằng ngày, không chọn theo chức danh ngoài đời. Ví dụ người xử lý đăng ký và hỗ trợ phụ huynh nên dùng vai trò lễ tân. Người tạo chương trình, khoá học và lớp nên dùng vai trò học vụ. Người kiểm hoá đơn và gói cước nên dùng vai trò kế toán.

### Khi nào dùng bài này

Dùng khi tạo nhân viên mới, đổi vị trí làm việc hoặc kiểm vì sao một nhân viên không thấy menu cần dùng.

### Quy trình thao tác

- Mở Nhân sự.
- Mở form tạo hoặc sửa nhân viên.
- Chọn vai trò theo việc người đó làm trên MoovPark.
- Lưu lại và yêu cầu nhân viên đăng nhập lại nếu menu chưa cập nhật.

### Lỗi cần tránh

Đừng cấp vai trò cao hơn chỉ để tiện. Người thấy quá nhiều dữ liệu dễ thao tác nhầm, đặc biệt với hoá đơn, lương, chứng chỉ và thông tin học viên.`,
  },
  "recruiting-via-moovpark-channel": {
    practicePath: "/admin/recruitment",
    content: `## Tuyển dụng qua kênh MoovPark

Màn Tuyển dụng giúp trung tâm giữ tin tuyển dụng, hồ sơ ứng viên, lịch phỏng vấn và kết quả xử lý ở một nơi. Đây là cách tránh việc CV nằm rải rác trong email, tin nhắn cá nhân hoặc bảng tính riêng.

Một quy trình tuyển dụng rõ ràng giúp ca sau biết ứng viên đang ở bước nào: mới nhận hồ sơ, đã hẹn phỏng vấn, đang chờ kết quả hay đã trúng tuyển. Khi ứng viên đạt, trung tâm mới chuyển họ thành giáo viên hoặc nhân viên chính thức.

### Khi nào dùng bài này

Dùng khi cần đăng tin tuyển giáo viên/nhân viên, nhận hồ sơ từ kênh tuyển dụng hoặc theo dõi ứng viên đang phỏng vấn.

### Quy trình thao tác

- Mở Tuyển dụng.
- Kiểm danh sách tin tuyển dụng và ứng viên.
- Mở một hồ sơ ứng viên để xem nguồn, trạng thái, lịch phỏng vấn và ghi chú.
- Cập nhật trạng thái sau mỗi lần liên hệ.
- Chỉ tạo tài khoản nhân sự/giáo viên khi đã có quyết định rõ.

### Lỗi cần tránh

Đừng để ứng viên tiềm năng chỉ nằm trong tin nhắn riêng của một người. Khi người đó nghỉ hoặc đổi ca, trung tâm sẽ mất lịch sử tuyển dụng.`,
  },
  "self-authored-training-materials": {
    practicePath: "/admin/academy-tenant",
    content: `## Tự soạn tài liệu đào tạo cho nhân sự

Academy nội bộ là nơi trung tâm tự tạo khoá đào tạo riêng cho nhân sự của mình. Khoá này không phải catalog công khai trên academy.moovpark.com; nó dùng để hướng dẫn quy trình nội bộ như cách tiếp nhận khách, xử lý đăng ký, kiểm hoá đơn, quét cổng hoặc chăm sóc phụ huynh.

Màn Academy nội bộ cho phép tạo khoá, đặt tên, slug, tóm tắt, mô tả, ảnh banner, đối tượng học, chế độ truy cập, cấp độ và trạng thái publish. Trong chi tiết khoá, bạn có thể soạn chương, bài và gắn tài liệu cho nhân viên học.

### Khi nào dùng bài này

Dùng khi một quy trình phải hướng dẫn lặp đi lặp lại, hoặc khi trung tâm muốn onboarding nhân sự mới nhanh hơn.

### Quy trình thao tác

- Mở Academy nội bộ.
- Tạo khoá hoặc sửa khoá hiện có.
- Điền tên, mô tả, ảnh đại diện và đối tượng học.
- Soạn ít nhất một chương và một bài học.
- Kiểm nội dung trước khi bật publish.

### Lỗi cần tránh

Đừng publish khoá chỉ có tên nhưng chưa có bài học rõ ràng. Nhân viên cần biết phải làm gì sau khi mở khoá.`,
  },
  "where-attendance-numbers-come-from": {
    practicePath: "/admin/attendance",
    content: `## Số điểm danh hình thành từ đâu

Số điểm danh không phải là con số nhập tay cuối tháng. Nó được tạo từ từng buổi học, từng học viên và từng trạng thái như có mặt, vắng, đi muộn hoặc xin nghỉ. Khi chủ trung tâm xem báo cáo, hệ thống đang cộng lại các bản ghi gốc này.

Vì vậy nếu số điểm danh lệch, cách xử lý đúng là tìm về buổi học hoặc bản ghi gốc. Không nên sửa bằng bảng tính riêng, vì bảng tính không giải thích được vì sao số trong MoovPark khác số bên ngoài.

### Khi nào dùng bài này

Dùng khi cần kiểm tỉ lệ đi học, tính lương theo buổi, xem chất lượng lớp hoặc giải thích với phụ huynh về lịch sử tham gia.

### Quy trình thao tác

- Mở Điểm danh.
- Chọn khoảng thời gian cần xem.
- Lọc theo chi nhánh, lớp hoặc học viên nếu màn hình có.
- Mở chi tiết để xem trạng thái từng buổi.
- Nếu phát hiện sai, ghi lại ngày học, lớp và người cần kiểm.

### Lỗi cần tránh

Đừng chỉ nhìn tổng số rồi kết luận giáo viên hoặc chi nhánh làm sai. Hãy kiểm bản ghi gốc trước khi phản hồi.`,
  },
  "four-attendance-report-tabs": {
    practicePath: "/admin/attendance",
    content: `## Bốn tab báo cáo điểm danh

Màn Điểm danh có nhiều cách nhìn dữ liệu. Mỗi tab trả lời một câu hỏi khác nhau: hôm nay lớp nào có học, học viên nào vắng nhiều, chi nhánh nào nhập thiếu dữ liệu, hoặc giáo viên nào có buổi cần kiểm.

Thói quen đúng là bắt đầu bằng câu hỏi, rồi mới chọn tab. Nếu bạn muốn xem tình hình trong ngày, hãy dùng tab theo ngày. Nếu muốn kiểm một lớp, hãy lọc theo lớp. Nếu phụ huynh hỏi lịch sử của con, hãy tìm theo học viên.

### Khi nào dùng bài này

Dùng khi bạn thấy số tổng bất thường hoặc cần chuẩn bị số liệu cho họp vận hành.

### Quy trình thao tác

- Mở Điểm danh.
- Bấm lần lượt các tab để hiểu mỗi tab đang nhóm dữ liệu theo gì.
- Chọn bộ lọc thời gian trước.
- Lọc chi nhánh/lớp/học viên theo câu hỏi đang cần trả lời.
- Mở chi tiết thay vì chỉ nhìn tổng.

### Lỗi cần tránh

Đừng dùng một tab để trả lời mọi câu hỏi. Đọc sai góc nhìn sẽ dẫn đến kết luận sai về lớp, giáo viên hoặc chi nhánh.`,
  },
  "where-moovpass-credits-come-from": {
    practicePath: "/admin/moovpass",
    content: `## Lượt MoovPass đến từ đâu

MoovPass là lượt hoặc quyền sử dụng dịch vụ, thường gắn với học viên, phụ huynh, lớp hoặc loại pass. Mục này hiện cho tài khoản thuộc cây vận hành có bật MoovPass, ví dụ tài khoản Hyper hoặc mô hình tổ hợp. Nếu tài khoản của bạn không thấy menu MoovPass, đó có thể là do gói hoặc mô hình chưa bật.

Màn MoovPass hiện là một hub gồm tab Keys và tab Scan History. Tab Keys cho biết mã pass, học viên/phụ huynh, lớp, tổng lượt, lượt còn lại, trạng thái chưa dùng/đã dùng/hết hạn và các thao tác như in lại hoặc nạp thêm.

### Khi nào dùng bài này

Dùng khi cần tạo pass, kiểm số lượt còn lại, in lại mã QR hoặc trả lời phụ huynh về lịch sử dùng MoovPass.

### Quy trình thao tác

- Mở MoovPass.
- Ở tab Keys, tìm theo mã, học viên hoặc phụ huynh.
- Kiểm loại pass, trạng thái, tổng lượt và lượt còn lại.
- Nếu cần, mở in lại QR hoặc nạp thêm cho key phù hợp.
- Qua tab Scan History để đối chiếu lần quét thực tế.

### Lỗi cần tránh

Đừng cộng lượt bằng tay ngoài hệ thống. Lượt còn lại phải khớp với key và lịch sử quét.`,
  },
  "three-common-gate-scan-issues": {
    practicePath: "/admin/moovpass?tab=history",
    content: `## Ba sự cố quét cổng hay gặp

Khi quét cổng bị lỗi, đừng xử lý bằng cảm tính. Lỗi quét thường rơi vào ba nhóm: học viên chưa đủ điều kiện vào lớp, pass hết lượt hoặc hết hạn, hoặc học viên đi sai lớp/sai thời điểm.

Tab Scan History trong MoovPass hoặc màn lịch sử quét giúp bạn xem lần quét diễn ra khi nào, mã nào được quét, trạng thái ra sao và cần chuyển cho bộ phận nào xử lý. Đây là bằng chứng vận hành, không nên bỏ qua.

### Khi nào dùng bài này

Dùng khi nhân viên cổng báo không quét được, phụ huynh nói đã mua pass nhưng không vào được, hoặc chi nhánh cần kiểm lịch sử ra vào.

### Quy trình thao tác

- Mở MoovPass và chuyển sang Scan History.
- Tìm theo mã key, học viên hoặc thời gian quét.
- Xác định lỗi thuộc nhóm đăng ký/thanh toán, hết lượt/hết hạn hay sai lớp/sai ca.
- Chuyển đúng bộ phận: lễ tân kiểm đăng ký, kế toán kiểm tiền, học vụ kiểm lớp/lịch.

### Lỗi cần tránh

Đừng cho qua bằng lời hứa "vào trước tính sau" nếu chưa ghi nhận. Việc này làm lịch sử quét và số lượt bị lệch.`,
  },
  "chain-bank-accounts": {
    practicePath: "/admin/bank-accounts",
    content: `## Tài khoản ngân hàng của chuỗi

Tài khoản ngân hàng là thông tin nơi trung tâm nhận tiền. Mục này khác với Online Payment. Tài khoản ngân hàng giúp hiển thị và đối chiếu thông tin nhận tiền; Online Payment là kết nối cổng thanh toán tự động.

Khi cập nhật tài khoản ngân hàng, hãy kiểm kỹ tên ngân hàng, số tài khoản, tên chủ tài khoản và phạm vi áp dụng. Một lỗi nhỏ ở số tài khoản có thể làm cả ca thu tiền bị lệch hoặc phụ huynh chuyển sai nơi.

### Khi nào dùng bài này

Dùng khi trung tâm đổi tài khoản nhận tiền, thêm tài khoản cho chi nhánh được uỷ quyền, hoặc cần kiểm thông tin đối soát với hoá đơn.

### Quy trình thao tác

- Mở Tài khoản ngân hàng.
- Kiểm danh sách tài khoản và trạng thái đang dùng.
- Mở form thêm hoặc sửa tài khoản.
- Nhập thông tin theo chứng từ ngân hàng.
- Lưu và kiểm lại một lần nữa trước khi thông báo cho phụ huynh/chi nhánh.

### Lỗi cần tránh

Đừng xoá tài khoản cũ nếu nó còn liên quan đến hoá đơn hoặc lịch sử thanh toán. Hãy ngừng dùng hoặc đổi trạng thái nếu cần.`,
  },
  "two-types-of-invoices": {
    practicePath: "/admin/invoices",
    content: `## Hai loại hoá đơn, đừng đọc nhầm

Trong MoovPark có hai nhóm hoá đơn dễ bị nhầm. Nhóm thứ nhất là hoá đơn vận hành với phụ huynh/học viên, ví dụ học phí, đăng ký hoặc MoovPass. Nhóm thứ hai là hoá đơn gói cước nền tảng, tức trung tâm trả tiền để dùng phần mềm.

Màn Hoá đơn dùng cho tiền vận hành hằng ngày. Màn Subscription dùng để xem gói cước, lịch sử mua gói hoặc nâng gói. Khi đối soát, hãy hỏi trước: đây là tiền phụ huynh trả cho trung tâm, hay tiền trung tâm trả cho MoovPark?

### Khi nào dùng bài này

Dùng khi kế toán hoặc quản lý cần kiểm tiền, xuất VAT, giải thích giao dịch hoặc so sánh doanh thu với gói cước.

### Quy trình thao tác

- Mở Hoá đơn để kiểm học phí, đăng ký hoặc MoovPass.
- Mở Subscription để kiểm gói cước nền tảng.
- Đối chiếu người trả tiền, số tiền, thời gian và trạng thái.
- Ghi chú nếu cần người khác xử lý tiếp.

### Lỗi cần tránh

Đừng lấy hoá đơn gói cước để giải thích tiền học phí, và đừng lấy hoá đơn học phí để đối soát tiền trung tâm trả cho nền tảng.`,
  },
  "branch-payroll-preparation-and-root-approval": {
    practicePath: "/admin/payroll",
    content: `## Chi nhánh chuẩn bị dữ liệu lương, trung tâm duyệt và chi

Payroll là nơi quản lý lương nhân sự: lương cơ bản, kỳ lương tháng, các khoản cộng/trừ, đề xuất từ chi nhánh, trạng thái duyệt/chi và phiếu lương PDF. Đây là dữ liệu nhạy cảm nên trung tâm cần kiểm cuối trước khi duyệt.

Chi nhánh có thể chuẩn bị dữ liệu như số buổi, phụ cấp hoặc đề xuất điều chỉnh nếu được phân quyền. Tuy nhiên người duyệt kỳ lương và xác nhận chi trả nên là cấp trung tâm để giữ chuẩn toàn chuỗi.

### Khi nào dùng bài này

Dùng cuối tháng hoặc khi cần kiểm lương giáo viên/nhân viên trước khi chi trả.

### Quy trình thao tác

- Mở Payroll.
- Kiểm danh sách kỳ lương và trạng thái: nháp, khoá, đã duyệt, đã chi.
- Kiểm lương cơ bản của từng nhân viên.
- Mở chi tiết kỳ lương để xem base, allowance, commission, bonus, deduction và net.
- Kiểm đề xuất từ chi nhánh trước khi duyệt.
- Xuất phiếu lương PDF khi cần gửi cho nhân sự.

### Lỗi cần tránh

Đừng duyệt kỳ lương khi điểm danh, phụ cấp hoặc đề xuất chi nhánh còn nghi ngờ. Một lần duyệt sai sẽ kéo theo đối soát rất mệt.`,
  },
  "reading-chainwide-revenue": {
    practicePath: "/admin/revenue",
    content: `## Đọc doanh thu toàn chuỗi

Doanh thu cho biết tiền đang đến từ đâu, theo thời gian nào và từ chi nhánh nào. Với tài khoản chủ trung tâm, màn này dùng để nhìn sức khoẻ tài chính của toàn chuỗi, không chỉ một lớp hoặc một giao dịch đơn lẻ.

Khi đọc doanh thu, đừng chỉ nhìn số lớn hay nhỏ. Hãy so với hoá đơn, đăng ký và điểm danh. Doanh thu tăng nhưng lớp vắng nhiều có thể là dấu hiệu lịch học chưa vận hành tốt. Doanh thu giảm nhưng đăng ký vẫn tăng có thể là dấu hiệu chưa thu tiền đúng quy trình.

### Khi nào dùng bài này

Dùng khi họp tuần/tháng, đánh giá chi nhánh hoặc kiểm xem tiền có khớp với vận hành không.

### Quy trình thao tác

- Mở Doanh thu.
- Chọn khoảng thời gian cần xem.
- Lọc theo chi nhánh nếu màn hình hỗ trợ.
- So sánh doanh thu với hoá đơn và điểm danh.
- Ghi lại chi nhánh hoặc kỳ có số bất thường để kiểm sâu.

### Lỗi cần tránh

Đừng kết luận "chi nhánh tốt" chỉ vì doanh thu cao. Cần xem tiền đó có đi kèm lớp học, học viên và chất lượng vận hành thật không.`,
  },
  "limits-and-upgrades": {
    practicePath: "/admin/subscription",
    content: `## Hạn mức, nâng gói và giới thiệu đối tác

Subscription là nơi xem gói cước của trung tâm, trạng thái sử dụng và các hạn mức đi kèm. Một số tính năng như Banner, Academy nội bộ, Tuyển dụng hoặc số lượng chi nhánh/người dùng có thể phụ thuộc gói hiện tại.

Khi trung tâm chuẩn bị mở rộng, hãy kiểm gói trước. Nếu mở thêm chi nhánh, thêm nhân sự hoặc bật tính năng mới mà chạm hạn mức, hệ thống có thể chặn thao tác. Đây không phải lỗi dữ liệu mà là giới hạn của gói.

### Khi nào dùng bài này

Dùng trước khi mở rộng vận hành, nâng cấp tính năng, hoặc khi nhân viên báo không tạo thêm được dữ liệu.

### Quy trình thao tác

- Mở Subscription.
- Kiểm gói hiện tại và trạng thái thanh toán.
- Xem các hạn mức đang dùng.
- Kiểm lịch sử mua/nâng gói nếu có.
- Nếu cần nâng gói, chuẩn bị thông tin thanh toán trước khi xác nhận.

### Lỗi cần tránh

Đừng cố lách bằng cách tạo dữ liệu tạm hoặc dùng tài khoản khác. Nếu nhu cầu vận hành tăng, hãy nâng gói đúng cách để dữ liệu sạch.`,
  },
  "inbox-where-every-request-lands": {
    practicePath: "/admin/inbox",
    content: `## Hộp tin nhắn: nơi mọi yêu cầu đổ về

Inbox gom các yêu cầu khách gửi từ trang public, ví dụ tư vấn, đặt dịch vụ hoặc đăng ký sự kiện. Mục này chỉ hiện khi tài khoản thuộc mô hình/gói có trang public tương ứng, chẳng hạn tài khoản Hyper hoặc mô hình tổ hợp. Nếu tài khoản CENTER thường không thấy Inbox, đó có thể là đúng theo cấu hình.

Mục tiêu của Inbox là không để thông tin khách nằm rải rác. Người quản lý có thể xem yêu cầu mới, phân loại, giao cho sales, lễ tân hoặc học vụ xử lý, rồi theo dõi trạng thái.

### Khi nào dùng bài này

Dùng khi trung tâm nhận nhiều nguồn liên hệ từ website, sự kiện hoặc form tư vấn.

### Quy trình thao tác

- Mở Inbox nếu tài khoản có menu này.
- Lọc hoặc mở yêu cầu mới.
- Xác định loại yêu cầu: tư vấn, đặt dịch vụ, đăng ký sự kiện hoặc câu hỏi hỗ trợ.
- Ghi chú và chuyển cho người phụ trách.
- Theo dõi lại để chắc yêu cầu không bị bỏ quên.

### Lỗi cần tránh

Đừng trả lời khách trong tin nhắn cá nhân rồi để hệ thống trống. Ca sau sẽ không biết khách đã được xử lý tới đâu.`,
  },
  "banner-and-moov-ai": {
    practicePath: "/admin/banners",
    content: `## Banner và Moov AI

Banner là nội dung truyền thông hiển thị cho người dùng hoặc khách hàng. Moov AI là trợ lý hỗ trợ câu hỏi, gợi ý nội dung hoặc giúp admin xem lại lịch sử chat tuỳ gói/cây vận hành. Banner có thể có ở CENTER; Moov AI có thể chỉ hiện khi tính năng được bật.

Hai mục này đều chạm trực tiếp tới trải nghiệm bên ngoài, nên phải kiểm kỹ trước khi bật. Banner sai ngày giờ, sai ưu đãi hoặc sai hình ảnh sẽ làm phụ huynh hiểu nhầm. AI trả lời thiếu kiểm duyệt cũng có thể tạo kỳ vọng không đúng.

### Khi nào dùng bài này

Dùng khi cần đăng banner mới, kiểm nội dung marketing, thêm câu hỏi gợi ý cho AI hoặc xem lại lịch sử chat để cải thiện câu trả lời.

### Quy trình thao tác

- Mở Banners để kiểm danh sách banner, ảnh, trạng thái và thời gian áp dụng.
- Mở Moov AI nếu tài khoản có menu này.
- Kiểm câu hỏi gợi ý và lịch sử chat.
- Chỉnh nội dung nháp trước khi bật hiển thị.
- Nhờ người khác đọc lại các thông tin nhạy cảm như giá, ngày giờ, điều kiện ưu đãi.

### Lỗi cần tránh

Đừng để AI hoặc banner tự thay bạn chịu trách nhiệm nội dung. Người quản lý vẫn là người kiểm cuối.`,
  },
  "sending-notifications-to-the-right-people": {
    practicePath: "/admin/notifications",
    content: `## Gửi thông báo đúng người

Thông báo là kênh tác động nhanh tới phụ huynh, giáo viên, nhân viên hoặc học viên. Vì vậy lỗi gửi nhầm sẽ gây rối rất nhanh. Trước khi gửi, điều quan trọng nhất là kiểm người nhận: toàn chuỗi, một chi nhánh, một lớp, một nhóm nhân viên hay một nhóm phụ huynh.

Thông báo nên ngắn, rõ việc cần làm và có thời gian cụ thể nếu liên quan lịch học, sự kiện hoặc thanh toán. Nếu nội dung nhạy cảm, hãy dừng trước nút gửi cuối cùng và nhờ người phụ trách kiểm lại.

### Khi nào dùng bài này

Dùng khi cần báo đổi lịch, nhắc thanh toán, thông báo sự kiện, gửi nhắc nhở lớp hoặc cập nhật quy trình cho nhân sự.

### Quy trình thao tác

- Mở Thông báo.
- Chọn đúng nhóm người nhận.
- Viết tiêu đề ngắn và nội dung rõ hành động.
- Kiểm lại chi nhánh/lớp/thời gian.
- Chỉ bấm gửi khi chắc người nhận đúng.

### Lỗi cần tránh

Đừng gửi thông báo toàn chuỗi khi chỉ một lớp bị ảnh hưởng. Gửi nhầm nhóm làm phụ huynh và nhân viên mất niềm tin vào thông báo sau này.`,
  },
  "building-the-report-template": {
    practicePath: "/admin/reports",
    content: `## Dựng mẫu báo cáo học tập

Mẫu báo cáo giúp giáo viên và học vụ ghi nhận tiến bộ học viên theo cùng một cấu trúc. Nếu mỗi người viết một kiểu, phụ huynh sẽ khó hiểu con đang tiến bộ ở đâu và cần hỗ trợ gì tiếp theo.

Ở màn Reports, trung tâm có thể quản lý mẫu hoặc báo cáo học tập tuỳ cấu hình. Một mẫu tốt nên có các phần dễ điền: nhận xét chung, kỹ năng đã đạt, điểm cần cải thiện, đề xuất luyện tập và ghi chú cho phụ huynh.

### Khi nào dùng bài này

Dùng khi trung tâm muốn chuẩn hoá báo cáo cuối buổi, cuối tháng hoặc cuối khoá.

### Quy trình thao tác

- Mở Reports.
- Mở danh sách mẫu hoặc báo cáo hiện có.
- Kiểm tên mẫu, trạng thái publish và nội dung từng phần.
- Tạo hoặc chỉnh mẫu theo ngôn ngữ phụ huynh dễ hiểu.
- Cho giáo viên/học vụ dùng thử trước khi áp dụng rộng.

### Lỗi cần tránh

Đừng tạo mẫu quá dài khiến giáo viên ngại điền. Mẫu tốt là mẫu đủ rõ, dễ dùng và giúp phụ huynh hiểu được hành động tiếp theo.`,
  },
  "course-completion-certificate": {
    practicePath: "/admin/certificates",
    content: `## Chứng chỉ cuối khoá

Chứng chỉ là xác nhận chính thức của trung tâm, nên cần được quản lý ở tầng gốc để giữ đúng logo, mẫu, ngôn ngữ và điều kiện hoàn thành. Trước khi cấp chứng chỉ, cần kiểm đúng học viên, khoá học, lớp, ngày hoàn thành và trạng thái học tập.

Chi nhánh có thể vận hành lớp, nhưng chứng chỉ đại diện cho uy tín toàn trung tâm. Vì vậy nếu chi nhánh cần cấp chứng chỉ mà không có quyền, chủ trung tâm hoặc học vụ nên kiểm và cấp theo mẫu chuẩn.

### Khi nào dùng bài này

Dùng khi học viên hoàn thành khoá, phụ huynh yêu cầu chứng chỉ hoặc trung tâm cần kiểm mẫu chứng chỉ trước khi phát hành.

### Quy trình thao tác

- Mở Certificates.
- Tìm học viên hoặc chứng chỉ cần kiểm.
- Kiểm khoá học, ngày hoàn thành, mẫu chứng chỉ và ngôn ngữ.
- Chỉ cấp khi điều kiện học tập đã đủ.
- Lưu lại lịch sử để sau này tra cứu.

### Lỗi cần tránh

Đừng cấp chứng chỉ chỉ vì phụ huynh hỏi gấp. Một chứng chỉ sai thường khó sửa hơn việc giải thích chậm vài giờ.`,
  },
  "reading-reviews-and-feedback": {
    practicePath: "/admin/reviews",
    content: `## Đọc đánh giá và phản hồi

Đánh giá không chỉ là điểm sao. Nội dung phản hồi cho biết chi nhánh nào đang làm tốt, phần nào phụ huynh chưa hài lòng và vấn đề nên chuyển cho bộ phận nào xử lý. Chủ trung tâm nên đọc phản hồi theo hướng cải thiện vận hành, không chỉ xem điểm cao hay thấp.

Một phản hồi có thể liên quan đến lễ tân, học vụ, giáo viên, kế toán hoặc cơ sở vật chất. Nếu chỉ bấm đã xem mà không phân loại, vấn đề dễ lặp lại ở nhiều lớp hoặc nhiều chi nhánh.

### Khi nào dùng bài này

Dùng hằng tuần hoặc sau sự kiện/khoá học để xem phụ huynh và học viên đang phản hồi gì.

### Quy trình thao tác

- Mở Reviews.
- Lọc theo thời gian hoặc chi nhánh nếu có.
- Mở một phản hồi để đọc nội dung cụ thể.
- Xác định bộ phận cần xử lý.
- Ghi chú hoặc giao việc để theo dõi lại.

### Lỗi cần tránh

Đừng chỉ nhìn điểm số trung bình. Một phản hồi chi tiết có thể chỉ ra lỗi vận hành mà dashboard không thể hiện ngay.`,
  },
};

const { default: course } = await import(`${pathToFileURL(centerFile).href}?t=${Date.now()}`);

course.summary.vi = updatedCourseCopy.summary;
course.description.vi = updatedCourseCopy.description;

for (const chapter of course.chapters) {
  for (const lesson of chapter.lessons) {
    const update = lessonUpdates[lesson.slug];
    if (!update) throw new Error(`Missing CENTER lesson update for ${lesson.slug}`);
    lesson.content.vi = update.content;
    lesson.practicePath = update.practicePath;
  }
}

const viReplacements = new Map([
  [
    "Một số tính năng như MoovPass, Inbox, Tenant Content hoặc Moov AI chỉ hiện khi tài khoản/gói vận hành được bật.",
    "Một số tính năng như MoovPass, Hộp tin nhắn, nội dung giới thiệu trung tâm hoặc Moov AI chỉ hiện khi tài khoản/gói vận hành được bật.",
  ],
  ["Con số hiển thị trên dashboard tài khoản trung tâm là gì?", "Con số hiển thị trên màn Tổng quan của tài khoản trung tâm là gì?"],
  [
    "Quản lý báo cáo chỉ mở màn Báo cáo. Điểm danh là dữ liệu vận hành lớp và backend cô lập theo branch.",
    "Quản lý báo cáo chỉ mở màn Báo cáo. Điểm danh là dữ liệu vận hành lớp và hệ thống tự giới hạn theo đúng chi nhánh.",
  ],
  [
    "Có thể cho branch cấp chứng chỉ mà vẫn giữ quyền thiết kế mẫu ở root.",
    "Có thể cho chi nhánh cấp chứng chỉ mà vẫn giữ quyền thiết kế mẫu ở cấp trung tâm.",
  ],
  ["Root vẫn giữ hợp đồng lương, kỳ lương, duyệt và chi tiền.", "Chủ trung tâm vẫn giữ hợp đồng lương, kỳ lương, quyền duyệt và quyền chi tiền."],
  ["Chỉ tin do root tự đăng", "Chỉ tin do trung tâm tự đăng"],
  [
    "Tin và ứng viên của root cùng toàn bộ chi nhánh trực thuộc",
    "Tin và ứng viên của trung tâm cùng toàn bộ chi nhánh trực thuộc",
  ],
  [
    "Tin neo vào nơi đăng thực tế, còn truy vấn root bao phủ root và các branch con.",
    "Tin được gắn với nơi đăng thực tế; tài khoản trung tâm nhìn được cả trung tâm và các chi nhánh trực thuộc.",
  ],
  [
    "Quyền Tuyển dụng không phải đường vòng để branch tự cấp quyền tài chính.",
    "Quyền Tuyển dụng không phải đường vòng để chi nhánh tự cấp quyền tài chính.",
  ],
  [
    "Cấu hình hiện tại cho Trial một tài khoản để thử luồng thu tiền; backend vẫn chặn khi vượt hạn mức.",
    "Gói Trial hiện cho một tài khoản để thử luồng thu tiền; hệ thống vẫn chặn khi vượt hạn mức.",
  ],
  [
    "Chi nhánh gửi đề xuất thưởng tháng 8 nhưng root chưa tạo kỳ lương tháng 8. Khi root bấm duyệt thì sao?",
    "Chi nhánh gửi đề xuất thưởng tháng 8 nhưng trung tâm chưa tạo kỳ lương tháng 8. Khi chủ trung tâm bấm duyệt thì sao?",
  ],
  ["Kế toán root", "Kế toán ở trung tâm"],
  [
    "Kế toán root có thể chuẩn bị dữ liệu thường ngày, nhưng quyết định duyệt/chi vẫn thuộc chủ trung tâm.",
    "Kế toán ở trung tâm có thể chuẩn bị dữ liệu thường ngày, nhưng quyết định duyệt/chi vẫn thuộc chủ trung tâm.",
  ],
  ["Từng branch có một hạn mức riêng", "Từng chi nhánh có một hạn mức riêng"],
  [
    "Root và các branch trực thuộc dùng chung hạn mức của tenant",
    "Trung tâm và các chi nhánh trực thuộc dùng chung hạn mức của gói",
  ],
  ["Chỉ đếm tài khoản branch", "Chỉ đếm tài khoản chi nhánh"],
  [
    "Uỷ quyền cho nhiều branch không tạo đường vòng để vượt quota gói.",
    "Uỷ quyền cho nhiều chi nhánh không tạo đường vòng để vượt hạn mức gói.",
  ],
  [
    "Đừng chỉ nhìn điểm số trung bình. Một phản hồi chi tiết có thể chỉ ra lỗi vận hành mà dashboard không thể hiện ngay.",
    "Đừng chỉ nhìn điểm số trung bình. Một phản hồi chi tiết có thể chỉ ra lỗi vận hành mà màn Tổng quan không thể hiện ngay.",
  ],
  [
    "Root quản lý mẫu chung; chỉ branch được cấp quyền riêng mới tự quản mẫu",
    "Trung tâm quản lý mẫu chung; chỉ chi nhánh được cấp quyền riêng mới tự quản mẫu",
  ],
  [
    "Branch chỉ có quyền Cấp chứng chỉ nhưng không có quyền Quản lý mẫu sẽ làm được gì?",
    "Chi nhánh chỉ có quyền Cấp chứng chỉ nhưng không có quyền Quản lý mẫu sẽ làm được gì?",
  ],
  ["Sửa được mẫu của root", "Sửa được mẫu của trung tâm"],
  ["Xoá được chứng chỉ của branch khác", "Xoá được chứng chỉ của chi nhánh khác"],
  [
    "UI giới hạn thao tác và backend kiểm tra cả capability lẫn tenant/branch scope.",
    "Giao diện chỉ cho thao tác được phép, và hệ thống kiểm tra đúng quyền cùng phạm vi trung tâm/chi nhánh.",
  ],
  [
    "Khoá này không phải catalog công khai trên academy.moovpark.com;",
    "Khoá này không nằm trong danh mục công khai trên academy.moovpark.com;",
  ],
  [
    "đặt tên, slug, tóm tắt, mô tả, ảnh banner, đối tượng học, chế độ truy cập, cấp độ và trạng thái publish.",
    "đặt tên, đường dẫn ngắn, tóm tắt, mô tả, ảnh đại diện, đối tượng học, chế độ truy cập, cấp độ và trạng thái xuất bản.",
  ],
  ["onboarding nhân sự mới", "hướng dẫn nhân sự mới"],
  ["Đừng publish", "Đừng xuất bản"],
  ["Kiểm nội dung trước khi bật publish.", "Kiểm nội dung trước khi bật trạng thái xuất bản."],
  ["catalog chung", "danh mục chung"],
  ["loại pass", "loại lượt vào cổng"],
  [
    "Màn MoovPass hiện là một hub gồm tab Keys và tab Scan History. Tab Keys cho biết mã pass, học viên/phụ huynh, lớp, tổng lượt, lượt còn lại, trạng thái chưa dùng/đã dùng/hết hạn và các thao tác như in lại hoặc nạp thêm.",
    "Màn MoovPass hiện gồm phần Mã MoovPass và Lịch sử quét. Phần Mã MoovPass cho biết mã vào cổng, học viên/phụ huynh, lớp, tổng lượt, lượt còn lại, trạng thái chưa dùng/đã dùng/hết hạn và các thao tác như in lại hoặc nạp thêm.",
  ],
  ["Tab Scan History trong MoovPass hoặc màn lịch sử quét", "Phần Lịch sử quét trong MoovPass"],
  ["pass hết lượt hoặc hết hạn", "mã MoovPass hết lượt hoặc hết hạn"],
  ["Dùng khi cần tạo pass", "Dùng khi cần tạo mã MoovPass"],
  ["phụ huynh nói đã mua pass", "phụ huynh nói đã mua lượt MoovPass"],
  ["Ở tab Keys", "Ở phần Mã MoovPass"],
  ["key phù hợp", "mã phù hợp"],
  ["tab Scan History", "phần Lịch sử quét"],
  ["khớp với key và lịch sử quét", "khớp với mã MoovPass và lịch sử quét"],
  ["Mở MoovPass và chuyển sang Scan History.", "Mở MoovPass và chuyển sang phần Lịch sử quét."],
  ["Tìm theo mã key", "Tìm theo mã MoovPass"],
  ["Mở Payroll.", "Mở Bảng lương."],
  ["Payroll là nơi quản lý lương nhân sự", "Bảng lương là nơi quản lý lương nhân sự"],
  [
    "Mở chi tiết kỳ lương để xem base, allowance, commission, bonus, deduction và net.",
    "Mở chi tiết kỳ lương để xem lương cơ bản, phụ cấp, hoa hồng, thưởng, khoản trừ và số tiền thực nhận.",
  ],
  ["Màn Subscription dùng để xem gói cước", "Màn Gói cước dùng để xem gói cước"],
  ["Subscription là nơi xem gói cước", "Màn Gói cước là nơi xem gói cước"],
  ["Mở Subscription.", "Mở Gói cước."],
  ["Mở Subscription để kiểm gói cước nền tảng.", "Mở Gói cước để kiểm gói cước nền tảng."],
  ["Inbox gom các yêu cầu", "Hộp tin nhắn gom các yêu cầu"],
  ["Nếu tài khoản CENTER thường không thấy Inbox", "Nếu tài khoản CENTER thường không thấy Hộp tin nhắn"],
  ["Inbox gom những nguồn nào?", "Hộp tin nhắn gom những nguồn nào?"],
  ["Lỗi phổ biến nhất khi dùng Inbox là gì?", "Lỗi phổ biến nhất khi dùng Hộp tin nhắn là gì?"],
  ["Ở màn Reports", "Ở màn Báo cáo"],
  ["Mở Reports.", "Mở Báo cáo."],
  ["trạng thái publish", "trạng thái xuất bản"],
  ["Mở Reviews.", "Mở Đánh giá."],
  ["Mở Certificates.", "Mở Chứng chỉ."],
  ["Quyền cấp chứng chỉ không tự động bao gồm quyền sửa mẫu credential.", "Quyền cấp chứng chỉ không tự động bao gồm quyền sửa mẫu chứng chỉ."],
]);

const replaceVietnameseCopy = (value) => {
  if (Array.isArray(value)) {
    for (const item of value) replaceVietnameseCopy(item);
    return;
  }

  if (!value || typeof value !== "object") return;

  if (typeof value.vi === "string") {
    let updated = value.vi;
    for (const [from, to] of viReplacements) updated = updated.split(from).join(to);
    value.vi = updated;
  }

  for (const item of Object.values(value)) replaceVietnameseCopy(item);
};

replaceVietnameseCopy(course);

const expected = Object.keys(lessonUpdates).sort();
const actual = course.chapters.flatMap((chapter) => chapter.lessons.map((lesson) => lesson.slug)).sort();
if (expected.join("\n") !== actual.join("\n")) {
  throw new Error("CENTER lesson update map does not match course lessons");
}

await fs.writeFile(centerFile, `export default ${JSON.stringify(course, null, 2)};\n`, "utf8");
console.log(`updated ${centerFile}`);
