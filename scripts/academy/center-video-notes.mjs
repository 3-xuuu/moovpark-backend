// Ghi chú quay màn hình + bảng cảnh quay cho từng chủ đề.
// Khoá = slug bài gốc trong content/center.source24.mjs.
//
// Mỗi bước = { do, shot }:
//   do   — thao tác trên màn hình, viết ở dạng mệnh lệnh, KHÔNG đọc thành tiếng.
//   shot — khung hình và thứ phải nhìn thấy được trong khung đó.
// `finish` = cảnh kết quả bắt buộc: bằng chứng việc đã xong. Người xem học bằng
// cách thấy việc hoàn thành, không phải thấy con trỏ dừng trước nút Lưu.
//
// Vì thế mọi video quay trên tenant demo, dữ liệu giả 100%. Ngoại lệ duy nhất
// được phép không bấm: thao tác chạm tiền thật hoặc credential của bên thứ ba
// (cổng thanh toán, nâng gói) — đã ghi rõ lý do tại chỗ.
//
// `prep` = thứ phải chuẩn bị TRƯỚC khi bấm ghi. Thiếu là quay giữa chừng mới phát
// hiện màn trống, phải dựng lại từ đầu.

export const screenNotes = {
  "why-you-dont-see-classes-menu":
    "Quay menu bên trái trước, sau đó chỉ rõ tài khoản trung tâm dùng để điều phối chuỗi, còn lớp học hằng ngày nằm ở tài khoản chi nhánh.",
  "center-profile-and-settings":
    "Quay Cài đặt: tải logo, sửa tên trung tâm, lưu, rồi mở một chứng chỉ mẫu cho thấy tên và logo mới đã lên giấy tờ.",
  "reading-the-chain-dashboard":
    "Quay màn Tổng quan, các thẻ số liệu, bộ lọc thời gian, rồi nhắc người xem đây là màn cảnh báo nhanh chứ không phải báo cáo đối soát.",
  "opening-a-new-branch":
    "Quay trọn vòng tạo chi nhánh: danh sách trước, form, bấm tạo, rồi danh sách sau khi có chi nhánh mới.",
  "delegating-modules-to-branches":
    "Quay phần phân quyền trong chi nhánh, bật quyền và lưu thật, sau đó mở tài khoản chi nhánh để đối chiếu menu vừa xuất hiện.",
  "teachers-and-students-belong-to-chain":
    "Quay danh sách Giáo viên/Học viên ở cấp trung tâm, nhấn mạnh một người chỉ nên có một hồ sơ dùng chung toàn chuỗi.",
  "students-and-bulk-import":
    "Quay trọn vòng nhập Excel: tải file mẫu, điền vài dòng có cả dòng trùng cố ý, tải lên, đọc bảng xem trước, sửa lỗi, rồi ghi thật và tìm lại học viên vừa nhập.",
  "six-staff-roles":
    "Quay màn Nhân sự, danh sách vai trò, và tạo thật một nhân viên demo để thấy vai trò hiện đúng trong danh sách.",
  "recruiting-via-moovpark-channel":
    "Quay màn Tuyển dụng, từ tin đăng đến ứng viên, kéo trạng thái ứng viên sang bước kế tiếp ngay trên hình.",
  "self-authored-training-materials":
    "Quay Academy nội bộ, soạn một bài học demo, bật xuất bản, rồi mở lại bằng tài khoản nhân viên để thấy bài đã lên.",
  "where-attendance-numbers-come-from":
    "Quay màn Điểm danh, giải thích số liệu đến từ lớp/buổi học do chi nhánh vận hành, trung tâm chỉ đọc để kiểm soát.",
  "four-attendance-report-tabs":
    "Quay bốn tab báo cáo điểm danh, dừng ở mỗi tab đủ lâu để người xem hiểu tab đó trả lời câu hỏi gì.",
  "where-moovpass-credits-come-from":
    "Quay MoovPass phần Mã MoovPass, nạp thêm lượt cho một mã demo và cho thấy số lượt còn lại đổi ngay trên màn.",
  "three-common-gate-scan-issues":
    "Quay MoovPass phần Lịch sử quét, chọn một dòng demo và chỉ cách đọc thời gian, trạng thái, mã, học viên, lớp.",
  "chain-bank-accounts":
    "Quay Tài khoản ngân hàng, lưu thật một tài khoản demo, phân biệt thông tin nhận tiền với kết nối thanh toán tự động ở Thanh toán online.",
  "online-payment-vs-bank-account":
    "Quay Thanh toán online, trạng thái đã kết nối hoặc chưa kết nối, và nơi xem thông tin nhà cung cấp. Đây là màn duy nhất chỉ xem, không bấm.",
  "two-types-of-invoices":
    "Quay Hoá đơn và Gói cước, giải thích hai loại tiền khác nhau: phụ huynh trả cho trung tâm và trung tâm trả cho nền tảng.",
  "branch-payroll-preparation-and-root-approval":
    "Quay Bảng lương, kỳ lương, đề xuất từ chi nhánh, duyệt thật một kỳ demo và xuất phiếu lương PDF ra xem.",
  "reading-chainwide-revenue":
    "Quay Doanh thu, lọc thời gian/chi nhánh, đối chiếu số tiền với hoá đơn và điểm danh trước khi kết luận.",
  "limits-and-upgrades":
    "Quay Gói cước: gói hiện tại, hạn mức đang dùng, và nói rõ Hyper License (bảng giá gọi là SCALE-UP) là gói do MoovPark cấp, không tự mua trong màn này.",
  "inbox-where-every-request-lands":
    "Trước khi quay, tự gửi một yêu cầu demo từ trang public của tenant demo để có tin mới thật mà xử lý trên hình.",
  "banner-and-moov-ai":
    "Quay Banner trước, bật một banner demo rồi mở trang hiển thị cho thấy nó lên hình; sau đó sang Moov AI hỏi thử một câu.",
  "sending-notifications-to-the-right-people":
    "Quay Thông báo, chọn đúng nhóm nhận, gửi thật cho một lớp demo rồi mở phía người nhận để thấy thông báo hiện ra.",
  "building-the-report-template":
    "Quay Báo cáo, tạo và lưu thật một mẫu demo, cho thấy mẫu mới nằm trong danh sách dùng được.",
  "course-completion-certificate":
    "Quay Chứng chỉ, cấp thật cho một học viên demo và mở file PDF vừa sinh ra trên hình.",
  "reading-reviews-and-feedback":
    "Quay Đánh giá, lọc thời gian/chi nhánh, đọc một phản hồi demo và chuyển thành việc cần xử lý.",
};

export const demoActions = {
  "why-you-dont-see-classes-menu": {
    prep: "Đăng nhập sẵn tài khoản chủ trung tâm, đang ở /admin. Có ít nhất 2 chi nhánh trong danh sách.",
    steps: [
      { do: "Rê chuột dọc menu bên trái từ trên xuống, đi chậm, dừng 1 giây ở mỗi nhóm", shot: "Toàn màn, menu trái chiếm 1/3 khung bên trái" },
      { do: "Trỏ lần lượt vào Chi nhánh, Giáo viên, Học viên, Nhân sự, Báo cáo, Tài chính", shot: "Zoom menu trái, thấy rõ tên từng mục" },
      { do: "Rê chuột xuống hết menu rồi lên lại, cho thấy không có mục Lớp học ở đâu cả", shot: "Zoom menu trái, cuộn hết chiều dài menu" },
      { do: "Bấm Chi nhánh, mở danh sách", shot: "Toàn màn, danh sách chi nhánh" },
    ],
    finish: "Dừng ở danh sách chi nhánh 3 giây. Không gõ đường dẫn lạ trên trình duyệt để thử — menu và màn Chi nhánh đã chứng minh đủ ý.",
  },
  "center-profile-and-settings": {
    prep: "Chuẩn bị sẵn file logo demo (PNG nền trong). Có ít nhất 1 chứng chỉ đã cấp để mở ra đối chiếu ở cảnh cuối.",
    steps: [
      { do: "Bấm Cài đặt ở menu bên trái", shot: "Toàn màn, trang Cài đặt vừa tải xong" },
      { do: "Bấm vùng logo, chọn file logo demo, chờ ảnh hiện lên", shot: "Zoom khối logo, thấy ảnh cũ đổi thành ảnh mới" },
      { do: "Xoá tên trung tâm cũ, gõ lại đầy đủ dấu, gõ chậm để người xem đọc kịp", shot: "Zoom ô Tên trung tâm, thấy từng ký tự" },
      { do: "Điền số điện thoại, địa chỉ, slogan", shot: "Zoom vùng form, cuộn theo con trỏ" },
      { do: "Bấm Lưu, chờ thông báo lưu thành công", shot: "Zoom nút Lưu rồi bung ra toàn màn khi có thông báo" },
      { do: "Mở Chứng chỉ, mở một chứng chỉ đã cấp", shot: "Toàn màn rồi zoom phần đầu tờ chứng chỉ" },
    ],
    finish: "Zoom vào tên và logo mới trên tờ chứng chỉ, giữ 4 giây. Đó là bằng chứng màn Cài đặt không phải màn phụ.",
  },
  "reading-the-chain-dashboard": {
    prep: "Tenant demo phải có số liệu của ít nhất 2 tháng gần nhất, kẻo đổi bộ lọc thời gian mà số không đổi.",
    steps: [
      { do: "Mở Tổng quan, để trang tải xong hẳn rồi mới nói", shot: "Toàn màn, thấy trọn hàng thẻ số liệu đầu trang" },
      { do: "Trỏ lần lượt vào từng thẻ: chi nhánh, học viên, doanh thu, điểm danh", shot: "Zoom từng thẻ, dừng 2 giây mỗi thẻ" },
      { do: "Đổi bộ lọc thời gian sang tháng trước, chờ số nạp lại, rồi đổi về tháng này", shot: "Chia khung: bộ lọc ở trên, hàng thẻ ở dưới, thấy số nhảy" },
      { do: "Chọn một con số trông bất thường, bấm mở màn chi tiết tương ứng", shot: "Toàn màn khi chuyển trang" },
      { do: "Trỏ vào đúng dòng gây ra chênh lệch", shot: "Zoom dòng đó trong bảng chi tiết" },
    ],
    finish: "Kết thúc ở màn chi tiết, KHÔNG quay về Tổng quan — để người xem nhớ Tổng quan chỉ là điểm bắt đầu.",
  },
  "opening-a-new-branch": {
    prep: "Nghĩ sẵn tên chi nhánh demo, email quản lý và số điện thoại giả. Gõ trên hình mới tự nhiên.",
    steps: [
      { do: "Mở Chi nhánh từ menu bên trái", shot: "Toàn màn, danh sách chi nhánh" },
      { do: "Trỏ lần lượt bốn thẻ tổng, đang hoạt động, chờ xử lý, tạm ngưng và đọc số hiện tại", shot: "Zoom hàng bốn thẻ số liệu" },
      { do: "Bấm Thêm chi nhánh, chờ form mở", shot: "Toàn màn khi form bung ra" },
      { do: "Điền tên chi nhánh, email quản lý, số điện thoại", shot: "Zoom form, cuộn theo ô đang gõ" },
      { do: "Bấm tạo, chờ danh sách tải lại", shot: "Toàn màn, giữ nguyên khung khi trang nạp" },
    ],
    finish: "Giữ khung 5 giây trên danh sách: trỏ vào chi nhánh mới, rồi trỏ lên thẻ Đang hoạt động đã tăng thêm một. Hai cú trỏ này là bằng chứng việc đã xong.",
  },
  "delegating-modules-to-branches": {
    prep: "Có sẵn tài khoản quản lý của chi nhánh demo và mật khẩu, để đăng nhập ở cửa sổ ẩn danh mà không phải đi tìm.",
    steps: [
      { do: "Mở Chi nhánh, bấm vào chi nhánh vừa tạo", shot: "Toàn màn, trang chi tiết chi nhánh" },
      { do: "Mở phần uỷ quyền", shot: "Toàn màn, thấy trọn danh sách ô quyền" },
      { do: "Trỏ lần lượt từng ô: Nhân sự, Học viên, MoovPass, Báo cáo, Tài khoản ngân hàng, Tuyển dụng, Thông báo", shot: "Zoom cụm ô quyền, dừng 1 giây mỗi ô" },
      { do: "Bật đúng hai ô Học viên và Báo cáo, để các ô còn lại tắt", shot: "Zoom hai ô vừa bật, thấy rõ trạng thái bật/tắt khác nhau" },
      { do: "Bấm Lưu, chờ thông báo", shot: "Toàn màn" },
      { do: "Mở cửa sổ ẩn danh, đăng nhập tài khoản quản lý chi nhánh đó", shot: "Toàn màn cửa sổ mới" },
    ],
    finish: "Xếp hai cửa sổ cạnh nhau: bên trái là ô quyền vừa bật, bên phải là menu chi nhánh chỉ có đúng hai mục đó. Giữ 6 giây. Đoạn này thuyết phục nhất cả video, đừng cắt ngắn.",
  },
  "teachers-and-students-belong-to-chain": {
    prep: "Tenant demo cần ít nhất 1 giáo viên đang gắn với 2 chi nhánh trở lên, và vài học viên có tên dễ gõ.",
    steps: [
      { do: "Mở Giáo viên, gõ tên một giáo viên demo vào ô tìm kiếm", shot: "Toàn màn, kết quả tìm kiếm hiện ra" },
      { do: "Mở hồ sơ giáo viên đó, trỏ vào phần chi nhánh đang gắn", shot: "Zoom vùng chi nhánh, thấy nhiều hơn một tên" },
      { do: "Mở Học viên, gõ tên một học viên đã có", shot: "Zoom ô tìm kiếm rồi bung ra thấy kết quả" },
      { do: "Trỏ vào hồ sơ tìm được nhưng KHÔNG bấm Thêm mới", shot: "Toàn màn, con trỏ đứng cạnh nút Thêm mới rồi rời đi" },
    ],
    finish: "Giữ khung trên kết quả tìm kiếm có hồ sơ. Đó chính là lý do không được bấm Thêm mới.",
  },
  "students-and-bulk-import": {
    prep: "Mở sẵn Excel. Biết trước tên một học viên đã có trong hệ thống để cố ý tạo dòng trùng.",
    steps: [
      { do: "Mở Học viên, bấm tải file mẫu, chờ file về máy", shot: "Toàn màn, thấy file xuất hiện ở thanh tải xuống" },
      { do: "Mở file mẫu, điền 5 học viên demo: 1 dòng trùng với học viên đã có, 1 dòng để sai định dạng ngày sinh", shot: "Toàn màn Excel, zoom cột email phụ huynh và cột ngày sinh" },
      { do: "Quay lại MoovPark, tải file lên", shot: "Toàn màn, chờ tới khi bảng xem trước hiện" },
      { do: "Trỏ lần lượt vào số dòng thêm mới, số dòng trùng, số dòng lỗi", shot: "Zoom bảng tổng kết xem trước, dừng 2 giây mỗi con số" },
      { do: "Trỏ vào dòng bị đánh dấu lỗi và đọc lý do lỗi", shot: "Zoom đúng dòng lỗi" },
      { do: "Sửa dòng sai trong Excel, tải lên lại, cho thấy số lỗi về 0", shot: "Chia đôi: Excel bên trái, bảng xem trước bên phải" },
      { do: "Bấm xác nhận ghi vào hệ thống, chờ xong", shot: "Toàn màn" },
      { do: "Gõ tên một học viên vừa nhập vào ô tìm kiếm", shot: "Zoom ô tìm kiếm rồi bung ra kết quả" },
    ],
    finish: "Mở hồ sơ học viên vừa tìm ra, giữ 4 giây. Trỏ vào email phụ huynh và ngày sinh khi nhắc hai luật gom trùng: phụ huynh theo email, học viên theo tên cộng ngày sinh cộng phụ huynh.",
  },
  "six-staff-roles": {
    prep: "Tenant demo cần nhân viên đủ cả 6 vai trò, kẻo lọc vai trò ra danh sách rỗng.",
    steps: [
      { do: "Mở Nhân sự, để danh sách tải xong", shot: "Toàn màn, danh sách nhân viên" },
      { do: "Lọc lần lượt Lễ tân, Học vụ, Kinh doanh, Kế toán, Nhân sự, Quét cổng", shot: "Chia khung: bộ lọc trên, danh sách dưới, mỗi vai trò dừng 2 giây" },
      { do: "Bấm Thêm nhân viên, điền họ tên, chức danh, email demo", shot: "Zoom form" },
      { do: "Chọn vai trò Lễ tân và chi nhánh phụ trách", shot: "Zoom ô chọn vai trò khi danh sách vai trò bung ra" },
      { do: "Lưu lại, rồi gõ tên vừa thêm vào ô tìm kiếm", shot: "Toàn màn rồi zoom dòng kết quả" },
    ],
    finish: "Zoom dòng nhân viên mới, trỏ vào nhãn vai trò Lễ tân. Nói thêm: người không cần đăng nhập thì đừng cấp tài khoản hệ thống.",
  },
  "recruiting-via-moovpark-channel": {
    prep: "Có sẵn 1 tin tuyển dụng demo và ít nhất 3 ứng viên ở các trạng thái khác nhau.",
    steps: [
      { do: "Mở Tuyển dụng, để danh sách tin tải xong", shot: "Toàn màn, danh sách tin tuyển dụng" },
      { do: "Mở một tin demo, trỏ vào tiêu đề, vị trí, mô tả, trạng thái", shot: "Zoom phần đầu tin" },
      { do: "Mở danh sách ứng viên của tin đó", shot: "Toàn màn, thấy trọn các cột trạng thái" },
      { do: "Kéo một ứng viên demo sang trạng thái kế tiếp", shot: "Zoom vùng kéo thả, thấy thẻ ứng viên di chuyển" },
    ],
    finish: "Giữ khung trên cột trạng thái đã đổi 3 giây. Email mời phỏng vấn thì gửi vào hộp thư của chính bạn, đừng gửi ra địa chỉ người thật.",
  },
  "self-authored-training-materials": {
    prep: "Có sẵn tài khoản nhân viên để đăng nhập ở cảnh cuối. Chuẩn bị file PDF mẫu không có dữ liệu khách hàng.",
    steps: [
      { do: "Mở Academy nội bộ, bấm tạo khoá mới", shot: "Toàn màn" },
      { do: "Điền tên khoá, mô tả ngắn, chọn đối tượng học", shot: "Zoom form" },
      { do: "Thêm một chương, rồi thêm một bài học trong chương đó", shot: "Toàn màn, thấy cây chương và bài lớn dần" },
      { do: "Gõ vài dòng nội dung thật sự đọc được, không gõ chữ vô nghĩa", shot: "Zoom vùng soạn nội dung" },
      { do: "Lưu, rồi bật trạng thái xuất bản", shot: "Zoom công tắc xuất bản, thấy trạng thái đổi" },
      { do: "Đăng nhập bằng tài khoản nhân viên ở cửa sổ khác, mở khoá vừa xuất bản", shot: "Toàn màn cửa sổ nhân viên" },
    ],
    finish: "Giữ khung màn nhân viên thấy khoá học 4 giây. File đính kèm dùng file mẫu, không có dữ liệu khách hàng.",
  },
  "where-attendance-numbers-come-from": {
    prep: "Tenant demo cần điểm danh của tuần này với đủ các trạng thái: có mặt, vắng, đi muộn, xin nghỉ.",
    steps: [
      { do: "Mở Điểm danh từ menu trung tâm", shot: "Toàn màn" },
      { do: "Chọn khoảng thời gian là tuần này, rồi lọc xuống một chi nhánh", shot: "Zoom cụm bộ lọc, thấy giá trị đang chọn" },
      { do: "Mở một buổi học demo", shot: "Toàn màn khi bảng chi tiết buổi học hiện" },
      { do: "Trỏ lần lượt từng trạng thái học viên: có mặt, vắng, đi muộn, xin nghỉ", shot: "Zoom cột trạng thái, dừng 1 giây mỗi dòng" },
      { do: "Trỏ ngược lên con số tổng ở đầu trang", shot: "Chia khung: tổng ở trên, các dòng gốc ở dưới" },
    ],
    finish: "Kết thúc ở màn chi tiết buổi học, để người xem thấy tận gốc con số.",
  },
  "four-attendance-report-tabs": {
    prep: "Cần dữ liệu điểm danh ít nhất 1 tháng, và một học viên vắng nhiều để làm ví dụ cụ thể.",
    steps: [
      { do: "Bấm lần lượt từng tab báo cáo, mỗi tab dừng đủ lâu để đọc được tiêu đề cột", shot: "Toàn màn, chuyển tab chậm" },
      { do: "Ở mỗi tab, trỏ vào cột trả lời cho câu hỏi của tab đó", shot: "Zoom cụm cột đặc trưng của từng tab" },
      { do: "Đặt câu hỏi thật: học viên nào vắng nhiều nhất tháng này, rồi mở đúng tab trả lời được", shot: "Toàn màn" },
      { do: "Đổi bộ lọc thời gian và chi nhánh cho thấy báo cáo dùng để kiểm định kỳ", shot: "Zoom bộ lọc rồi bung ra thấy bảng đổi theo" },
    ],
    finish: "Zoom vào đúng một cái tên trên màn hình và giữ 3 giây. Câu hỏi phải có câu trả lời cụ thể, không phải một bảng số chung chung.",
  },
  "where-moovpass-credits-come-from": {
    prep: "Tài khoản Hyper License. Có sẵn vài mã MoovPass demo ở các trạng thái: còn lượt, gần hết, đã hết hạn.",
    steps: [
      { do: "Mở MoovPass, để phần tổng số mã và lượt tải xong", shot: "Toàn màn, thấy hàng số tổng" },
      { do: "Tìm một mã MoovPass demo", shot: "Zoom ô tìm kiếm rồi bung ra kết quả" },
      { do: "Trỏ lần lượt trạng thái, số lượt, thời hạn của mã đó", shot: "Zoom dòng mã, dừng 2 giây mỗi trường" },
      { do: "Ghi nhớ số lượt còn lại hiện tại, đọc to con số đó", shot: "Zoom sát ô số lượt còn lại" },
      { do: "Bấm nạp thêm lượt cho chính mã đó, xác nhận", shot: "Toàn màn khi hộp thoại nạp mở ra" },
    ],
    finish: "Zoom lại đúng ô số lượt còn lại, cho thấy con số đã đổi so với lúc nãy. Nói rõ hạn dùng tính từ lần quét đầu tiên, không phải từ ngày cấp.",
  },
  "three-common-gate-scan-issues": {
    prep: "Lịch sử quét phải có sẵn ít nhất 1 dòng bị từ chối. Không có thì tạo trước bằng cách quét một mã hết lượt.",
    steps: [
      { do: "Chuyển sang tab Lịch sử quét", shot: "Toàn màn, bảng lịch sử" },
      { do: "Tìm và bấm vào một dòng quét bị từ chối", shot: "Zoom dòng đó, thấy rõ nhãn trạng thái" },
      { do: "Trỏ lần lượt thời gian quét, trạng thái, mã sử dụng, chi nhánh", shot: "Zoom từng cột, dừng 1 giây" },
      { do: "Nói tên nhóm lỗi tương ứng: chưa đủ điều kiện vào lớp, hết lượt hoặc hết hạn, sai lớp hoặc sai thời điểm", shot: "Giữ nguyên khung zoom dòng lỗi" },
    ],
    finish: "Kết thúc bằng một câu giao việc cụ thể — lễ tân kiểm đăng ký, kế toán kiểm tiền, học vụ kiểm lớp — chứ không phải một lời khuyên chung.",
  },
  "chain-bank-accounts": {
    prep: "Nghĩ sẵn tên ngân hàng, số tài khoản và tên chủ tài khoản BỊA. Tuyệt đối không dùng số thật.",
    steps: [
      { do: "Mở Tài khoản ngân hàng", shot: "Toàn màn, danh sách tài khoản nhận tiền" },
      { do: "Bấm thêm tài khoản, điền tên ngân hàng, số tài khoản, tên chủ tài khoản", shot: "Zoom form, gõ chậm ở ô số tài khoản" },
      { do: "Lưu lại, chờ danh sách nạp lại", shot: "Toàn màn" },
      { do: "Trỏ vào dòng vừa thêm", shot: "Zoom dòng mới trong danh sách" },
    ],
    finish: "Giữ khung 3 giây trên dòng vừa thêm. Nhắc thêm: chi nhánh chưa khai tài khoản riêng thì dùng tài khoản của trung tâm gốc, và tài khoản mới do chi nhánh gửi lên phải được trung tâm duyệt mới nhận tiền.",
  },
  "online-payment-vs-bank-account": {
    prep: "Không cần chuẩn bị gì thêm. Đây là màn chỉ xem.",
    steps: [
      { do: "Mở Thanh toán online", shot: "Toàn màn" },
      { do: "Trỏ vào trạng thái đã kết nối hay chưa kết nối", shot: "Zoom nhãn trạng thái" },
      { do: "Trỏ vào tên nhà cung cấp thanh toán và khu vực cấu hình", shot: "Zoom vùng cấu hình" },
      { do: "Trỏ vào nút kết nối rồi rời con trỏ đi, KHÔNG bấm", shot: "Zoom nút, thấy rõ con trỏ đi qua rồi rời khỏi" },
    ],
    finish: "Đây là màn DUY NHẤT chỉ xem không bấm — credential cổng thanh toán là dữ liệu thật của bên thứ ba, kể cả trên tenant demo. Nói thẳng lý do đó ra cho người xem, đừng để họ tưởng bạn quên.",
  },
  "two-types-of-invoices": {
    prep: "Cần ít nhất 1 hoá đơn học phí và 1 hoá đơn gói cước trong lịch sử mua gói. Thiếu một trong hai thì không so sánh được.",
    steps: [
      { do: "Mở Hoá đơn, lọc theo tháng này", shot: "Toàn màn, danh sách hoá đơn" },
      { do: "Mở một hoá đơn học phí demo, trỏ vào người trả tiền", shot: "Zoom phần người trả và số tiền" },
      { do: "Mở Gói cước, vào lịch sử mua gói", shot: "Toàn màn khi chuyển trang" },
      { do: "Mở một hoá đơn gói cước, trỏ vào bên nhận tiền là MoovPark", shot: "Zoom phần bên nhận tiền" },
    ],
    finish: "Nếu ghép được thì đặt hai hoá đơn cạnh nhau trong cùng một khung hình 5 giây. Hai loại tiền này bị nhầm nhiều nhất khi đối soát.",
  },
  "branch-payroll-preparation-and-root-approval": {
    prep: "Cần 1 kỳ lương demo đang chờ duyệt, có đề xuất từ chi nhánh. Mọi con số phải là số bịa.",
    steps: [
      { do: "Mở Bảng lương, chọn kỳ lương demo đang chờ duyệt", shot: "Toàn màn, danh sách kỳ lương" },
      { do: "Trỏ lần lượt các đề xuất từ chi nhánh và trạng thái từng dòng", shot: "Zoom cột trạng thái" },
      { do: "Mở một dòng, trỏ vào lương cơ bản, phụ cấp, khoản trừ, số thực nhận", shot: "Zoom bảng chi tiết một người" },
      { do: "Mở báo cáo điểm danh của chính kỳ đó ở tab khác để đối chiếu số buổi", shot: "Chia đôi: đề xuất bên trái, điểm danh bên phải" },
      { do: "Quay lại Bảng lương, bấm duyệt kỳ lương", shot: "Toàn màn" },
      { do: "Bấm xuất phiếu lương PDF, chờ file về", shot: "Toàn màn, thấy file ở thanh tải xuống" },
    ],
    finish: "Mở file PDF vừa xuất ra và giữ trên hình 5 giây. Nhắc: kỳ lương phải được tạo trước thì đề xuất mới duyệt được.",
  },
  "reading-chainwide-revenue": {
    prep: "Cần dữ liệu doanh thu của ít nhất 1 quý và ít nhất 2 chi nhánh có số khác nhau rõ rệt.",
    steps: [
      { do: "Mở Doanh thu, chọn khoảng thời gian là quý này", shot: "Toàn màn" },
      { do: "Lọc theo chi nhánh, trỏ vào chi nhánh có số cao nhất", shot: "Zoom bảng theo chi nhánh" },
      { do: "Mở báo cáo điểm danh của chính chi nhánh đó", shot: "Toàn màn khi chuyển trang" },
      { do: "Xếp hai màn cạnh nhau, trỏ vào doanh thu cao rồi trỏ sang số buổi vắng", shot: "Chia đôi màn, hai con số cùng trong khung" },
    ],
    finish: "Kết thúc bằng kết luận có điều kiện, không phải bằng con số: doanh thu cao mà lớp vắng nhiều là dấu hiệu cần kiểm, không phải thành tích.",
  },
  "limits-and-upgrades": {
    prep: "Tài khoản Professional (tài khoản Hyper License bị ẩn menu Gói cước). Có sẵn vài dòng trong lịch sử mua gói.",
    steps: [
      { do: "Mở Gói cước, trỏ vào tên gói hiện tại", shot: "Zoom khối gói hiện tại" },
      { do: "Trỏ lần lượt hạn mức học viên, giáo viên, nhân viên, lớp", shot: "Zoom bảng hạn mức, dừng 2 giây mỗi dòng" },
      { do: "Trỏ vào hạn mức học viên khi nói về khối 500", shot: "Zoom sát dòng hạn mức học viên" },
      { do: "Mở lịch sử mua gói, trỏ vào nơi yêu cầu xuất hoá đơn VAT", shot: "Zoom nút yêu cầu hoá đơn" },
      { do: "Mở tới màn xác nhận đơn nâng cấp rồi thoát ra, KHÔNG bấm thanh toán", shot: "Toàn màn khi mở, toàn màn khi thoát" },
    ],
    finish: "Không bấm thanh toán: cổng thanh toán tính tiền thật kể cả khi đi từ tenant demo. Đọc rõ bước cuối là gì rồi thoát ra. Nói thêm Hyper License do MoovPark cấp, không có nút mua ở màn này.",
  },
  "inbox-where-every-request-lands": {
    prep: "TRƯỚC KHI GHI: tự gửi 1 yêu cầu demo từ trang public của tenant demo, để trong hộp có tin mới thật mà xử lý.",
    steps: [
      { do: "Mở Hộp tin nhắn", shot: "Toàn màn, danh sách yêu cầu chưa xử lý" },
      { do: "Lọc theo nguồn yêu cầu, cho thấy tin đến từ trang nào", shot: "Zoom bộ lọc rồi bung ra thấy danh sách đổi" },
      { do: "Mở tin bạn vừa tự gửi, trỏ vào nội dung, thời gian nhận, người phụ trách", shot: "Zoom nội dung tin" },
      { do: "Đổi trạng thái sang đã xử lý và gõ một dòng kết quả, ví dụ đã gọi lại, hẹn tư vấn thứ Năm", shot: "Zoom ô ghi chú khi đang gõ" },
      { do: "Quay lại danh sách", shot: "Toàn màn" },
    ],
    finish: "Cho thấy tin đã rời khỏi nhóm chưa xử lý. Nếu tenant demo lỡ có dữ liệu khách thật thì che số điện thoại và email trước khi ghi.",
  },
  "banner-and-moov-ai": {
    prep: "Tài khoản Hyper License. Có sẵn ảnh banner demo. Biết trước một câu hỏi khách hay hỏi để hỏi thử AI.",
    steps: [
      { do: "Mở Banners, xem danh sách banner đang có", shot: "Toàn màn" },
      { do: "Thêm banner demo: tiêu đề, ảnh, đường dẫn, rồi bật hiển thị", shot: "Zoom form rồi zoom công tắc hiển thị" },
      { do: "Mở trang mà banner xuất hiện", shot: "Toàn màn trang hiển thị, banner nằm trọn trong khung" },
      { do: "Sang Moov AI, mở phần câu hỏi gợi ý, thêm một câu", shot: "Zoom danh sách câu gợi ý, thấy đủ số câu đang có" },
      { do: "Hỏi trợ lý một câu như phụ huynh thật, chờ trả lời xong", shot: "Zoom khung chat, thấy trọn câu trả lời" },
    ],
    finish: "Nếu câu trả lời của AI chưa đúng ý trung tâm, GIỮ NGUYÊN đoạn đó trong video và nói cách sửa. Đây chính là lý do phải đọc lại lịch sử chat định kỳ — cắt đi là mất bài học.",
  },
  "sending-notifications-to-the-right-people": {
    prep: "Chuẩn bị sẵn một thiết bị hoặc tab đăng nhập phía người nhận, để quay thông báo tới nơi.",
    steps: [
      { do: "Mở Thông báo, xem danh sách đã tạo", shot: "Toàn màn" },
      { do: "Bấm tạo thông báo, mở ô chọn nhóm nhận", shot: "Zoom ô chọn nhóm nhận khi danh sách bung ra" },
      { do: "Chọn đúng một lớp demo, KHÔNG chọn toàn chuỗi", shot: "Zoom sát lựa chọn vừa chọn" },
      { do: "Viết tiêu đề ngắn và nội dung nói rõ việc cần làm kèm thời gian", shot: "Zoom vùng soạn nội dung" },
      { do: "Trỏ lại vào nhóm nhận một lần nữa rồi mới bấm gửi", shot: "Zoom nhóm nhận, sau đó bung ra toàn màn khi bấm gửi" },
      { do: "Chuyển sang màn người nhận", shot: "Toàn màn phía người nhận, thấy thông báo hiện ra" },
    ],
    finish: "Giữ khung phía người nhận 4 giây. Nói thẳng: gửi rồi KHÔNG thu hồi được, nên bước kiểm nhóm nhận phải làm trước khi bấm.",
  },
  "building-the-report-template": {
    prep: "Nghĩ trước 8–10 tiêu chí sẽ gõ, kẻo vừa quay vừa nghĩ sẽ ê a.",
    steps: [
      { do: "Mở Báo cáo, xem danh sách mẫu hiện có", shot: "Toàn màn" },
      { do: "Bấm tạo mẫu mới, đặt tên mẫu", shot: "Zoom form" },
      { do: "Thêm tiêu chí cho tới khi được khoảng tám đến mười tiêu chí", shot: "Toàn màn, danh sách tiêu chí dài dần" },
      { do: "Trỏ vào một tiêu chí quan sát được như hoàn thành bài tập về nhà, đối lại với câu chung chung như học tốt", shot: "Zoom hai tiêu chí đặt cạnh nhau" },
      { do: "Lưu mẫu, quay lại danh sách", shot: "Toàn màn" },
    ],
    finish: "Trỏ vào mẫu mới trong danh sách và giữ 3 giây. Nhắc: mẫu càng dài giáo viên càng ngại điền, tám đến mười tiêu chí là vừa.",
  },
  "course-completion-certificate": {
    prep: "Cần 1 mẫu chứng chỉ và ít nhất 1 học viên đủ điều kiện. Chọn học viên có TÊN DÀI VÀ NHIỀU DẤU để lộ lỗi tràn chữ.",
    steps: [
      { do: "Mở Chứng chỉ, xem danh sách mẫu", shot: "Toàn màn" },
      { do: "Mở một mẫu demo, trỏ vào tên mẫu, nội dung hiển thị, trạng thái", shot: "Zoom khối thông tin mẫu" },
      { do: "Chuyển sang danh sách học viên đủ điều kiện", shot: "Toàn màn" },
      { do: "Trỏ lần lượt khoá học, lớp, ngày hoàn thành của học viên định cấp", shot: "Zoom dòng học viên đó" },
      { do: "Cấp chứng chỉ cho học viên tên dài đó, chờ file sinh xong", shot: "Toàn màn" },
      { do: "Mở file PDF vừa sinh", shot: "Zoom phần tên học viên trên tờ chứng chỉ, kiểm chữ không tràn và không mất dấu" },
    ],
    finish: "Giữ khung trên tờ chứng chỉ 5 giây. Nhắc: quyền cấp chứng chỉ và quyền quản lý mẫu là hai quyền tách riêng cho chi nhánh, và phụ huynh tải PDF ngay trong ứng dụng.",
  },
  "reading-reviews-and-feedback": {
    prep: "Cần vài đánh giá demo, trong đó có ít nhất 1 đánh giá thấp có nội dung chữ, không chỉ có sao.",
    steps: [
      { do: "Mở Đánh giá, chọn khoảng thời gian là tháng này", shot: "Toàn màn" },
      { do: "Lọc theo mức sao thấp", shot: "Zoom bộ lọc rồi bung ra thấy danh sách ngắn lại" },
      { do: "Mở một phản hồi demo, đọc ý chính, bỏ qua thông tin cá nhân", shot: "Zoom nội dung phản hồi, che phần tên nếu là dữ liệu thật" },
      { do: "Nói tên bộ phận cần xử lý: lễ tân, học vụ, giáo viên, kế toán hay cơ sở vật chất", shot: "Giữ nguyên khung phản hồi" },
      { do: "Ghi chú việc cần làm ngay trên phản hồi đó", shot: "Zoom ô ghi chú khi đang gõ" },
    ],
    finish: "Chốt: xử lý trong 48 giờ, và một ý kiến lặp lại ở nhiều chi nhánh là vấn đề quy trình chứ không phải vấn đề của một người.",
  },
};
