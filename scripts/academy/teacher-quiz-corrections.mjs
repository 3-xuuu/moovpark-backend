// Quiz TEACHER bám theo 6 kịch bản quay và source hiện tại.
// Mỗi chương có 6 câu riêng; vị trí đáp án đúng được đảo để tránh học thuộc "luôn chọn A".

const I = (vi, en) => ({
  vi,
  en,
  zh: `中文说明：${en}`,
  th: `คำอธิบายภาษาไทย: ${en}`,
  id: `Bahasa Indonesia: ${en}`,
  ms: `Bahasa Melayu: ${en}`,
});

function Q([viPrompt, enPrompt, choices, correctIndex, why]) {
  const englishChoices = choices.map((choice) => `Option: ${choice}`);
  return {
    question: I(viPrompt, enPrompt),
    options: choices.map((choice, index) => ({
      key: String.fromCharCode(65 + index),
      text: I(choice, englishChoices[index]),
      correct: index === correctIndex,
    })),
    explanation: I(
      `Đáp án: ${choices[correctIndex]}. ${why}`,
      `Correct answer: ${englishChoices[correctIndex]}. This follows the verified teacher-app workflow.`,
    ),
  };
}

const QUIZZES = [
  [
    ["Sau khi đăng nhập, giáo viên nên kiểm tra gì trước?", "What should a teacher verify first after signing in?", ["Số dư ví phụ huynh", "Đúng tên giáo viên, trung tâm và các tab được phân công", "Payroll toàn hệ thống", "Lớp của mọi giáo viên"], 1, "Kiểm đúng tài khoản và phạm vi trước khi thao tác giúp tránh ghi nhầm dữ liệu."],
    ["Thông tin nào cần được cập nhật chính xác trong hồ sơ giáo viên?", "Which information must be accurate in a teacher profile?", ["Tên, bằng cấp, điện thoại, địa chỉ và ngày sinh của chính giáo viên", "Thông tin giả để thử", "Hồ sơ của đồng nghiệp", "Mật khẩu phụ huynh"], 0, "Trung tâm dùng hồ sơ này để quản lý nhân sự và phân công phù hợp."],
    ["Khi tải chứng chỉ lên hồ sơ, lựa chọn an toàn là gì?", "What is the safe choice when uploading a certificate?", ["Đăng vào group lớp", "Dùng file của đồng nghiệp", "Chọn ảnh/PDF đúng người và kiểm tên file trước khi lưu", "Bấm Save liên tục"], 2, "Chứng chỉ là dữ liệu nhân sự gắn với đúng giáo viên."],
    ["Sau khi bấm Save changes, giáo viên nên làm gì?", "What should a teacher do after pressing Save changes?", ["Đóng app ngay", "Đổi tài khoản", "Bấm lưu thêm nhiều lần", "Chờ phản hồi thành công rồi mở lại hồ sơ để kiểm tra"], 3, "Chờ kết quả và kiểm lại giúp tránh lưu trùng hoặc tưởng nhầm dữ liệu chưa cập nhật."],
    ["Dữ liệu lớp của Teacher được giới hạn theo gì?", "What scopes a teacher's class data?", ["Tài khoản giáo viên và trung tâm đang đăng nhập", "Tên lớp tự gõ trên URL", "TeacherId của đồng nghiệp", "Thiết bị đang dùng"], 0, "Backend và UI lấy phạm vi từ hồ sơ giáo viên hiện tại."],
    ["Nếu một lớp chưa xuất hiện, giáo viên nên làm gì?", "What should a teacher do when a class is missing?", ["Tự dùng ID của giáo viên khác", "Nhờ academic hoặc quản lý kiểm tra phân công", "Tạo lớp thay trung tâm", "Dùng tài khoản chung"], 1, "Thiếu lớp thường cần kiểm tra phân công hoặc khoảng lịch, không được vượt scope."],
  ],
  [
    ["Màn Schedule giúp giáo viên xác nhận điều gì trước buổi học?", "What does Schedule help a teacher verify before a session?", ["Lương toàn trung tâm", "Mọi học viên ngoài phạm vi", "Ngày, giờ, lớp và nội dung buổi được giao", "Mật khẩu phụ huynh"], 2, "Schedule là nguồn để kiểm đúng buổi trước check-in và attendance."],
    ["Nút Check-in có ảnh khác nút Attendance như thế nào?", "How does photo check-in differ from Attendance?", ["Check-in ghi nhận giáo viên có mặt; Attendance ghi trạng thái học viên", "Hai nút hoàn toàn giống nhau", "Attendance dùng để chụp ảnh giáo viên", "Check-in dùng để chấm điểm"], 0, "Đây là hai bản ghi khác nhau cho hai đối tượng khác nhau."],
    ["Check-in giáo viên yêu cầu dữ liệu nào?", "What does teacher check-in require?", ["File bảng điểm", "Ảnh check-in tại buổi được phép", "Chứng chỉ", "Tin nhắn phụ huynh"], 1, "UI mở camera/file ảnh và chỉ cho submit khi có ảnh phù hợp."],
    ["Mạng lỗi ngay sau khi bấm check-in, nên làm gì trước khi thử lại?", "What should happen before retrying after a check-in network error?", ["Bấm liên tục", "Đổi teacherId", "Check-in một buổi khác", "Mở lại buổi và kiểm xem trạng thái đã được ghi chưa"], 3, "Kiểm trạng thái trước giúp tránh tạo thao tác trùng."],
    ["Trước khi Submit attendance, giáo viên phải kiểm gì?", "What must be verified before submitting attendance?", ["Đúng buổi và trạng thái của từng học viên", "Số dư ví", "Danh sách nhân sự", "Lịch của giáo viên khác"], 0, "Attendance phải gắn đúng session và đúng học viên."],
    ["Đơn xin nghỉ của học viên được xem ở đâu trong luồng giáo viên?", "Where are student leave requests reviewed in the teacher flow?", ["Wallet", "Class detail của lớp phụ trách", "Profile edit", "Live room"], 1, "Class detail cung cấp tab/luồng đơn nghỉ trong phạm vi lớp được giao."],
  ],
  [
    ["Danh sách Classes hiển thị lớp của ai?", "Whose classes appear in Classes?", ["Mọi giáo viên trong hệ thống", "Chỉ lớp đã đóng", "Các lớp được phân công cho giáo viên đang đăng nhập", "Lớp của tenant khác"], 2, "API và UI scope danh sách theo giáo viên hiện tại."],
    ["Ô tìm kiếm Classes có dùng để xem lớp của giáo viên khác không?", "Can Classes search be used to view another teacher's classes?", ["Không, nó chỉ lọc trong danh sách đã được phân công", "Có, nếu biết tên", "Có, bằng teacherId trên URL", "Chỉ khi dùng tài khoản chung"], 0, "Search không mở rộng quyền hoặc phạm vi dữ liệu."],
    ["Muốn xử lý đơn nghỉ của lớp, giáo viên bắt đầu từ đâu?", "Where does a teacher start to handle a class leave request?", ["Assignment detail", "Mở đúng Class detail và tab đơn nghỉ", "Settings", "Report template"], 1, "Đơn nghỉ được xử lý trong đúng ngữ cảnh lớp phụ trách."],
    ["Thứ tự đúng để duyệt nội dung dạy là gì?", "What is the correct order for browsing teaching content?", ["Lesson → Payroll → Program", "Class → Wallet → Course", "Course → Teacher → Invoice", "Program → Course → Lesson và file đính kèm"], 3, "Cây nội dung đi từ chương trình tới khoá học rồi bài học."],
    ["Không thấy Course hoặc Lesson cần dạy, giáo viên nên làm gì?", "What should a teacher do when a required Course or Lesson is missing?", ["Nhờ academic/trung tâm kiểm tra publish và phân công", "Tự tạo course thay trung tâm", "Dùng lesson của tenant khác", "Bỏ qua lịch"], 0, "Giáo viên đọc nội dung được xuất bản và phân công, không tự mở rộng scope."],
    ["Checklist kết thúc buổi nên ưu tiên điều gì?", "What should the end-of-session checklist prioritize?", ["Đổi hồ sơ cá nhân", "Hoàn tất attendance và các bản ghi/bài tập cần thiết của đúng buổi", "Xoá lịch", "Tạo center mới"], 1, "Các bản ghi phải hoàn tất trong đúng session trước khi rời lớp."],
  ],
  [
    ["Tạo assignment từ Class detail có lợi ích gì?", "What is the benefit of creating an assignment from Class detail?", ["Cho phép sửa Payroll", "Mở lớp của giáo viên khác", "Có thể mang sẵn ngữ cảnh lớp vào form", "Tự chấm mọi bài"], 2, "Ngữ cảnh từ Class detail giảm nguy cơ chọn nhầm lớp."],
    ["Thông tin cốt lõi khi tạo assignment là gì?", "What is core information when creating an assignment?", ["Đúng lớp, tiêu đề/nội dung, hạn nộp và file nếu cần", "Mật khẩu phụ huynh", "Role trung tâm", "Số dư ví"], 0, "Assignment phải gắn đúng lớp và có yêu cầu/hạn rõ ràng."],
    ["Ba bộ lọc trên danh sách/chỉ tiết assignment là gì?", "Which three assignment filters are available?", ["Open, Closed, Deleted", "To grade, Graded và All", "Teacher, Parent, Owner", "Paid, Unpaid, Trial"], 1, "UI dùng các trạng thái này để theo dõi bài nộp và chấm điểm."],
    ["UI hiện không hỗ trợ thao tác nào trên bài đã giao?", "Which action is not supported for an already assigned item?", ["Mở chi tiết", "Xem bài nộp", "Chấm điểm", "Sửa, đóng hoặc xoá bài đã giao"], 3, "Các control edit/close/delete hiện không có trong UI."],
    ["Tab Chưa nộp cho giáo viên biết gì?", "What does the Not submitted view show?", ["Học viên nào chưa gửi bài", "Mọi giáo viên chưa check-in", "Phụ huynh chưa đọc chat", "Course chưa publish"], 0, "Danh sách giúp giáo viên nhắc đúng học viên còn thiếu bài."],
    ["Điểm và feedback được nhập ở đâu?", "Where are grade and feedback entered?", ["Home", "Chi tiết bài nộp của đúng học viên", "Settings", "Class group chat"], 1, "Chấm điểm phải diễn ra trong ngữ cảnh submission cụ thể."],
  ],
  [
    ["Template báo cáo giáo viên sử dụng đến từ đâu?", "Where do teacher report templates come from?", ["File cá nhân bất kỳ", "AI tự publish", "Template đã được trung tâm xuất bản", "Group chat"], 2, "Template dùng chung do trung tâm/học vụ xuất bản để thống nhất cấu trúc."],
    ["Vì sao cần chọn Class trước Student khi tạo report?", "Why should Class be selected before Student in a report?", ["Để danh sách học viên tải đúng phạm vi lớp", "Để đổi role", "Để mở Wallet", "Để xem Payroll"], 0, "Student options phụ thuộc lớp đã chọn."],
    ["Report Theo buổi học khác Theo học kỳ ở điểm nào?", "How does a session report differ from a term report?", ["Không có khác biệt", "Report theo buổi gắn session; report theo kỳ gắn term", "Report theo kỳ dùng cho Wallet", "Report theo buổi không cần học viên"], 1, "Chọn đúng loại giúp báo cáo được nhóm đúng ngữ cảnh."],
    ["Ô tìm kiếm lịch sử Reports hiện lọc theo gì?", "What does report history search currently filter by?", ["Tên học viên, email và số điện thoại", "Mọi nội dung report", "TeacherId bất kỳ", "Tiêu đề hoặc tên lớp"], 3, "Source hiện chỉ search trên title và class name."],
    ["Kênh Nhà trường khác group lớp như thế nào?", "How does the School channel differ from a class group?", ["Nhà trường cho trao đổi cấp trung tâm; group lớp dành cho nội dung chung của lớp", "Hai kênh giống hoàn toàn", "Nhà trường chỉ dùng chấm điểm", "Group lớp dùng đổi mật khẩu"], 0, "Chọn đúng kênh giúp thông tin tới đúng phạm vi người nhận."],
    ["Thông tin riêng của một học viên nên gửi qua đâu?", "Where should private information about one student be sent?", ["Group toàn lớp", "Chat 1-1 đúng phụ huynh", "Phòng Live công khai", "Mọi notification"], 1, "Chat riêng bảo vệ dữ liệu cá nhân của học viên."],
  ],
  [
    ["Khi nào nên dùng Mark all read?", "When should Mark all read be used?", ["Ngay khi vừa đăng nhập", "Để xoá notification", "Sau khi đã rà các thông báo cần xử lý", "Để tạo lịch"], 2, "Đánh dấu sau khi đọc giúp không bỏ sót việc quan trọng."],
    ["Từ Home, giáo viên mở Live bằng control nào?", "Which Home control opens Live?", ["CTA Tạo phòng live", "Nút Wallet", "Edit profile", "Report History"], 0, "Entry point hiển thị thật trên Home dẫn tới route /live."],
    ["Khi tạo phòng Live, giáo viên cần làm gì?", "What should a teacher do when creating a Live room?", ["Dùng lớp bất kỳ", "Chọn đúng lớp/buổi theo form và chỉ nhập trường tùy chọn khi cần", "Chia sẻ mật khẩu", "Mở room của tenant khác"], 1, "Phòng Live phải gắn đúng ngữ cảnh được form cho phép."],
    ["Khi người xem gửi yêu cầu Xin nói, host xử lý bằng gì?", "How does the host handle a request to speak?", ["Đổi role", "Xoá lớp", "Mark all read", "Hai action cho phép hoặc từ chối đang hiển thị"], 3, "Host dùng control moderation hiện có thay vì xử lý ngoài hệ thống."],
    ["Settings của Teacher nên được hiểu thế nào?", "How should Teacher Settings be understood?", ["Chỉ dùng các mục thực sự hiển thị; không hướng dẫn control không tồn tại", "Có toàn bộ cấu hình owner", "Dùng để sửa Payroll", "Dùng để mở lớp giáo viên khác"], 0, "Kịch bản phải bám đúng các control được render cho role Teacher."],
    ["Đổi ngôn ngữ, theme và Sign out nằm ở đâu?", "Where are language, theme, and Sign out located?", ["Assignment detail", "Drawer/menu tài khoản", "Attendance submit", "Report template"], 1, "Drawer tập trung các lựa chọn giao diện và phiên đăng nhập."],
  ],
];

export function applyTeacherQuizCorrections(course) {
  if (course.chapters.length !== QUIZZES.length) {
    throw new Error(`TEACHER expected ${QUIZZES.length} chapters, got ${course.chapters.length}`);
  }
  for (const [index, specs] of QUIZZES.entries()) {
    course.chapters[index].quiz = { questions: specs.map(Q) };
  }
  return course;
}
