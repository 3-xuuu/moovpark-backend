# Academy v2 — lời thoại 21 video mới

Sinh tự động từ `scripts/academy/content/v2/*.mjs`. Chỉ chứa tiếng Việt để đọc/ghi hình.
Không đọc tên file, không đọc ký hiệu markdown. Mỗi mục là một video.

## Quản lý & vận hành MoovPark

### 1. Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm

- Route quay: `/admin`
- Thời lượng đọc: khoảng 6 phút

Đọc dashboard gốc, ma trận đơn vị và cảnh báo sớm

Dashboard gốc trả số theo phạm vi đang chọn ở header. Chọn Tất cả để xem gộp toàn chuỗi hoặc toàn tổ hợp; chọn một chi nhánh/khu để xem riêng đơn vị đó.

Quy trình thao tác
Mở Ma trận đơn vị tại /admin/overview để so sánh doanh thu, học viên, lớp và tỷ lệ lấp đầy.
Đọc Rủi ro nghỉ học, Mức hài lòng và Tái ghi danh mỗi tuần, rồi giao việc cho đúng chi nhánh hoặc học vụ.
Sau bảy ngày, quay lại cùng phạm vi để đo thay đổi thay vì chỉ nhìn con số tuyệt đối.

Lỗi cần tránh
Đừng so sánh số của hai phạm vi khác nhau.
Đừng coi cảnh báo là kết luận: luôn mở hồ sơ để kiểm nguyên nhân.

### 2. Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên

- Route quay: `/admin/classes`
- Thời lượng đọc: khoảng 6 phút

Lớp, lịch, ngày nghỉ, ghi danh và pool giáo viên

Trụ sở chọn chi nhánh hoặc khu ở header rồi mới thao tác lớp. Giáo viên thuộc pool của đơn vị gốc và được quản lý ở /admin/teachers; việc gán giáo viên vào chi nhánh, lớp hoặc lịch do học vụ hoặc chi nhánh đảm nhận.

Quy trình thao tác
Quản lý hồ sơ và trạng thái giáo viên trong pool ở /admin/teachers.
Tạo lớp, xếp lịch, khai ngày nghỉ và xử lý buổi rơi vào ngày nghỉ trước khi điểm danh.
Duyệt đăng ký, chọn gói học phí và kiểm lớp học thử trước khi chuyển thành học viên chính thức.

Lỗi cần tránh
Đừng mở màn /admin/teacher-assignments bằng tài khoản root; màn đó thuộc học vụ/chi nhánh.
Đừng xoá giáo viên khỏi pool chỉ vì họ rời một chi nhánh; hãy gỡ khỏi đơn vị đó.

### 3. Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận

- Route quay: `/admin/settlements`
- Thời lượng đọc: khoảng 6 phút

Đọc doanh thu gộp, đối soát nội bộ và cấu hình người xác nhận

Doanh thu ở /admin/revenue là số tổng hợp theo phạm vi header. Đối soát ở /admin/settlements giải thích tiền đang giữ hộ chi nhánh, hoa hồng nội bộ và royalty với MoovPark. Quyền xác nhận chuyển khoản đặt riêng tại /admin/payment-permissions.

Quy trình thao tác
Mở doanh thu, chọn đúng chi nhánh và đúng loại tiền trước khi đối chiếu.
Đối chiếu tiền giữ hộ và hoa hồng ở tab nội bộ; royalty MoovPark chỉ root mới thấy.
Chỉ bật quyền xác nhận cho người thật sự kiểm sao kê; kiểm lại sau khi đổi nhân sự.

Lỗi cần tránh
Đừng cộng doanh thu của nhiều loại tiền thành một con số duy nhất.
Đừng dùng quyền xác nhận tiền để sửa giá hoặc tạo giao dịch thay người khác.

### 4. Mở ví điểm, quầy POS và xử lý biên lai

- Route quay: `/admin/points`
- Thời lượng đọc: khoảng 5 phút

Mở ví điểm, quầy POS và xử lý biên lai

Ví điểm mở cho COMPLEX và CENTER gói Hyper License. Đây là ví giá trị nội bộ dùng cho căng tin, đồng phục, sự kiện hoặc quà tặng; không phải ví tiền học phí và không phải MoovPass.

Quy trình thao tác
Cấu hình quy tắc nạp/trừ và hạn mức trước khi phát điểm cho khách.
Tại POS, quét hoặc nhập thẻ để nhận diện khách, kiểm số dư, trừ điểm và in biên lai.
Cuối ca, đối chiếu bảng kê POS với tiền mặt và lịch sử giao dịch trước khi bàn giao.

Lỗi cần tránh
Đừng dùng ví điểm để thu học phí hoặc cấn trừ công nợ.
Đừng sửa số dư trực tiếp khi chưa có chứng từ; dùng điều chỉnh có lý do.

### 5. Vận hành sự kiện, quét cổng và chuyển lớp học thử

- Route quay: `/admin/events`
- Thời lượng đọc: khoảng 6 phút

Vận hành sự kiện, quét cổng và chuyển lớp học thử

Sự kiện cần website đang bật; khách đăng ký từ trang công khai và đơn đổ về Hộp tin nhắn. Quét cổng chỉ có ở cây COMPLEX. Lớp học thử nằm ở /admin/trials và phải được chuyển thành đăng ký chính thức khi phụ huynh đồng ý.

Quy trình thao tác
Tạo sự kiện, đặt sức chứa và kiểm đơn đăng ký trước ngày diễn ra.
Tại cổng, quét MoovPass và đọc lý do từ chối trước khi cho khách qua.
Kết thúc học thử, ghi kết quả và tạo đăng ký hoặc đóng lead kèm lý do.

Lỗi cần tránh
Đừng bán vé sự kiện khi website chưa xuất bản hoặc chưa bật đăng ký.
Đừng cho qua cổng chỉ vì khách nói đã mua; luôn kiểm trạng thái quét.

### 6. Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu

- Route quay: `/admin/subscription`
- Thời lượng đọc: khoảng 6 phút

Mua add-on, đọc hoá đơn gói và kiểm soát dữ liệu

CENTER thường tự mua Website add-on, Talent và AI Suite tại /admin/subscription; CENTER Hyper và COMPLEX được cấp theo hợp đồng nên không thấy mục mua gói. Hoá đơn gói nằm trong cùng màn. MoovPass là tính năng gói riêng, kiểm ở trang MoovPass hoặc PlanLimit; Website add-on không mở MoovPass. Quyền dữ liệu gồm yêu cầu xoá dữ liệu, nhật ký thao tác, cài đặt và cổng duyệt bản dịch.

Quy trình thao tác
Kiểm entitlement trước khi hứa tính năng: Website mở Tenant Page và các tab công khai của Inbox; Talent mở tuyển dụng và ví Talent; MoovPass là tính năng gói riêng.
Xử lý yêu cầu xoá dữ liệu theo đúng danh tính và phạm vi; thao tác này không hoàn tác.
Dùng nhật ký thao tác để truy nguyên thay đổi quan trọng; duyệt bản dịch trước khi nội dung ra công khai.

Lỗi cần tránh
Đừng nói Professional mặc định có Website hoặc MoovPass: Website cần add-on, MoovPass theo entitlement gói.
Đừng xoá dữ liệu để sửa một lỗi nhập liệu; dùng công cụ sửa đúng phạm vi.

## Điều hành chi nhánh

### 7. Vận hành quầy: MoovPass, POS, quét cổng và lớp học thử

- Route quay: `/admin/moovpass`
- Thời lượng đọc: khoảng 6 phút

Vận hành quầy: MoovPass, POS, quét cổng và lớp học thử

MoovPass và quét cổng chỉ mở khi đơn vị gốc giao đúng quyền; ví điểm chỉ có ở cây COMPLEX hoặc CENTER Hyper. MoovPass ở chi nhánh là thẻ buổi học, không phải vé cổng của tổ hợp. Lớp học thử do chi nhánh xử lý và phải chuyển thành đăng ký chính thức khi phụ huynh đồng ý.

Quy trình thao tác
Kiểm quyền được giao trước khi hứa với khách; menu tự ẩn khi thiếu quyền.
Tại POS, nhận diện khách, kiểm số dư, trừ điểm, in biên lai và chỉ huỷ giao dịch do chính mình tạo.
Kết thúc học thử, ghi kết quả vào lead và tạo đăng ký hoặc đóng lead có lý do.

Lỗi cần tránh
Đừng nạp điểm hoặc sửa ví khách nếu chi nhánh không được giao quyền.
Đừng dùng MoovPass của chi nhánh để soát vé sự kiện của tổ hợp.

### 8. Gửi thông báo đúng lớp và duyệt bản dịch

- Route quay: `/admin/notifications`
- Thời lượng đọc: khoảng 5 phút

Gửi thông báo đúng lớp và duyệt bản dịch

Chi nhánh chỉ gửi thông báo cho lớp của mình; không gửi toàn hệ thống. Nội dung đa ngôn ngữ phải qua cổng duyệt bản dịch khi đơn vị gốc bật yêu cầu. Cấu hình chi nhánh gồm tên, liên hệ, giờ làm và các công tắc vận hành.

Quy trình thao tác
Chọn đúng lớp, đúng nhóm người nhận và đọc lại bản nháp trước khi gửi.
Duyệt hoặc từ chối bản dịch kèm lý do; bản bị từ chối sẽ quay lại người soạn.
Cập nhật cấu hình chi nhánh sau khi đổi địa chỉ, số điện thoại hoặc giờ làm.

Lỗi cần tránh
Đừng gửi thông báo toàn hệ thống từ tài khoản chi nhánh.
Đừng bỏ qua cổng duyệt bản dịch khi đơn vị gốc đang bật yêu cầu.

## Dùng Moov Family mỗi ngày

### 9. Xem ví điểm, tải biên lai và đọc hồ sơ phát triển của con

- Route quay: `https://family.moovpark.com/?screen=wallet`
- Thời lượng đọc: khoảng 6 phút

Xem ví điểm, tải biên lai và đọc hồ sơ phát triển của con

Ví trong Moov Family là ví điểm dùng cho căng tin, đồng phục, sự kiện hoặc quà tặng, không phải ví học phí. Hồ sơ phát triển tóm tắt điểm mạnh, thói quen học và gợi ý hỗ trợ con tại nhà; đây là gợi ý, không phải nhãn cố định về trẻ.

Quy trình thao tác
Mở Ví để xem số dư, lịch sử giao dịch, quà tặng và trạng thái khoá nếu có.
Mở biên lai để xem chi tiết và tải PDF; hoá đơn công ty dùng khi trung tâm xuất hoá đơn.
Mở Hồ sơ phát triển để đọc gợi ý và trao đổi với giáo viên nếu cần.

Lỗi cần tránh
Đừng dùng ví điểm để đóng học phí; học phí nằm ở mục Học phí.
Đừng coi hồ sơ phát triển là chẩn đoán hay kết luận cố định về con.

### 10. Đổi hồ sơ, mật khẩu, đồng ý marketing và yêu cầu xoá dữ liệu

- Route quay: `https://family.moovpark.com/?screen=more`
- Thời lượng đọc: khoảng 5 phút

Đổi hồ sơ, mật khẩu, đồng ý marketing và yêu cầu xoá dữ liệu

Mục Khác chứa hồ sơ phụ huynh, đổi mật khẩu, quyền riêng tư, đồng ý nhận marketing và yêu cầu xoá dữ liệu. Yêu cầu xoá dữ liệu là quyền của phụ huynh nhưng không hoàn tác; hãy đọc kỹ phạm vi trước khi gửi và liên hệ trung tâm nếu còn công nợ hoặc hồ sơ đang học.

Quy trình thao tác
Sửa hồ sơ phụ huynh và thông tin liên hệ để trung tâm gọi đúng số.
Đổi mật khẩu khi dùng thiết bị chung hoặc nghi ngờ lộ tài khoản.
Kiểm đồng ý marketing trước khi tắt; tắt không ảnh hưởng thông báo học vụ bắt buộc.

Lỗi cần tránh
Đừng gửi yêu cầu xoá dữ liệu khi còn đang học hoặc còn công nợ mà chưa hỏi trung tâm.
Đừng chia sẻ mật khẩu hoặc mã đăng nhập cho người khác dùng chung tài khoản.

## Giáo viên quản lý lớp học

### 11. Đọc ví điểm, thưởng điểm cho học viên và dùng không gian coaching

- Route quay: `/wallet`
- Thời lượng đọc: khoảng 6 phút

Đọc ví điểm, thưởng điểm cho học viên và dùng không gian coaching

Ví ở /wallet là ví điểm của giáo viên: số dư đã nạp, điểm thưởng, hạn dùng, lịch sử và biên lai. Đây không phải ví lương; lương nằm ở Phiếu lương. Màn Thưởng điểm cho phép bạn tặng điểm cho học viên mình dạy trong hạn mức tháng của trung tâm, điểm sẽ vào ví phụ huynh kèm lý do.

Quy trình thao tác
Mở Ví để kiểm số dư đã nạp, điểm thưởng, hạn dùng và từng biên lai.
Mở Thưởng điểm, chọn đúng học viên mình dạy, nhập số điểm trong hạn mức và ghi lý do rõ ràng.
Dùng Coaching và Hồ sơ phát triển để ghi mục tiêu, quan sát lớp và chuẩn bị phản hồi.

Lỗi cần tránh
Đừng coi số dư trong ví điểm là lương hoặc dùng ví để đòi khoản không có chứng từ.
Đừng thưởng điểm ngoài hạn mức tháng hoặc cho học viên mình không dạy.

### 12. Sửa hồ sơ, cài đặt thông báo và bảo vệ tài khoản

- Route quay: `/settings`
- Thời lượng đọc: khoảng 5 phút

Sửa hồ sơ, cài đặt thông báo và bảo vệ tài khoản

Giáo viên có thể sửa hồ sơ, ảnh, chữ ký, ngôn ngữ và lựa chọn thông báo. Quyền riêng tư kiểm soát ai thấy hồ sơ; đổi mật khẩu và đăng xuất thiết bị là việc bắt buộc khi dùng máy chung. Đánh giá của phụ huynh hiển thị trong mục Đánh giá để giáo viên phản hồi đúng cách.

Quy trình thao tác
Cập nhật ảnh và chữ ký trước khi gửi báo cáo hoặc phản hồi phụ huynh.
Kiểm lại ngôn ngữ hiển thị để thông báo và nút bấm đúng ngôn ngữ mình đọc.
Trả lời đánh giá bằng dữ kiện lớp học, không tranh luận công khai với phụ huynh.

Lỗi cần tránh
Đừng dùng máy chung mà không đăng xuất; tài khoản giữ dữ liệu lớp và lương.
Đừng đổi thông tin ngân hàng hoặc lương trong hồ sơ cá nhân; gửi yêu cầu cho HR/kế toán.

## Lễ tân vận hành quầy

### 13. Trừ điểm tại quầy, xử lý học thử và tra cứu lớp–lịch–học phí

- Route quay: `/admin/points/pos`
- Thời lượng đọc: khoảng 5 phút

Trừ điểm tại quầy, xử lý học thử và tra cứu lớp–lịch–học phí

Quầy điểm chỉ dùng để trừ điểm bán hàng, không nạp điểm và không sửa số dư; quầy chỉ xuất hiện khi đơn vị có ví điểm. Lớp, lịch và gói học phí ở màn lễ tân là chỉ đọc để trả lời khách; mọi thay đổi giá thuộc chủ đơn vị hoặc kế toán.

Quy trình thao tác
Tại POS, quét hoặc nhập thẻ, đọc tên khách và số dư trước khi trừ điểm.
Tra cứu lớp và lịch để xác nhận còn chỗ; tra cứu gói học phí để báo giá đúng.
Chuyển yêu cầu học thử cho đúng người phụ trách và ghi lại kết quả.

Lỗi cần tránh
Đừng nạp điểm hoặc điều chỉnh ví khách tại quầy lễ tân.
Đừng sửa giá hoặc tạo gói học phí mới để chiều khách.

## Học vụ vận hành chương trình

### 14. Gán giáo viên vào chi nhánh, lớp và lịch; xử lý ngày nghỉ

- Route quay: `/admin/teacher-assignments`
- Thời lượng đọc: khoảng 6 phút

Gán giáo viên vào chi nhánh, lớp và lịch; xử lý ngày nghỉ

Giáo viên thuộc pool của đơn vị gốc. Học vụ gán giáo viên vào chi nhánh trước, rồi vào lớp hoặc lịch cụ thể. Ngày nghỉ khai ở /admin/holidays sẽ chặn tạo buổi mới và cảnh báo buổi đã xếp trùng ngày nghỉ.

Quy trình thao tác
Gán giáo viên vào đúng chi nhánh trước khi gán lớp; kiểm giáo viên dạy nhiều đơn vị.
Khai ngày nghỉ trước khi xếp lịch tháng mới và xử lý buổi trùng bằng đổi lịch hoặc học bù.
Sau khi đổi phân công, mở lịch giáo viên để kiểm không trùng buổi hoặc trùng lớp.

Lỗi cần tránh
Đừng xoá giáo viên khỏi pool khi chỉ muốn gỡ khỏi một chi nhánh.
Đừng xếp lịch vào ngày nghỉ rồi sửa sau; hệ thống đã cảnh báo trước.

### 15. Theo dõi học thử, cảnh báo nghỉ học và chuẩn bị tái ghi danh

- Route quay: `/admin/trials`
- Thời lượng đọc: khoảng 6 phút

Theo dõi học thử, cảnh báo nghỉ học và chuẩn bị tái ghi danh

Ba màn này dùng chung dữ liệu lớp và học viên nhưng trả lời ba câu khác nhau: học thử đã chuyển thành đăng ký chưa, học viên nào có nguy cơ nghỉ, và ai cần được mời tái ghi danh. Học vụ không có màn gói học phí và không sửa giá; khi cần đối chiếu gói, xem thông tin gắn với lớp hoặc hỏi kinh doanh/chủ đơn vị.

Quy trình thao tác
Mỗi tuần mở Rủi ro nghỉ học, lọc theo chi nhánh và xử lý các ca có điểm danh giảm.
Trước khi hết khoá, mở Tái ghi danh, phối hợp kinh doanh và ghi chú cuộc gọi với phụ huynh.
Với học thử, ghi rõ kết quả và chuyển thành đăng ký hoặc đóng lead để không treo dữ liệu.

Lỗi cần tránh
Đừng sửa giá hoặc tạo gói học phí; việc đó thuộc kinh doanh/chủ đơn vị.
Đừng đóng lead học thử mà không ghi lý do; báo cáo sẽ mất nguyên nhân.

## Tư vấn tuyển sinh

### 16. Tra cứu trước khi tư vấn: học viên, lớp, lịch và học phí

- Route quay: `/admin/students`
- Thời lượng đọc: khoảng 6 phút

Tra cứu trước khi tư vấn: học viên, lớp, lịch và học phí

Trước khi hứa với phụ huynh, kiểm bốn thứ: hồ sơ học viên hiện có, lớp còn chỗ, lịch phù hợp và gói học phí đang áp dụng. SALES không mở màn học thử; khi khách muốn học thử, chuyển yêu cầu cho lễ tân hoặc học vụ và ghi chú vào lead.

Quy trình thao tác
Tra cứu học viên theo tên, số điện thoại hoặc mã để tránh tạo trùng.
Mở lớp, lịch và gói học phí để xác nhận còn chỗ, đúng trình độ, không trùng lịch và báo đúng giá.
Khi phụ huynh đồng ý, tạo đăng ký đúng gói và ghi chú kết quả học thử do lễ tân/học vụ chuyển lại.

Lỗi cần tránh
Đừng tự hứa lịch học thử hoặc mở màn /admin/trials; việc đó thuộc lễ tân/học vụ.
Đừng báo giá theo bảng cũ, tự tính giảm giá hoặc xác nhận đã thu tiền.

### 17. Đọc phiếu lương cá nhân và biết việc nào phải chuyển người khác

- Route quay: `/admin/my-payslip`
- Thời lượng đọc: khoảng 5 phút

Đọc phiếu lương cá nhân và biết việc nào phải chuyển người khác

SALES tập trung vào tư vấn, phễu và đăng ký. Xác nhận tiền, sửa giá, cấu hình MoovPass và thay đổi hồ sơ học viên ngoài phạm vi phải chuyển kế toán, chủ đơn vị hoặc học vụ. Phiếu lương cá nhân chỉ xem và tải cho chính mình.

Quy trình thao tác
Mở phiếu lương, kiểm kỳ lương, số buổi và các khoản khấu trừ trước khi tải.
Khi khách hỏi về công nợ hoặc hoá đơn, chuyển kế toán thay vì tự giải thích số liệu.
Đổi mật khẩu định kỳ và không dùng chung tài khoản để giữ đúng dấu vết thao tác.

Lỗi cần tránh
Đừng dùng tài khoản SALES để xem lương hoặc dữ liệu tài chính của người khác.
Đừng hứa hoàn tiền hoặc chuyển lớp khi chưa có xác nhận của người có quyền.

## Kế toán thu tiền và bảng lương

### 18. Đọc doanh thu, tiền giữ hộ và công nợ nội bộ

- Route quay: `/admin/revenue`
- Thời lượng đọc: khoảng 6 phút

Đọc doanh thu, tiền giữ hộ và công nợ nội bộ

Doanh thu và đối soát là hai góc nhìn của cùng dòng tiền. Doanh thu cho biết đã phát sinh bao nhiêu; đối soát cho biết tiền đang nằm ở đâu, ai giữ hộ và còn nợ nội bộ bao nhiêu. Kế toán gắn chi nhánh chỉ thấy phạm vi chi nhánh; gắn root thấy cả chuỗi hoặc tổ hợp.

Quy trình thao tác
Chọn đúng phạm vi và đúng loại tiền trước khi đối chiếu; không cộng nhiều loại tiền làm một.
Đối chiếu tiền giữ hộ, hoa hồng và số phải thu nội bộ theo từng kỳ rồi mới chốt.
Khi lệch, truy nguyên theo giao dịch gốc thay vì sửa số tổng.

Lỗi cần tránh
Đừng dùng royalty MoovPark để suy ra công nợ chi nhánh; hai quan hệ khác nhau.
Đừng chốt kỳ khi còn giao dịch chưa xác nhận hoặc chưa gắn chi nhánh.

### 19. Đối soát ví điểm và kiểm soát người xác nhận tiền

- Route quay: `/admin/points`
- Thời lượng đọc: khoảng 5 phút

Đối soát ví điểm và kiểm soát người xác nhận tiền

Kế toán đối soát ví điểm theo bảng kê và chứng từ, không sửa số dư trực tiếp. Quyền xác nhận chuyển khoản do chủ đơn vị cấu hình tại /admin/payment-permissions; kế toán kiểm danh sách người có quyền và tách nhiệm vụ, không tự mở quyền nếu không được giao. Ví điểm chỉ mở với COMPLEX và CENTER Hyper License.

Quy trình thao tác
Đối chiếu tổng phát hành, tổng sử dụng và tổng điều chỉnh theo kỳ.
Kiểm danh sách người xác nhận với chủ đơn vị; gỡ quyền ngay khi họ đổi vai trò.
Khi có chênh lệch, lập chứng từ điều chỉnh có lý do thay vì sửa tay.

Lỗi cần tránh
Đừng dùng ví điểm để trả lương hoặc cấn trừ học phí.
Đừng tự cấp quyền xác nhận tiền hoặc để một người vừa tạo vừa xác nhận cùng giao dịch.

## Thu ngân quầy điểm

### 20. Một giao dịch chuẩn tại quầy điểm

- Route quay: `/admin/points/pos`
- Thời lượng đọc: khoảng 5 phút

Một giao dịch chuẩn tại quầy điểm

Thu ngân chỉ thao tác trên quầy ví điểm. Mỗi giao dịch gồm bốn bước: nhận diện khách, kiểm số dư, xác nhận món và in biên lai. Chỉ giao dịch do chính mình tạo trong ca mới được huỷ.

Quy trình thao tác
Quét thẻ hoặc nhập mã; đọc tên và số dư trước khi trừ.
Chọn món, kiểm tổng tiền và xác nhận; không tự sửa giá.
In hoặc gửi biên lai, rồi kiểm giao dịch xuất hiện trong lịch sử ca.

Lỗi cần tránh
Đừng nạp điểm, sửa số dư hoặc mở ví khách ở màn khác.
Đừng huỷ giao dịch của người khác hoặc ngoài ca của mình.

### 21. Đối chiếu tiền mặt, biên lai và bảo mật quầy

- Route quay: `/admin/transactions?tab=shift`
- Thời lượng đọc: khoảng 5 phút

Đối chiếu tiền mặt, biên lai và bảo mật quầy

Cuối ca, thu ngân đối chiếu tổng thu, tiền mặt, biên lai và giao dịch huỷ. Mọi chênh lệch phải ghi chú và báo người phụ trách. Không mang dữ liệu khách ra ngoài hoặc dùng tài khoản của người khác.

Quy trình thao tác
Đếm tiền mặt, khớp với tổng ca và giữ biên lai huỷ riêng để giải trình.
Ghi chú giao dịch bất thường và bàn giao ca kế tiếp qua kênh chính thức.
Đăng xuất khỏi thiết bị quầy và không lưu mật khẩu trên máy dùng chung.

Lỗi cần tránh
Đừng tự bù tiền hoặc sửa giao dịch để cân ca; báo người phụ trách.
Đừng chụp hoặc chia sẻ màn hình có thông tin khách cho người ngoài.

