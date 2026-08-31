// Kịch bản thao tác Partner được tách khỏi nội dung bài học để mỗi cảnh quay
// bám đúng UI thật. Thời lượng mỗi timeline phải khớp targetSec trong
// partner-groups.mjs; generator sẽ kiểm tra và dừng nếu lệch.

export const partnerVideoNotes = {
  "partner-account-scope-and-delegation": {
    account: "Quay hai trạng thái: PARTNER cơ bản dưới CENTER Professional và PARTNER đã được giao thêm quyền dưới COMPLEX hoặc CENTER Hyper License.",
    prep: [
      "Hai tài khoản cùng dùng dữ liệu demo, không có thông tin khách hàng thật.",
      "Tài khoản cơ bản có lớp, đăng ký chờ xử lý và doanh thu trong tháng để Dashboard có số liệu.",
      "Tài khoản mở rộng đã được giao các quyền dùng ở video 4–8.",
    ],
    timeline: [
      { from: 0, to: 30, screen: "/admin", action: "Hiện tiêu đề, đăng nhập tài khoản PARTNER cơ bản và giữ toàn màn hình Dashboard.", narration: "Tài khoản Chi nhánh chỉ làm việc trong phạm vi của chính chi nhánh. Menu nhìn thấy phụ thuộc phần việc được Trung tâm hoặc Tổ hợp giao; thiếu một menu chưa chắc là lỗi hệ thống.", result: "Dashboard đúng tên chi nhánh." },
      { from: 30, to: 120, screen: "/admin", action: "Chỉ lần lượt các thẻ học viên đang hoạt động, giáo viên đang hoạt động, đăng ký chờ xử lý và doanh thu tháng.", narration: "Đầu ngày, hãy đọc bốn nhóm số liệu đang có trên Dashboard: học viên, giáo viên, đăng ký chờ xử lý và doanh thu tháng. Dashboard Partner không có bộ lọc ngày; đây là ảnh chụp nhanh hiện tại của chi nhánh.", result: "Bốn thẻ KPI hiển thị rõ số demo." },
      { from: 120, to: 210, screen: "Thanh menu", action: "Mở menu tài khoản cơ bản, sau đó chuyển sang tài khoản đã được giao thêm quyền để so sánh.", narration: "Nhóm vận hành cơ bản gồm Chương trình, Khóa học, Lớp học, Lịch học, Đăng ký, Doanh thu, Hóa đơn, Điểm danh và Đánh giá. Những mục như Học viên, Nhân sự, Tuyển dụng, Ngân hàng, Lương nháp, Báo cáo, Chứng chỉ, MoovPass và Thông báo chỉ xuất hiện khi được giao đúng quyền.", result: "Nhìn rõ menu trước và sau khi giao quyền." },
      { from: 210, to: 270, screen: "/admin/settings, /admin/translation-review", action: "Mở Cài đặt rồi Duyệt bản dịch; chỉ phạm vi dữ liệu của chi nhánh, không sửa dữ liệu demo.", narration: "Cài đặt và Duyệt bản dịch là các phần vận hành sẵn có của Partner. Chỉ chỉnh nội dung thuộc chi nhánh mình và bàn giao khi gặp dữ liệu ngoài phạm vi.", result: "Hai trang mở được bằng tài khoản Partner." },
      { from: 270, to: 330, screen: "/admin", action: "Hiện checklist phủ trên video: Đúng chi nhánh → Đúng dữ liệu → Đúng quyền → Ghi việc bàn giao.", narration: "Trước khi bấm một thao tác, kiểm đúng chi nhánh, đúng bản ghi và đúng quyền. Nếu không thấy chức năng cần dùng, ghi mã bản ghi, vấn đề và bước cần xử lý rồi chuyển người phụ trách; không tìm đường vòng bằng URL.", result: "Checklist bốn bước dễ đọc." },
    ],
  },

  "partner-programs-and-courses": {
    account: "PARTNER cơ bản; không cần capability mở rộng.",
    prep: ["Tên, mô tả và một ảnh bìa demo cho Chương trình.", "Tên Khóa học, số bài dự kiến, cấp độ và một file nguồn hợp lệ nếu muốn minh họa upload."],
    timeline: [
      { from: 0, to: 25, screen: "/admin/programs", action: "Hiện tiêu đề, tìm tên Chương trình demo để chắc chưa tồn tại.", narration: "Video này tạo một Chương trình rồi tạo Khóa học nằm trong Chương trình đó. Luôn tìm trước để tránh dữ liệu trùng.", result: "Danh sách không có bản ghi trùng tên." },
      { from: 25, to: 140, screen: "/admin/programs", action: "Bấm Tạo cấp chương trình; nhập Tên chương trình, Mô tả chi tiết, chọn Program Cover Image nếu có; bấm Lưu.", narration: "Chương trình có tên, mô tả và ảnh bìa. Đặt tên ngắn, mô tả rõ đối tượng hoặc mục tiêu; ảnh bìa là tùy chọn. Kiểm lại rồi lưu và chờ bản ghi xuất hiện trong danh sách.", result: "Chương trình mới được lưu thành công." },
      { from: 140, to: 275, screen: "/admin/courses", action: "Từ Chương trình vừa tạo bấm Cấu hình Khóa học; bấm Thiết kế Module khóa mới; kiểm Thuộc chương trình, nhập Tên khóa học, Định mức bài học, Mã Level tham chiếu và chọn Tài liệu Giáo trình nếu có; bấm Xuất bản khóa.", narration: "Biểu mẫu Khóa học gồm Chương trình chứa khóa, tên khóa, số bài dự kiến, cấp độ và file tài liệu nguồn tùy chọn. Màn này không có mô tả khóa hoặc trạng thái nháp riêng; nút Xuất bản khóa thực hiện lưu khóa học.", result: "Khóa học nằm đúng Chương trình." },
      { from: 275, to: 300, screen: "/admin/courses", action: "Lọc theo Chương trình, chỉ Khóa học vừa tạo và hiện checklist các trường.", narration: "Chốt lại: đúng Chương trình, tên khóa dễ hiểu, số bài và cấp độ đúng quy ước. Chỉ chuyển sang mở lớp sau khi Khóa học xuất hiện đúng trong danh sách.", result: "Checklist và quan hệ Chương trình–Khóa học rõ ràng." },
    ],
  },

  "partner-classes-teachers-and-schedules": {
    account: "PARTNER cơ bản; giáo viên phải có trong pool và đã được gán vào chi nhánh.",
    prep: ["Một giáo viên demo chưa được gán và một giáo viên đã được gán.", "Tên lớp, sức chứa, số buổi, ghi chú và khung giờ demo; chuẩn bị thêm một lịch trùng để minh họa cảnh báo."],
    timeline: [
      { from: 0, to: 30, screen: "/admin/teacher-assignments", action: "Hiện tiêu đề và chọn đúng chi nhánh trên màn Phân công Giáo viên.", narration: "Trước khi mở lớp, giáo viên phải được gán vào đúng chi nhánh. Nếu không thấy giáo viên trong biểu mẫu Lớp, quay lại kiểm bước này.", result: "Đúng chi nhánh đang được chọn." },
      { from: 30, to: 120, screen: "/admin/teacher-assignments", action: "Tìm giáo viên theo tên hoặc email; bấm Gán vào khu vực và chờ trạng thái Đã gán.", narration: "Đối chiếu email để tránh nhầm người, rồi bấm Gán vào khu vực. Việc này cho phép giáo viên xuất hiện trong danh sách chọn của Lớp tại chi nhánh.", result: "Giáo viên có trạng thái đang dạy tại khu vực." },
      { from: 120, to: 240, screen: "/admin/classes", action: "Bấm Mở Lớp Mới; nhập Mã lớp/Tên lớp, Sĩ số tối đa, Số buổi học, chọn Giáo viên chủ nhiệm, nhập Ghi chú nội bộ; bấm Hoàn tất Mở Lớp.", narration: "Biểu mẫu Lớp chỉ yêu cầu tên lớp, sức chứa, số buổi, giáo viên chủ nhiệm và ghi chú. Không chọn Khóa học ở bước này; Khóa học và Bài học được gắn khi xếp lịch.", result: "Lớp mới xuất hiện đúng tên và giáo viên." },
      { from: 240, to: 335, screen: "/admin/schedules", action: "Tại lớp mới bấm Xếp Lịch; tạo lịch hàng tuần, chọn khoảng ngày, lớp, thứ, giờ, Chương trình, Khóa học và Bài học; xem trước số buổi.", narration: "Ở bước Lịch học, chọn ngày giờ và nội dung sẽ dạy. Xem trước số buổi phải khớp kế hoạch. Nếu hệ thống báo trùng lớp hoặc trùng giáo viên, đổi giờ hoặc đổi giáo viên rồi xem trước lại.", result: "Bản xem trước không còn cảnh báo trùng." },
      { from: 335, to: 360, screen: "/admin/schedules", action: "Bấm Tạo Thời Khóa Biểu, lọc lại lớp vừa tạo và giữ kết quả.", narration: "Chỉ lưu khi tên lớp, giáo viên, thời gian và nội dung đều đúng. Sau khi lưu, lọc lại lịch của lớp để xác nhận lần cuối.", result: "Lịch mới hiển thị đúng lớp và thời gian." },
    ],
  },

  "partner-registrations-students-attendance-and-events": {
    account: "Dùng PARTNER dưới COMPLEX hoặc CENTER Hyper License, có MANAGE_STUDENTS; chỉ cây này mới hiện Sự kiện.",
    prep: ["Một đăng ký chờ xử lý có chứng từ demo và một đăng ký cần từ chối.", "Một học viên demo, một buổi học có dữ liệu điểm danh và một sự kiện có người đăng ký."],
    timeline: [
      { from: 0, to: 30, screen: "/admin/registrations", action: "Hiện tiêu đề, chỉ nhãn tài khoản quay và bộ lọc trạng thái.", narration: "Đăng ký và Điểm danh là nghiệp vụ cơ bản. Học viên cần quyền Quản lý học viên; Sự kiện chỉ hiện với Partner nằm dưới Tổ hợp hoặc Trung tâm Hyper License.", result: "Điều kiện tài khoản được ghi rõ trên hình." },
      { from: 30, to: 140, screen: "/admin/registrations", action: "Lọc đăng ký chờ xử lý; mở một dòng, đối chiếu học viên, lớp, số tiền và chứng từ; xác nhận hoặc từ chối trên dữ liệu demo.", narration: "Trước khi xác nhận, đối chiếu đúng học viên, lớp, số tiền, chứng từ và trạng thái. Nếu chứng từ chưa đủ, không tự đoán; ghi lý do rõ khi từ chối hoặc chuyển người đối soát.", result: "Trạng thái đăng ký thay đổi đúng thao tác." },
      { from: 140, to: 230, screen: "/admin/students", action: "Tìm học viên theo tên hoặc thông tin liên hệ; mở hồ sơ, cập nhật một trường demo đã xác minh rồi lưu.", narration: "Tìm hồ sơ cũ trước khi tạo mới để tránh trùng lịch sử học và thanh toán. Chỉ cập nhật thông tin đã được xác minh; menu này không hiện nếu chi nhánh chưa được giao quyền Quản lý học viên.", result: "Hồ sơ đúng người và cập nhật thành công." },
      { from: 230, to: 320, screen: "/admin/attendance", action: "Chọn khoảng ngày và lớp; xem Tổng quan, Học viên, Lớp, Giáo viên; xuất file nếu cần.", narration: "Điểm danh dùng để kiểm việc học viên có tham gia buổi học thật. Chọn đúng khoảng ngày và lớp, rồi đọc số có mặt, vắng và cảnh báo; file xuất sẽ theo bộ lọc đang chọn.", result: "Dữ liệu điểm danh đúng lớp demo." },
      { from: 320, to: 395, screen: "/admin/events", action: "Mở Sự kiện, chỉ một sự kiện demo, danh sách người đăng ký, trạng thái và bước tiếp theo; không tạo dữ liệu mới.", narration: "Phần Sự kiện chỉ quay bằng Partner thuộc cây Tổ hợp hoặc Hyper License. Theo dõi tên sự kiện, người đăng ký, trạng thái và việc cần làm tiếp. Partner dưới Center Professional bình thường sẽ không thấy menu này.", result: "Sự kiện và người đăng ký hiển thị rõ." },
      { from: 395, to: 420, screen: "/admin/registrations", action: "Hiện checklist: Đăng ký đúng → Hồ sơ không trùng → Điểm danh có căn cứ → Sự kiện đúng cây tài khoản.", narration: "Bốn điểm cần nhớ là đăng ký đúng, hồ sơ không trùng, điểm danh có căn cứ và chỉ dùng Sự kiện khi tài khoản thực sự được mở chức năng.", result: "Checklist cuối video." },
    ],
  },

  "partner-finance-and-reconciliation": {
    account: "PARTNER được giao MANAGE_BANK_ACCOUNTS và PREPARE_BRANCH_PAYROLL; Doanh thu và Hóa đơn là menu cơ bản.",
    prep: ["Một giao dịch và hóa đơn có chứng từ demo; một khoản lệch số.", "Một tài khoản ngân hàng demo và kỳ lương chưa chốt để chuẩn bị bản nháp."],
    timeline: [
      { from: 0, to: 25, screen: "/admin/revenue", action: "Hiện tiêu đề và bộ lọc doanh thu của chi nhánh.", narration: "Tài chính chi nhánh phải dựa trên giao dịch và chứng từ. Video này đi từ Doanh thu, Hóa đơn tới Ngân hàng và Chuẩn bị bảng lương.", result: "Trang Doanh thu tải xong." },
      { from: 25, to: 120, screen: "/admin/revenue", action: "Chọn khoảng dữ liệu phù hợp, mở một giao dịch và đối chiếu số tiền, học viên hoặc lớp, chứng từ và trạng thái.", narration: "Đối chiếu từng khoản với chứng từ và đúng học viên hoặc lớp liên quan. Khi có lệch số, ghi nhận chênh lệch và chuyển người xác nhận; không sửa số theo cảm giác.", result: "Một giao dịch có đủ thông tin đối chiếu." },
      { from: 120, to: 215, screen: "/admin/invoices", action: "Lọc hóa đơn, mở chi tiết và đối chiếu số tiền, trạng thái, người thanh toán và chứng từ.", narration: "Hóa đơn cho biết nghĩa vụ thanh toán và trạng thái xử lý. Đọc cùng Doanh thu để biết khoản nào đã khớp, khoản nào còn thiếu chứng từ hoặc cần theo dõi.", result: "Hóa đơn demo và trạng thái rõ ràng." },
      { from: 215, to: 300, screen: "/admin/bank-accounts", action: "Mở danh sách tài khoản ngân hàng, đối chiếu chủ tài khoản và trạng thái; không sửa dữ liệu thật.", narration: "Tài khoản Ngân hàng chỉ hiện khi có quyền Quản lý tài khoản ngân hàng. Trước khi thay đổi, kiểm đúng chủ tài khoản, số tài khoản và phạm vi nhận tiền của chi nhánh.", result: "Tài khoản ngân hàng demo hợp lệ." },
      { from: 300, to: 395, screen: "/admin/payroll-prepare", action: "Mở kỳ lương nháp, kiểm dữ liệu công hoặc buổi dạy và chuẩn bị bản nháp; dừng trước bước duyệt cuối.", narration: "Chuẩn bị bảng lương là tổng hợp dữ liệu nháp, không phải quyền duyệt lương cuối cùng. Kiểm dữ liệu, ghi chú điểm còn thiếu và gửi người có quyền duyệt.", result: "Bản lương ở trạng thái nháp hoặc chờ duyệt." },
      { from: 395, to: 420, screen: "/admin/revenue", action: "Hiện checklist: Giao dịch → Chứng từ → Hóa đơn → Lương nháp → Người duyệt.", narration: "Chốt lại: tiền phải có chứng từ, sai lệch phải có người xác nhận và Partner chỉ chuẩn bị lương khi được giao quyền.", result: "Checklist cuối video." },
    ],
  },

  "partner-delegated-people-and-services": {
    account: "PARTNER được giao MANAGE_STAFF, MANAGE_RECRUITMENT, MANAGE_MOOVPASS và MANAGE_NOTIFICATIONS.",
    prep: ["Một nhân sự demo, một ứng viên demo, một học viên có MoovPass và một thông báo nháp.", "Có thể dùng Partner dưới Center Professional: MoovPass vẫn mở nếu được giao trực tiếp MANAGE_MOOVPASS."],
    timeline: [
      { from: 0, to: 30, screen: "/admin/staff", action: "Hiện tiêu đề và bốn capability cần cho video.", narration: "Bốn màn trong video đều là phần việc được giao. Không thấy menu thì kiểm quyền trước; không coi tài khoản Partner là tài khoản toàn quyền.", result: "Danh sách capability dễ đọc." },
      { from: 30, to: 130, screen: "/admin/staff", action: "Tìm nhân sự demo, đối chiếu tên, vai trò và trạng thái; mở sửa nhưng chỉ lưu thay đổi đã chuẩn bị.", narration: "Ở Nhân sự, kiểm đúng người, vai trò và trạng thái. Thay đổi tài khoản ảnh hưởng quyền làm việc, vì vậy chỉ lưu khi có yêu cầu vận hành rõ ràng.", result: "Nhân sự demo đúng vai trò và trạng thái." },
      { from: 130, to: 220, screen: "/admin/recruitment", action: "Mở một ứng viên demo, đọc vị trí, trạng thái và bước xử lý; chuyển trạng thái trên dữ liệu thử nếu phù hợp.", narration: "Tuyển dụng chỉ xử lý ứng viên thuộc nhu cầu của chi nhánh. Đọc vị trí và trạng thái hiện tại trước khi chuyển bước; không tuyển ngoài phần việc được giao.", result: "Ứng viên có trạng thái mới đúng quy trình." },
      { from: 220, to: 320, screen: "/admin/moovpass", action: "Tìm học viên demo, mở lịch sử lượt học hoặc giao dịch MoovPass và kiểm số dư/trạng thái.", narration: "MoovPass cần quyền Quản lý MoovPass. Với Partner, quyền này có thể được giao trực tiếp ngay cả khi chi nhánh nằm dưới Center Professional; hãy kiểm học viên, số lượt và lịch sử trước khi xử lý.", result: "Lịch sử MoovPass đúng học viên." },
      { from: 320, to: 395, screen: "/admin/notifications", action: "Mở lịch sử, bấm Gửi thông báo, chọn đúng nhóm người nhận và phạm vi lớp; dừng hoặc gửi trên dữ liệu demo.", narration: "Thông báo phải gửi đúng nhóm và đúng lớp. Kiểm người nhận, tiêu đề, nội dung và phạm vi trước khi gửi; không phát rộng chỉ vì nút đang hiện.", result: "Phạm vi người nhận rõ ràng." },
      { from: 395, to: 420, screen: "/admin/staff", action: "Hiện checklist: Đúng người → Đúng quyền → Đúng phạm vi → Có căn cứ.", narration: "Mọi thay đổi về người và dịch vụ đều cần đúng đối tượng, đúng quyền, đúng phạm vi và có căn cứ.", result: "Checklist cuối video." },
    ],
  },

  "partner-reviews-and-reports": {
    account: "PARTNER cơ bản xem được Đánh giá; cần MANAGE_REPORTS để thấy Báo cáo.",
    prep: ["Ít nhất ba đánh giá demo có loại Teacher, Class và Session.", "Một bộ báo cáo tháng có số liệu lớp và doanh thu để đối chiếu."],
    timeline: [
      { from: 0, to: 20, screen: "/admin/reviews", action: "Hiện tiêu đề và danh sách Đánh giá.", narration: "Đánh giá giúp nhìn tín hiệu chất lượng; Báo cáo giúp kiểm lại bằng số liệu. Hai màn có phạm vi thao tác khác nhau.", result: "Danh sách đánh giá tải xong." },
      { from: 20, to: 120, screen: "/admin/reviews", action: "Chuyển các bộ lọc All, Teacher, Class, Session; mở một dòng để chỉ số sao, đối tượng, người gửi, nhận xét và ngày tạo.", narration: "Màn Đánh giá chỉ dùng để đọc và lọc. Không có nút trả lời, xóa, ẩn hoặc ghi người phụ trách. Khi thấy phản hồi lặp lại, ghi việc xử lý vào quy trình nội bộ bên ngoài màn này rồi giao đúng người.", result: "Người xem thấy rõ màn không có thao tác cập nhật." },
      { from: 120, to: 215, screen: "/admin/reports", action: "Mở Báo cáo bằng tài khoản có MANAGE_REPORTS; chọn kỳ, lớp hoặc loại báo cáo và đối chiếu xu hướng với phản hồi.", narration: "Báo cáo chỉ xuất hiện khi được giao quyền Quản lý báo cáo. Đọc báo cáo cùng dữ liệu lớp, điểm danh và doanh thu; không kết luận từ một đánh giá đơn lẻ.", result: "Báo cáo demo theo đúng bộ lọc." },
      { from: 215, to: 240, screen: "/admin/reviews", action: "Hiện checklist: Lọc đúng → Đọc nội dung → Tìm xu hướng → Bàn giao bên ngoài màn Đánh giá.", narration: "Tóm lại, dùng Đánh giá để đọc tín hiệu, dùng Báo cáo để kiểm chứng và bàn giao hành động cải thiện qua quy trình nội bộ đang dùng.", result: "Checklist cuối video." },
    ],
  },

  "partner-certificates-and-month-end": {
    account: "PARTNER có MANAGE_CERTIFICATES; muốn sửa mẫu cần thêm MANAGE_CERTIFICATE_TEMPLATES.",
    prep: ["Một mẫu chứng chỉ đã phát hành, một học viên demo đủ điều kiện và dữ liệu khóa/lớp đúng.", "Chuẩn bị slide checklist cuối tháng; checklist này là lớp phủ trong video, không phải chức năng trên Dashboard."],
    timeline: [
      { from: 0, to: 20, screen: "/admin/certificates", action: "Hiện tiêu đề và hai capability Chứng chỉ/Mẫu chứng chỉ.", narration: "Cấp chứng chỉ cần quyền Quản lý chứng chỉ. Sửa hoặc phát hành mẫu là quyền riêng; có quyền cấp chưa chắc có quyền sửa mẫu.", result: "Hai quyền được phân biệt rõ." },
      { from: 20, to: 130, screen: "/admin/certificates", action: "Kiểm mẫu đã phát hành; sang Chứng chỉ đã cấp, bấm Cấp chứng chỉ, chọn học viên, mẫu, lớp hoặc khóa và ngày cấp; lưu rồi mở kết quả.", narration: "Trước khi cấp, đối chiếu đúng học viên, khóa hoặc lớp hoàn thành, mẫu và ngày cấp. Chỉ dùng mẫu đã được kiểm. Sau khi lưu, mở chứng chỉ vừa cấp để kiểm tên và nội dung hiển thị.", result: "Chứng chỉ demo được cấp và xem được." },
      { from: 130, to: 190, screen: "Slide checklist phủ trên video", action: "Hiện bảng sáu nhóm: Lớp và lịch; Đăng ký và học viên; Doanh thu và hóa đơn; Điểm danh; Đánh giá và báo cáo; Chứng chỉ và việc còn treo.", narration: "Cuối tháng, dùng checklist nội bộ để rà sáu nhóm việc này và ghi người chịu trách nhiệm cho mục còn treo. Đây là bảng hướng dẫn được chèn vào video, không phải nút hay biểu mẫu có sẵn trên Dashboard.", result: "Checklist sáu nhóm vừa một màn hình." },
      { from: 190, to: 210, screen: "/admin/certificates", action: "Giữ chứng chỉ vừa cấp và hiện dòng chốt: Đúng người → Đúng khóa/lớp → Đúng mẫu → Đúng quyền.", narration: "Kết thúc khóa Partner: luôn kiểm đúng người, đúng dữ liệu và đúng quyền trước khi hoàn tất một nghiệp vụ.", result: "Khung kết thúc video và khóa học." },
    ],
  },
};
