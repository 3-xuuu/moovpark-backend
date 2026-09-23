// Cảnh quay bám Family Web hiện hành. Phần narration là nguồn duy nhất cho voiceover.
export const parentVideoNotes = {
  "parent-account-and-children": {
    screens: "Kích hoạt, Đăng nhập, Quên mật khẩu, Trang chủ, Thêm → Hồ sơ",
    account: "PARENT demo có ít nhất 2 con; chuẩn bị cả link email và activation code giả.",
    prep: ["Đăng xuất trước khi quay.", "Không để email, số điện thoại hoặc mã kích hoạt thật lên hình."],
    rows: [
      ["0:00–1:30", "Kích hoạt", "Mở link hoặc Kích hoạt tài khoản; nhập dữ liệu demo, đặt và xác nhận mật khẩu.", "Tài khoản mới không có mật khẩu mặc định. Nếu nhận link email, mở link và đặt mật khẩu. Nếu trung tâm cấp activation code, nhập thông tin nhận diện, mã và mật khẩu mới. Khi mã hết hạn hoặc nhập sai nhiều lần, dùng Gửi lại mã; không nhờ người khác đặt hộ mật khẩu."],
      ["1:30–2:40", "Đăng nhập", "Đổi ngôn ngữ, đăng nhập một lần và kiểm tên phụ huynh.", "Chọn ngôn ngữ dễ đọc, nhập đúng tài khoản và chỉ bật ghi nhớ trên thiết bị cá nhân. Sau khi vào app, kiểm đúng tên phụ huynh, trung tâm và danh sách con trước khi thao tác."],
      ["2:40–3:35", "Quên mật khẩu", "Gửi link đặt lại bằng email demo; chỉ trạng thái đã gửi.", "Quên mật khẩu khác kích hoạt lần đầu. Hãy dùng email đã đăng ký, chờ liên kết đặt lại và kiểm thư rác; không chia sẻ mã hoặc mật khẩu qua điện thoại hay nhóm chat."],
      ["3:35–5:00", "Trang chủ", "Chuyển giữa dữ liệu của hai con ở lịch hoặc quick action.", "Với gia đình có nhiều con, luôn đọc tên con trên lịch, bài tập, xin nghỉ, báo cáo và thanh toán. Đừng giả định màn đang mở thuộc đứa trẻ bạn vừa xem ở màn trước."],
      ["5:00–6:10", "Thêm → Hồ sơ", "Cập nhật một trường demo đã xác minh rồi lưu.", "Hồ sơ chỉ cập nhật thông tin của chính phụ huynh. Kiểm email và số điện thoại trước khi lưu vì đây là kênh nhận liên kết, mã và thông báo quan trọng."],
      ["6:10–7:00", "Banner cài app", "Chỉ nút Cài đặt và slide hướng dẫn iOS.", "Moov Family có thể cài như một PWA. Trên trình duyệt Chromium đủ điều kiện, dùng nút Cài đặt. Trên iPhone hoặc iPad, làm theo hướng dẫn Add to Home Screen. Đây là cài lối mở nhanh, không tạo tài khoản mới."],
    ],
  },
  "parent-class-registration-and-tuition-plans": {
    screens: "Trang chủ → Đăng ký lớp",
    account: "PARENT demo có 2 con; chuẩn bị lớp còn chỗ, lớp đầy, lớp có gói và lớp chưa niêm yết giá.",
    prep: ["Một lớp đã được con A đăng ký.", "Không gửi đơn vào dữ liệu thật."],
    rows: [
      ["0:00–0:45", "Trang chủ", "Mở quick action Đăng ký lớp.", "Đăng ký lớp cho phép gia đình xem các lớp phù hợp với từng con và gửi đơn cho trung tâm xử lý. Đây chưa phải xác nhận nhập học hoặc xác nhận thanh toán."],
      ["0:45–1:35", "Chọn con", "Chuyển giữa hai con và quan sát danh sách tải lại.", "Nếu có nhiều con, chọn đúng tên trước. Danh sách lớp và trạng thái đã đăng ký được tính theo từng học viên, nên chọn sai con có thể gửi nhầm đơn."],
      ["1:35–3:10", "Danh sách lớp", "Chỉ giáo viên, số buổi, sức chứa, số đã học và trạng thái đầy.", "Đọc tên lớp, giáo viên, số buổi và sức chứa. Lớp đầy sẽ khóa nút đăng ký. Không bấm lặp hoặc tìm cách đi vòng; chọn lớp khác hoặc hỏi trung tâm."],
      ["3:10–4:20", "Gói học phí", "So sánh lớp có gói với lớp hiển thị giá chưa xác định.", "Gói học phí cho biết tên gói và số tiền trung tâm niêm yết. Nếu chưa có gói, giá chưa xác định không có nghĩa là miễn phí. Hãy chờ trung tâm công bố hoặc hỏi qua kênh riêng."],
      ["4:20–5:30", "Gửi đơn", "Bấm Đăng ký một lần trên dữ liệu demo và giữ trạng thái Đã đăng ký.", "Kiểm lại con, lớp và gói rồi gửi một lần. Trạng thái Đã đăng ký chỉ xác nhận đơn đã tới hệ thống; trung tâm vẫn cần xử lý các bước tiếp theo."],
    ],
  },
  "parent-schedule-attendance-and-leave": {
    screens: "Lịch học, Điểm danh, Xin nghỉ",
    account: "PARENT demo có 2 con, lịch tuần và nhiều trạng thái điểm danh.",
    prep: ["Một buổi tương lai hợp lệ để xin nghỉ.", "Một file đính kèm demo không nhạy cảm."],
    rows: [
      ["0:00–1:40", "Lịch học", "Đổi tuần, mở một buổi và chỉ con/lớp/giờ.", "Lịch tuần là nguồn chính để xem ngày, giờ, lớp và con liên quan. Với nhiều con, đọc tên học viên ở từng buổi; đổi tuần không làm thay đổi dữ liệu gốc."],
      ["1:40–3:05", "Điểm danh", "Lọc con, đọc Có mặt, Vắng, Muộn và Nghỉ có phép.", "Điểm danh phản ánh trạng thái trung tâm đã ghi. Nếu thấy sai, gửi tên con, lớp, ngày và buổi cụ thể; phụ huynh không tự sửa lịch sử điểm danh."],
      ["3:05–5:20", "Xin nghỉ", "Chọn đúng con, buổi hoặc khoảng ngày, lý do, ghi chú và file demo; gửi một lần.", "Khi xin nghỉ, chọn đúng con và thời gian, ghi lý do đủ rõ và chỉ đính kèm tài liệu cần thiết. Gửi một lần rồi chờ trạng thái; Đang xin nghỉ chưa có nghĩa là đã được duyệt."],
      ["5:20–6:10", "Thông báo", "Mở thông báo phản hồi đơn hoặc đổi lịch.", "Khi trung tâm xử lý hoặc lịch thay đổi, kiểm thông báo rồi quay lại màn Lịch hoặc Xin nghỉ để đọc trạng thái gốc. Preview thông báo không thay thế dữ liệu trên màn nghiệp vụ."],
    ],
  },
  "parent-assignments-reports-and-certificates": {
    screens: "Bài tập, Chi tiết bài, Báo cáo, Chứng chỉ",
    account: "PARENT demo có bài chưa nộp, đã nộp, có phản hồi, báo cáo và chứng chỉ.",
    prep: ["File bài làm demo tên rõ ràng.", "Không tải chứng chỉ thật của học viên."],
    rows: [
      ["0:00–1:25", "Bài tập", "Lọc con và mở các trạng thái bài.", "Bài tập được nhóm theo việc cần làm, sắp tới và đã hoàn thành. Kiểm đúng con, môn hoặc lớp và hạn nộp trước khi mở chi tiết."],
      ["1:25–3:20", "Chi tiết bài", "Chọn file demo, kiểm tên file, gửi một lần và mở trạng thái.", "Trước khi nộp, kiểm đúng bài và đúng file. Gửi một lần, chờ phản hồi và chỉ nộp lại khi màn hình cho phép hoặc giáo viên yêu cầu; bấm lặp có thể tạo nhầm phiên bản."],
      ["3:20–4:40", "Báo cáo", "Chọn đúng con, mở báo cáo và chỉ nhận xét.", "Báo cáo giúp xem tiến độ và nhận xét của con. Đọc kỳ báo cáo, lớp và người học; nếu có điểm chưa rõ, hỏi giáo viên bằng câu hỏi cụ thể thay vì tự sửa dữ liệu."],
      ["4:40–5:50", "Chứng chỉ", "Mở chứng chỉ demo và chỉ nút xem/tải.", "Phụ huynh chỉ xem hoặc tải chứng chỉ trung tâm đã cấp. Không thể tự tạo, sửa tên hoặc đổi khóa học. Khi thông tin sai, gửi mã chứng chỉ và tên con cho trung tâm."],
    ],
  },
  "parent-tuition-moovpass-and-reviews": {
    screens: "Học phí, Checkout, Chuyển khoản, Ví, Danh sách thẻ, Đánh giá",
    account: "PARENT demo có khoản học phí, chứng từ Pending/Rejected, MoovPass Session Pass và top-up.",
    prep: ["Dùng gateway sandbox và tài khoản ngân hàng demo.", "Che credential và thông tin ngân hàng thật."],
    rows: [
      ["0:00–1:15", "Học phí", "Mở khoản phải trả; chỉ con, lớp, gói, tiền và hạn.", "Màn Học phí hiển thị các khoản trung tâm tạo cho gia đình. Trước khi trả, kiểm đúng con, lớp, gói, số tiền, loại tiền và hạn thanh toán."],
      ["1:15–2:15", "Thanh toán online", "Bấm Thanh toán trên sandbox, mở hosted checkout rồi quay lại app.", "Nút Thanh toán mở checkout của cổng trung tâm. Việc trang checkout mở thành công chưa có nghĩa tiền đã được ghi nhận. Chỉ trạng thái hệ thống sau xác nhận thanh toán mới là nguồn chính xác."],
      ["2:15–3:45", "Chuyển khoản", "Mở sheet, chỉ tài khoản, QR, nội dung; chọn ảnh demo và gửi.", "Nếu chuyển khoản, dùng đúng tài khoản hoặc QR và nội dung hệ thống hiển thị. Tải ảnh chứng từ rõ, nhập thông tin người gửi rồi gửi một lần. Khi trạng thái Pending, chờ trung tâm duyệt và không trả thêm lần nữa. Nếu Rejected, đọc lý do rồi sửa."],
      ["3:45–4:40", "Ví", "Chỉ số dư Poin, lịch sử và bốn quick action tĩnh.", "Ví Poin là luồng riêng với học phí. Bốn nút Nạp tiền, Chuyển, Quét QR và Lịch sử trên thẻ hiện là giao diện tĩnh; không quay hoặc hướng dẫn như giao dịch đã hoạt động."],
      ["4:40–6:20", "Danh sách thẻ", "Mở Session Pass, lịch sử, báo giá và yêu cầu top-up; chỉ online/manual.", "MoovPass cho biết trạng thái và số lượt còn lại. Với Session Pass, chọn số buổi cần nạp, đọc báo giá rồi gửi yêu cầu. Thanh toán top-up có thể đi online hoặc chuyển khoản. Lượt mới chỉ được cộng sau khi yêu cầu và thanh toán đủ điều kiện."],
      ["6:20–7:20", "Đánh giá", "Chọn đúng giáo viên/lớp, sao và nội dung demo.", "Chỉ đánh giá sau trải nghiệm thật. Chọn đúng đối tượng, viết nhận xét cụ thể và không đưa thông tin thanh toán hoặc dữ liệu riêng tư vào phần đánh giá."],
    ],
  },
  "parent-messages-calls-and-live": {
    screens: "Tin nhắn, Đoạn chat, Gọi thoại, Họp lớp, Live",
    account: "PARENT demo có chat 1-1, nhóm, lịch họp và phòng Live sandbox.",
    prep: ["Một tin chưa đọc để quay badge.", "Kiểm camera/micro và room code demo."],
    rows: [
      ["0:00–1:25", "Tin nhắn", "Chỉ badge chưa đọc, mở đúng phòng và gửi tin demo.", "Badge ở tab Tin nhắn là tổng số tin chưa đọc. Đọc tên người hoặc nhóm trước khi gửi; nêu tên con, lớp, ngày và vấn đề cụ thể để trung tâm xử lý đúng."],
      ["1:25–2:35", "Gọi thoại", "Bắt đầu hoặc nhận cuộc gọi demo, chỉ trạng thái rồi kết thúc.", "Cuộc gọi một-một khác với lớp đang Live. Kiểm đúng người nhận, cho phép micro khi cần và kết thúc cuộc gọi khi xong. Không đọc mật khẩu, mã kích hoạt hoặc chứng từ thanh toán qua cuộc gọi không xác minh."],
      ["2:35–3:45", "Họp lớp", "Mở lịch họp và phản hồi tham gia.", "Lịch họp giúp gia đình xem thời gian và phản hồi tham gia. RSVP chỉ là phản hồi dự kiến; mở lại lịch trước giờ họp để kiểm thay đổi."],
      ["3:45–5:20", "Live", "Mở lời mời hoặc nhập mã, vào phòng sandbox rồi rời phòng.", "Khi giáo viên mở lớp Live, app có thể hiện banner Vào xem hoặc gửi thông báo. Link và QR mang room code; nếu chưa đăng nhập, app giữ mã và mở phòng sau khi đăng nhập. Kiểm loa, mạng và rời phòng đúng nút."],
    ],
  },
  "parent-notifications-assistant-and-security": {
    screens: "Chuông thông báo, AI, PWA, Thêm → Bảo mật",
    account: "PARENT demo có thông báo chưa đọc và tenant bật AI.",
    prep: ["Chuẩn bị thông báo thường và lời mời Live.", "Không dùng câu hỏi chứa dữ liệu nhạy cảm với AI."],
    rows: [
      ["0:00–1:30", "Thông báo", "Mở chuông, đánh dấu một tin rồi tất cả đã đọc.", "Chuông hiển thị số tin chưa đọc. Mở từng tin để xem nguồn, hoặc đánh dấu tất cả khi đã kiểm xong. Khi app đang mở, tin mới có toast; khi app đóng, Web Push hoạt động sau khi phụ huynh cho phép."],
      ["1:30–2:25", "Lời mời Live", "Hiện banner lớp đang Live và nút Vào xem/Bỏ qua.", "Lời mời lớp đang Live là banner riêng với cuộc gọi một-một. Kiểm tên người mở phòng rồi chọn Vào xem hoặc Bỏ qua; không chia sẻ room code ra ngoài lớp."],
      ["2:25–3:55", "Trợ lý AI", "Hỏi cách tìm lịch hoặc học phí, sau đó mở màn gốc kiểm lại.", "AI có thể giải thích cách dùng app và gợi ý màn cần mở. AI không xác nhận thay trung tâm. Học phí, điểm danh, lịch, hồ sơ và trạng thái thanh toán phải được kiểm trên màn gốc hoặc hỏi trung tâm."],
      ["3:55–5:00", "Cài PWA", "Chỉ prompt Chromium và slide Add to Home Screen trên iOS.", "Cài PWA giúp mở app nhanh và hỗ trợ trải nghiệm thông báo theo thiết bị. Chỉ cài từ địa chỉ Family chính thức; cài app không tự cấp quyền nhận thông báo nếu người dùng chưa cho phép."],
      ["5:00–6:20", "Bảo mật", "Mở Quyền riêng tư, Đổi mật khẩu và Đăng xuất.", "Dùng mật khẩu riêng, không lưu trên thiết bị dùng chung và đăng xuất khi xong. Trang Quyền riêng tư giải thích cách dữ liệu gia đình được dùng. Nếu nghi ngờ tài khoản bị lộ, đổi mật khẩu và liên hệ trung tâm ngay."],
    ],
  },
};
