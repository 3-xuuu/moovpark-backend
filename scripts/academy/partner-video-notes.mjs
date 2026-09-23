// Kịch bản thao tác Partner được tách khỏi nội dung bài học để mỗi cảnh quay
// bám đúng UI thật. Thời lượng mỗi timeline phải khớp targetSec trong
// partner-groups.mjs; generator sẽ kiểm tra và dừng nếu lệch.

export const partnerVideoNotes = {
  "partner-account-scope-and-delegation": {
    account: "Quay hai trạng thái: PARTNER cơ bản và PARTNER đã được giao thêm quyền dưới COMPLEX, CENTER Hyper hoặc CENTER thường có Website add-on.",
    prep: [
      "Hai tài khoản cùng dùng dữ liệu demo, không có thông tin khách hàng thật.",
      "Tài khoản cơ bản có lớp, đăng ký chờ xử lý và doanh thu trong tháng để Dashboard có số liệu.",
      "Tài khoản mở rộng đã được giao các quyền dùng ở video 4–8.",
    ],
    timeline: [
      { from: 0, to: 30, screen: "/admin", action: "Hiện tiêu đề, đăng nhập tài khoản PARTNER cơ bản và giữ toàn màn hình Dashboard.", narration: "Tài khoản Chi nhánh chỉ làm việc trong phạm vi của chính chi nhánh. Menu nhìn thấy phụ thuộc phần việc được Trung tâm hoặc Tổ hợp giao; thiếu một menu chưa chắc là lỗi hệ thống.", result: "Dashboard đúng tên chi nhánh." },
      { from: 30, to: 120, screen: "/admin", action: "Chỉ lần lượt các thẻ học viên đang hoạt động, giáo viên đang hoạt động, đăng ký chờ xử lý và doanh thu tháng.", narration: "Đầu ngày, hãy đọc bốn nhóm số liệu đang có trên Dashboard: học viên, giáo viên, đăng ký chờ xử lý và doanh thu tháng. Dashboard Partner không có bộ lọc ngày; đây là ảnh chụp nhanh hiện tại của chi nhánh.", result: "Bốn thẻ KPI hiển thị rõ số demo." },
      { from: 120, to: 210, screen: "Thanh menu", action: "Mở menu tài khoản cơ bản, sau đó chuyển sang tài khoản đã được giao thêm quyền để so sánh.", narration: "Nhóm vận hành cơ bản gồm Chương trình, Khóa học, Lớp học, Lịch học, Đăng ký, Gói học phí, Công nợ, Giao dịch, Hóa đơn, Điểm danh và Đánh giá. Học viên, Nhân sự, Tuyển dụng, Ngân hàng, Cổng thanh toán, Lương nháp, Báo cáo, Chứng chỉ, MoovPass và Thông báo cần đúng capability. Riêng Website, Sự kiện và MoovPass còn phụ thuộc quyền Website của tenant cha.", result: "Nhìn rõ menu trước và sau khi giao quyền." },
      { from: 210, to: 270, screen: "/admin/settings, /admin/translation-review", action: "Mở Cài đặt rồi Duyệt bản dịch; chỉ phạm vi dữ liệu của chi nhánh, không sửa dữ liệu demo.", narration: "Cài đặt và Duyệt bản dịch là các phần vận hành sẵn có của Partner. Chỉ chỉnh nội dung thuộc chi nhánh mình và bàn giao khi gặp dữ liệu ngoài phạm vi.", result: "Hai trang mở được bằng tài khoản Partner." },
      { from: 270, to: 330, screen: "/admin", action: "Hiện checklist phủ trên video: Đúng chi nhánh → Đúng dữ liệu → Đúng quyền → Ghi việc bàn giao.", narration: "Trước khi bấm một thao tác, kiểm đúng chi nhánh, đúng bản ghi và đúng quyền. Nếu không thấy chức năng cần dùng, ghi mã bản ghi, vấn đề và bước cần xử lý rồi chuyển người phụ trách; không tìm đường vòng bằng URL.", result: "Checklist bốn bước dễ đọc." },
    ],
  },

  "partner-programs-and-courses": {
    account: "PARTNER cơ bản; không cần capability mở rộng.",
    prep: ["Tên, mô tả và một ảnh bìa demo cho Chương trình.", "Tên Khóa học, số bài dự kiến, số buổi thực tế, cấp độ và một file nguồn hợp lệ nếu muốn minh họa upload."],
    timeline: [
      { from: 0, to: 25, screen: "/admin/programs", action: "Hiện tiêu đề, tìm tên Chương trình demo để chắc chưa tồn tại.", narration: "Video này tạo một Chương trình rồi tạo Khóa học nằm trong Chương trình đó. Luôn tìm trước để tránh dữ liệu trùng.", result: "Danh sách không có bản ghi trùng tên." },
      { from: 25, to: 140, screen: "/admin/programs", action: "Bấm Tạo cấp chương trình; nhập Tên chương trình, Mô tả chi tiết, chọn Program Cover Image nếu có; bấm Lưu.", narration: "Chương trình có tên, mô tả và ảnh bìa. Đặt tên ngắn, mô tả rõ đối tượng hoặc mục tiêu; ảnh bìa là tùy chọn. Kiểm lại rồi lưu và chờ bản ghi xuất hiện trong danh sách.", result: "Chương trình mới được lưu thành công." },
      { from: 140, to: 275, screen: "/admin/courses", action: "Từ Chương trình vừa tạo bấm Cấu hình Khóa học; tạo khóa mới; kiểm Chương trình, tên khóa, định mức bài học, số buổi, cấp độ và tài liệu nếu có; bấm Xuất bản khóa.", narration: "Kiểm đặc biệt số buổi của khóa học vì đây là nguồn cấp số lượt cho MoovPass khi đăng ký được xác nhận. Giá và đợt thu được cấu hình ở Gói học phí, không đoán từ tên khóa. Kiểm lại Chương trình, tên khóa, cấp độ và tài liệu trước khi xuất bản.", result: "Khóa học nằm đúng Chương trình và có số buổi chính xác." },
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
    account: "Dùng PARTNER dưới COMPLEX, CENTER Hyper hoặc CENTER thường + Website add-on; cấp MANAGE_STUDENTS để quay Học viên.",
    prep: ["Một đăng ký chờ xử lý, một gói học phí và một đăng ký cần từ chối.", "File import học viên demo có một dòng lỗi, một tài khoản chờ kích hoạt, một buổi điểm danh và một sự kiện có người đăng ký."],
    timeline: [
      { from: 0, to: 30, screen: "/admin/registrations", action: "Hiện tiêu đề, nhãn tài khoản quay và ba lớp điều kiện quyền.", narration: "Đăng ký, Gói học phí và Điểm danh là nghiệp vụ cơ bản. Học viên cần quyền Quản lý học viên. Inbox Website và Sự kiện cần tenant cha là Tổ hợp, Trung tâm Hyper hoặc Trung tâm thường có Website add-on.", result: "Điều kiện tài khoản được ghi rõ trên hình." },
      { from: 30, to: 120, screen: "/admin/registrations, /admin/tuition-plans", action: "Mở đăng ký chờ xử lý, đối chiếu gói học phí, học viên, lớp, số tiền và trạng thái rồi xử lý dữ liệu demo.", narration: "Trước khi xác nhận đăng ký, đối chiếu đúng học viên, lớp, gói học phí, số tiền và trạng thái. Gói học phí là nguồn giá và đợt thu. Nếu thiếu chứng từ hoặc dữ liệu không khớp, chuyển sang hàng chờ đối soát thay vì tự đoán.", result: "Đăng ký và gói học phí khớp nhau." },
      { from: 120, to: 225, screen: "/admin/students", action: "Tìm hồ sơ cũ, mở import demo, chỉ một dòng lỗi và màn Pending activation; không dùng dữ liệu thật.", narration: "Quản lý Học viên cần MANAGE_STUDENTS. Import được kiểm theo từng dòng, nên phải tải kết quả và sửa dòng lỗi. Tài khoản mới không có mật khẩu mặc định: có email thì phụ huynh nhận link đặt mật khẩu; không có email thì chi nhánh cấp activation code từ danh sách chờ kích hoạt.", result: "Thấy rõ lỗi import và trạng thái chờ kích hoạt." },
      { from: 225, to: 310, screen: "/admin/attendance", action: "Chọn khoảng ngày và lớp; xem các nhóm thống kê và xuất file nếu cần.", narration: "Điểm danh là nghiệp vụ vận hành mặc định, không đi kèm quyền Quản lý học viên. Chọn đúng khoảng ngày và lớp, đọc số có mặt, vắng và cảnh báo; file xuất luôn theo bộ lọc hiện tại.", result: "Dữ liệu điểm danh đúng lớp demo." },
      { from: 310, to: 395, screen: "/admin/inbox, /admin/events", action: "Mở Inbox để phân biệt tab Tư vấn với Guest Orders/Event Registrations, sau đó mở sự kiện demo.", narration: "Inbox Tư vấn có cho Partner. Guest Orders, Event Registrations và Sự kiện chỉ xuất hiện khi tenant cha có Website. Điều kiện này gồm Tổ hợp, Trung tâm Hyper và Trung tâm thường mua Website add-on; Trung tâm thường không mua Website sẽ không thấy các phần này.", result: "Tab Website và sự kiện hiển thị đúng entitlement." },
      { from: 395, to: 420, screen: "/admin/registrations", action: "Hiện checklist: Gói đúng → Import sạch → Kích hoạt an toàn → Website đúng entitlement.", narration: "Chốt lại: đăng ký phải dùng đúng gói, import phải xử lý hết dòng lỗi, tài khoản phải kích hoạt an toàn và chức năng Website phải đúng entitlement của tenant cha.", result: "Checklist cuối video." },
    ],
  },

  "partner-finance-and-reconciliation": {
    account: "PARTNER được giao MANAGE_BANK_ACCOUNTS, MANAGE_PAYMENT_PROVIDER và PREPARE_BRANCH_PAYROLL; hub thu tiền là menu cơ bản.",
    prep: ["Một khoản công nợ, một giao dịch, một hóa đơn và một chứng từ chuyển khoản tay đang chờ.", "Một tài khoản ngân hàng, trạng thái cổng thanh toán riêng/kế thừa và kỳ lương chưa chốt."],
    timeline: [
      { from: 0, to: 25, screen: "/admin/receivables", action: "Hiện tiêu đề và hub Thu tiền của chi nhánh.", narration: "Luồng tài chính hiện đi từ Công nợ sang Giao dịch rồi Hóa đơn. Doanh thu dùng để đọc kết quả; không thay cho hàng chờ thu tiền và đối soát.", result: "Trang Công nợ tải xong." },
      { from: 25, to: 125, screen: "/admin/receivables, /admin/transactions", action: "Mở một khoản phải thu và giao dịch liên quan; chuyển sang hàng chờ chứng từ tay để kiểm ảnh, số tiền và nguồn nhận.", narration: "Đối chiếu khoản phải thu với giao dịch và chứng từ. Nếu chi nhánh dùng tài khoản ngân hàng riêng, chứng từ của chi nhánh được xử lý tại đây. Nếu tiền chuyển vào tài khoản root, hệ thống định tuyến chứng từ về root; Partner không xác nhận thay root.", result: "Khoản thu, giao dịch và nơi xử lý chứng từ khớp nhau." },
      { from: 125, to: 205, screen: "/admin/invoices, /admin/revenue", action: "Mở hóa đơn và trang Doanh thu, đối chiếu nguồn, số tiền, trạng thái và người thanh toán.", narration: "Hóa đơn ghi nghĩa vụ và trạng thái thanh toán; Doanh thu cho biết kết quả đã ghi nhận. Đọc hai màn cùng giao dịch để tìm khoản thiếu chứng từ hoặc chênh lệch, không sửa số theo cảm giác.", result: "Hóa đơn và doanh thu demo khớp." },
      { from: 205, to: 300, screen: "/admin/bank-accounts, /admin/payment-provider", action: "Mở tài khoản ngân hàng rồi cổng thanh toán; chỉ trạng thái riêng và kế thừa, không lộ credential.", narration: "MANAGE_BANK_ACCOUNTS cho phép cấu hình tài khoản nhận tiền. MANAGE_PAYMENT_PROVIDER là quyền độc lập để kết nối PayOS, VNPAY hoặc Stripe. Chưa kết nối riêng thì chi nhánh có thể kế thừa cổng root và tiền về root; tuyệt đối không hiển thị secret khi quay.", result: "Hai capability được phân biệt rõ." },
      { from: 300, to: 395, screen: "/admin/payroll-prepare", action: "Mở kỳ lương nháp, kiểm công hoặc buổi dạy, ghi chú và gửi root duyệt.", narration: "PREPARE_BRANCH_PAYROLL chỉ cho Partner tổng hợp và gửi dữ liệu nháp. Root mới duyệt bảng lương chính thức. Kiểm dữ liệu, ghi chú điểm còn thiếu và dừng nếu chưa đủ căn cứ.", result: "Bản lương ở trạng thái nháp hoặc chờ root duyệt." },
      { from: 395, to: 420, screen: "/admin/transactions", action: "Hiện checklist: Công nợ → Giao dịch → Chứng từ → Hóa đơn → Cấu hình thu → Lương nháp.", narration: "Chốt lại: theo đúng chuỗi thu tiền, phân biệt tài khoản ngân hàng với cổng thanh toán và chỉ chuẩn bị lương trong phạm vi được giao.", result: "Checklist cuối video." },
    ],
  },

  "partner-delegated-people-and-services": {
    account: "PARTNER được giao MANAGE_STAFF, MANAGE_RECRUITMENT, MANAGE_MOOVPASS và MANAGE_NOTIFICATIONS.",
    prep: ["Một nhân sự demo, một ứng viên, một học viên có MoovPass bundled, một yêu cầu top-up và một thông báo nháp.", "Tenant cha phải là COMPLEX, CENTER Hyper hoặc CENTER thường + Website add-on; đồng thời Partner có MANAGE_MOOVPASS."],
    timeline: [
      { from: 0, to: 30, screen: "/admin/staff", action: "Hiện tiêu đề và bốn capability cần cho video.", narration: "Bốn màn trong video đều là phần việc được giao. Không thấy menu thì kiểm quyền trước; không coi tài khoản Partner là tài khoản toàn quyền.", result: "Danh sách capability dễ đọc." },
      { from: 30, to: 130, screen: "/admin/staff", action: "Tìm nhân sự demo, đối chiếu tên, vai trò và trạng thái; mở sửa nhưng chỉ lưu thay đổi đã chuẩn bị.", narration: "Ở Nhân sự, kiểm đúng người, vai trò và trạng thái. Thay đổi tài khoản ảnh hưởng quyền làm việc, vì vậy chỉ lưu khi có yêu cầu vận hành rõ ràng.", result: "Nhân sự demo đúng vai trò và trạng thái." },
      { from: 130, to: 220, screen: "/admin/recruitment", action: "Mở một ứng viên demo, đọc vị trí, trạng thái và bước xử lý; chuyển trạng thái trên dữ liệu thử nếu phù hợp.", narration: "Tuyển dụng chỉ xử lý ứng viên thuộc nhu cầu của chi nhánh. Đọc vị trí và trạng thái hiện tại trước khi chuyển bước; không tuyển ngoài phần việc được giao.", result: "Ứng viên có trạng thái mới đúng quy trình." },
      { from: 220, to: 320, screen: "/admin/moovpass", action: "Tìm học viên, mở thẻ bundled, lịch sử quét và yêu cầu nạp thêm; đối chiếu hóa đơn/trạng thái thanh toán.", narration: "MoovPass có điều kiện kép: tenant cha phải có Website và Partner phải có MANAGE_MOOVPASS. Thẻ có thể được cấp kèm đăng ký theo số buổi của khóa. Khi nạp thêm, kiểm yêu cầu, giá và thanh toán; không cộng lượt trước khi đủ điều kiện duyệt.", result: "Thẻ, lịch sử quét và top-up đúng học viên." },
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
      { from: 130, to: 190, screen: "Slide checklist phủ trên video", action: "Hiện bảng: lớp/lịch; đăng ký/học viên; công nợ/giao dịch/hóa đơn; MoovPass top-up; payroll chờ root; đánh giá/báo cáo; chứng chỉ/bản dịch.", narration: "Cuối tháng, rà lớp và lịch, hồ sơ học viên, công nợ, giao dịch chờ đối soát, hóa đơn, yêu cầu nạp MoovPass, payroll chờ root, báo cáo, chứng chỉ và bản dịch cần duyệt. Ghi rõ người chịu trách nhiệm cho từng mục còn treo.", result: "Checklist cuối tháng vừa một màn hình." },
      { from: 190, to: 210, screen: "/admin/certificates", action: "Giữ chứng chỉ vừa cấp và hiện dòng chốt: Đúng người → Đúng khóa/lớp → Đúng mẫu → Đúng quyền.", narration: "Kết thúc khóa Partner: luôn kiểm đúng người, đúng dữ liệu và đúng quyền trước khi hoàn tất một nghiệp vụ.", result: "Khung kết thúc video và khóa học." },
    ],
  },
};
