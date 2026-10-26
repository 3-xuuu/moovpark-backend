# Audit nghiệp vụ MoovPark so với vận hành thực tế của trung tâm giáo dục — 2026-10-19

> Trạng thái: hoàn tất ngày 2026-10-19. Chỉ đọc mã nguồn, không chạy ứng dụng hay test. Không commit.

> Dòng trên mô tả lần audit gốc, không phải trạng thái khắc phục. Tiến độ backend
> đến V105, phần tiếp Q13 và guard royalty được theo dõi tại mục 7; FE và kiểm chứng integration
> vẫn còn việc chưa hoàn tất.

## 0. Phạm vi, trạng thái mã nguồn và quy ước

**Phạm vi.** Đánh giá logic nghiệp vụ (không review clean code) của toàn bộ hành trình học viên trong trung tâm giáo dục ngoài công lập: tuyển sinh, học phí, sổ buổi, điểm danh, thay đổi ghi danh, lịch, học vụ, tái tục, phụ huynh, lương, chuỗi, ví điểm, pháp lý, đa quốc gia.

**Mã nguồn được đọc** (working tree ngày 2026-10-19, không chạy ứng dụng, không chạy test):

| Repo | Trạng thái lúc audit |
|---|---|
| `moovpark-backend` | nhánh `main`, sạch, trùng `origin/main` lúc bắt đầu. 82 migration (mới nhất V82), 38 job `@Scheduled`, 268 file test. Trong lúc audit, một phiên làm việc khác đã sửa `scripts/academy/*`, các file seed SQL academy và thêm `V83__academy_cover_images_webp.sql` (khoá học nội bộ cho nhân viên, ngoài phạm vi audit). |
| `moovpark-web` | `main`, nhiều file ảnh/tài liệu bị xoá và vài trang landing đang sửa chưa commit (phiên làm việc khác, không liên quan nghiệp vụ được audit). |
| `moovpark-center-web` | `main`, sạch. (Đề bài gọi "moovpark-school-web"; trên đĩa không có repo đó, repo tương ứng là `moovpark-center-web`.) |
| `moovpark-staff-web`, `moovpark-teacher-web`, `moovpark-family-web` | `main`, sạch. |
| `moovpark-mobile-rn` | `main`, 2 file `app.json` đã sửa (tăng version build). |
| `moovpark-ai-service` | đọc phần liên quan tuyển sinh và nháp báo cáo. |

**Spec.** Các tài liệu `VONG_DOI_HOC_VIEN_PLAN.md`, `HOC_BA_DIEN_TU_PLAN.md`, `TUITION_PLAN.md`, `ROLE_FUNCTION_MAP.md`, `EXECUTIVE_DASHBOARD_PLAN.md` không còn trên đĩa (thư mục `D:\moovpark\docs` rỗng). Audit coi javadoc và comment "WHY" trong code là spec. Spec còn lại trong repo và được dùng: `moovpark-backend/docs/WALLET_POINTS_PLAN.md`, `moovpark-backend/docs/WALLET_RECEIPTS_VAT_PLAN.md`, `moovpark-backend/docs/security/ROLE-*.md`.

**Quy ước trích dẫn.**

- `BE/` = `moovpark-backend/src/main/java/com/moovpark/moovparkbackend/`
- `BE-test/` = `moovpark-backend/src/test/java/com/moovpark/moovparkbackend/`
- `BE-db/` = `moovpark-backend/src/main/resources/db/migration/`
- Mã frontend ghi dạng `<repo>/<đường dẫn>:<dòng>`.
- **[Đã xác minh]**: đã đọc code hoặc test. **[Suy luận]**: kết luận từ cấu trúc code, chưa thấy trực tiếp hành vi.
- Văn bản pháp luật: ghi "đã đối chiếu nguồn" kèm nguồn, hoặc "cần xác minh".

**Mức độ.** P0: sai tiền, mất dữ liệu, rủi ro pháp lý, an toàn trẻ. P1: sai nghiệp vụ gặp hằng ngày. P2: thiếu tính năng mà phần lớn trung tâm cần. P3: cải tiến, tối ưu trải nghiệm.

**Mã finding.** `A<số mảng>-<số thứ tự>`, ví dụ `A4-03` là finding thứ 3 của mảng 4 (điểm danh, nghỉ phép, học bù).

## 1. Tóm tắt điều hành

Audit tìm thấy 71 vấn đề: 5 mức P0, 25 mức P1, 32 mức P2, 9 mức P3. Phần học vụ (học bạ, khung đánh giá, cam kết đầu ra, tái tục) làm tốt hơn mặt bằng thị trường. Rủi ro tập trung ở tiền với phụ huynh, an toàn trẻ, dữ liệu trẻ em, và các việc vận hành hằng ngày.

10 rủi ro lớn nhất:

1. **Trả lại tiền sai cho phụ huynh khi rút lớp hoặc trung tâm huỷ lớp** (A5-01, P0). Nếu phụ huynh đã nạp thêm buổi, hệ thống chia tiền cho cả buổi nạp, nên số tiền ghi có có thể chỉ bằng một nửa giá trị thật — kể cả khi lỗi là của trung tâm.
2. **Không quản lý người đón trẻ** (A9-01, P0). Hệ thống báo "bé đã đến lớp" nhưng không biết ai được phép đón, không ghi nhận bé đã được ai đón về.
3. **Dữ liệu trẻ em chưa đúng luật mới** (A13-01, A13-02, P0). Luật Bảo vệ dữ liệu cá nhân có hiệu lực từ 01/01/2026, nhưng hệ thống không ghi nhận sự đồng ý của phụ huynh theo từng mục đích, và tính năng "AI gợi ý nhận xét" gửi dữ liệu học tập của bé ra máy chủ nước ngoài khi trung tâm chưa có hồ sơ; mức phạt có thể tới 5% doanh thu.
4. **Ví điểm giữ tiền phụ huynh mà chưa có ý kiến luật sư** (A12-01, A12-02, P0/P1). Điểm nạp không hoàn lại, dùng được ở nhiều đơn vị, và tiền học phí khi rút lớp cũng bị đổi thành điểm — có rủi ro về luật thanh toán, luật bảo vệ người tiêu dùng và thuế.
5. **Đổi chính sách là đổi luôn quyền lợi của học viên đang học** (A11-02, A7-02, P1). Hệ thống lưu bản điều khoản phụ huynh đã đồng ý nhưng không dùng; mọi quyết định (tín dụng, học bù, cam kết đầu ra) đọc chính sách mới nhất.
6. **Thu học phí chưa sát thực tế** (A2-01, A2-02, A2-03, A2-04, P1/P2). App báo phụ huynh hạn đóng 7 ngày nhưng hệ thống tự huỷ đơn sau 72 giờ; vào giữa khoá vẫn thu đủ khoá; không có đặt cọc, trả góp, thu theo tháng, nhắc nợ tự động.
7. **Số buổi của bé có thể sai mà không ai biết** (A3-01, A3-02, P1). Giáo viên điểm danh khi thẻ đã hết buổi làm thẻ âm, không ai được báo; giá nạp thêm buổi là một giá chung, không theo lớp đang học.
8. **Điểm danh, đơn nghỉ và học bạ không khớp nhau** (A4-01..A4-04, A7-01, P1). Duyệt đơn nghỉ không hoàn buổi đã trừ; chỉ giáo viên được duyệt đơn; điểm danh sửa được bất cứ lúc nào, kể cả sau khi học bạ đã ký và phát hành.
9. **Lịch học không có ngày nghỉ lễ và không có cách bù cả lớp** (A6-01, A6-02, A4-05, P1). Tạo lịch sinh buổi vào Tết; huỷ buổi chỉ phát quyền học bù cho từng bé, khoá chỉ có một lớp thì không bù được; đổi giờ không báo phụ huynh.
10. **Lương và hoa hồng không dựa trên việc thật** (A10-01, A8-01, P1/P2). Lương theo buổi đếm theo lịch, không theo buổi giáo viên thực dạy (dạy thay, buổi bị huỷ sau khi chốt lương); hoa hồng tái tục không bị thu hồi khi học viên rút.

Ngoài ra cần biết: đếm chỗ không nhất quán làm buổi học có thể vượt sĩ số (A1-06), lead trùng giữa các kênh (A1-01), webhook fanpage bị chặn khi website tắt (A1-02), một học viên chỉ có một phụ huynh trên hệ thống (A9-02).


## 2. Kết quả kiểm chứng các nghi vấn H1–H15

### H1. Ba công thức đếm chỗ khác nhau — **ĐÚNG** [Đã xác minh]

Thực tế có bốn chỗ đếm, ba công thức:

| Nơi dùng | Công thức | Bằng chứng |
|---|---|---|
| Đăng ký mới vào lớp, mời người chờ, học thử (phần cố định) | đang học (`ACTIVE`) + đơn đã duyệt chờ tiền (`PAID`) + lời mời hàng chờ còn hạn + đề nghị tái tục còn hạn | `BE/services/SeatWaitlistService.java:51-58` |
| Duyệt đơn | cùng bốn thành phần trên nhưng viết lại riêng (bản sao, dễ lệch khi sửa một nơi) | `BE/services/impl/RegistrationServiceImpl.java:469-489` |
| Học thử | công thức đầu + học thử đã đặt của chính buổi đó (nếu `trialCountsCapacity`) — **không đếm học bù** | `BE/services/TrialService.java:347-355` |
| Học bù | đang học + học bù đã đặt của buổi đó — **không đếm đơn giữ chỗ, lời mời, đề nghị tái tục, học thử** | `BE/services/MakeupService.java:291-302` |

`FROZEN` được tính là đã rời lớp (cột tính `is_withdrawn = status <> 'ACTIVE'`, `BE-db/V51__enrollment_freeze.sql:13-15`), nên cả bốn chỗ đều nhả chỗ khi bảo lưu.

Có overbooking ở mức buổi học. Ví dụ: lớp 12 chỗ, 10 bé đang học; sale đặt 2 bé học thử buổi 7; lễ tân đặt thêm 2 bé học bù vào buổi 7 → 14 bé trong phòng. Ngược lại học bù cũng có thể lấp vào chỗ đang giữ cho đơn chờ tiền. Ba luồng đều khoá dòng lớp (`findByIdForUpdate`) nên không có lỗi đua, lỗi nằm ở công thức. Test `MakeupIT.bookedMakeupsCountTowardCapacityAndStaffCanBook` (`BE-test/security/MakeupIT.java:259-297`) chỉ khoá trường hợp học bù với học bù; không test nào khoá học bù với học thử hoặc với chỗ giữ.

Đề xuất một nguồn duy nhất (`ClassOccupancyService`):

- `permanentSeatsTaken(classId)` = đang học + đơn giữ chỗ + lời mời hàng chờ + đề nghị tái tục (+ bảo lưu nếu chính sách "bảo lưu giữ chỗ"). Dùng cho đăng ký, duyệt, hàng chờ.
- `sessionOccupancy(scheduleId)` = `permanentSeatsTaken` − học viên có đơn nghỉ đã duyệt (tuỳ chính sách) + học thử của buổi + học bù của buổi. Dùng cho học thử và học bù.

Finding liên quan: A1-06.

### H2. Duyệt đơn nghỉ không đồng bộ lại điểm danh và sổ buổi — **ĐÚNG** [Đã xác minh]

`approveLeaveRequest` chỉ đổi trạng thái đơn và sinh quyền học bù (`BE/services/impl/AttendanceServiceImpl.java:261-279`). Nó không đụng bản ghi `Attendance` đã có và không gọi `SessionLedgerService.applyAttendance`. Buổi chỉ được hoàn khi giáo viên mở lại và lưu điểm danh lần nữa (nhánh `approvedLeave` ở `:80-89` đổi trạng thái thành LEAVE_APPROVED rồi `:126` hoàn buổi). Khi trung tâm bật `absenceConsumesSession`, buổi đã trừ vì ABSENT **không** được hoàn khi đơn được duyệt. Chiều ngược lại cũng hở: đơn bị từ chối không biến thành vắng, vì app giáo viên không ghi dòng điểm danh cho học viên có đơn đang chờ (A4-02). Findings: A4-01, A4-02.

### H3. Đơn nghỉ: không chặn buổi đã qua/đã huỷ; bị từ chối không gửi lại được; chỉ giáo viên duyệt — **ĐÚNG** [Đã xác minh]

- `submitLeaveRequest` chỉ kiểm phụ huynh đúng con, học viên còn trong lớp và chưa có đơn nào cho buổi đó (`AttendanceServiceImpl.java:206-247`); không kiểm ngày, giờ hay trạng thái buổi.
- Điều kiện trùng là "đã có đơn bất kỳ trạng thái" (`:220-222`) → đơn REJECTED chặn gửi lại.
- Duyệt/từ chối gọi `assertAssignedTeacher` (`:264`, `:287`, `:309-314`); endpoint chỉ cho role TEACHER (`BE/controllers/AttendanceController.java:230-237`, `:349-356`). Không có endpoint cho RECEPTION/ACADEMIC.

Finding: A4-03.

### H4. Không có cửa sổ/khoá sửa điểm danh; `recordedByTeacherId` lấy giáo viên của lịch — **MỘT PHẦN** [Đã xác minh]

- Đúng: `recordAttendance` không kiểm ngày buổi, giờ hiện tại, trạng thái CANCELLED, kỳ lương hay kỳ học bạ đã khoá (`AttendanceServiceImpl.java:68-127`). Sửa buổi cũ làm sổ buổi hoàn/trừ lại ngay (`:126`). Kỳ lương không bị ảnh hưởng vì lương theo buổi đếm từ lịch, không từ điểm danh (`BE/repositories/ClassScheduleRepository.java:143-151`), nhưng học bạ đã duyệt thì lệch.
- Chưa đúng như mô tả: `recordedByTeacherId = schedule.getTeacherId()` (`:119`), nhưng `assertAssignedTeacher` (`:73`) đã buộc người gọi phải chính là giáo viên của lịch, nên hai giá trị luôn bằng nhau. Không có đường ghi nào khác ngoài app giáo viên và quét cổng (quét cổng để null có chủ đích). Vấn đề thật của ca dạy thay là: muốn điểm danh thì học vụ phải đổi `teacherId` trên lịch, và khi đó lương cũng đi theo (xem mảng 6, 10).

Finding: A4-04.

### H5. Học viên FROZEN vẫn điểm danh được; bút toán ghi `moovPassKeyId = null` làm sổ và thẻ lệch — **MỘT PHẦN** [Đã xác minh]

- Sai ở vế đầu: `StudentClass.isWithdrawn()` trả `status != ACTIVE` (`BE/models/StudentClass.java:104-107`), cột tính trong DB cũng vậy (`BE-db/V51__enrollment_freeze.sql:13-15`). Vì vậy `assertStudentEnrolled` (`AttendanceServiceImpl.java:316-320`) chặn cả học viên đang bảo lưu. Cổng cũng chặn vì thẻ bị khoá với lý do FROZEN (`BE/services/impl/MoovPassServiceImpl.java:89-90`, `BE/services/EnrollmentChangeService.java:98`).
- Đúng ở vế sau, qua một đường hẹp: bảo lưu không huỷ học bù đã đặt; điểm danh học bù bỏ qua kiểm ghi danh (`AttendanceServiceImpl.java:75-79`) nên bé đang bảo lưu vẫn được điểm danh ở buổi bù. Lúc đó không có thẻ sống → bút toán ghi `moovPassKeyId = null` (`BE/services/SessionLedgerService.java:94-114`), thẻ đang khoá giữ số cũ. Job đối soát chỉ so theo từng thẻ có bút toán (`BE/repositories/SessionLedgerRepository.java:51-58`) nên không phát hiện.

Finding: A3-03.

### H6. `applyAttendance` không chặn/cảnh báo khi hết buổi; nghiệp vụ "nợ buổi" — **ĐÚNG** [Đã xác minh]

`applyAttendance` cộng `delta` vào `remainingSessions` mà không kiểm số dư (`SessionLedgerService.java:80-115`); không có ràng buộc CHECK trong DB. Quét cổng thì chặn khi `remainingSessions <= 0` (`MoovPassServiceImpl.java:574-575`). Hệ thống không có khái niệm "nợ buổi": không báo, không giới hạn, không báo cáo; khi nạp thêm thì số âm tự bị trừ vào phần nạp mà không giải thích. Nhắc sắp hết buổi chỉ chạy cho lớp ROLLING và dùng ngưỡng cấu hình chung, bỏ qua chính sách `renewal.lowBalanceThreshold` của trung tâm (`BE/services/LowBalanceReminderJob.java:33`). Finding: A3-01.

### H7. Học bù: hạn không dừng khi bảo lưu; hạn = bế giảng; chỉ bù lớp cùng khoá, không khớp tiến độ; không có bù online/1-1; `expire()` dùng `LocalDate.now()` — **ĐÚNG** [Đã xác minh]

- Javadoc thừa nhận "Đang bảo lưu thì chưa dừng đồng hồ hạn dùng" (`BE/services/MakeupService.java:45`).
- `expiresOn = endDate` nếu lớp có ngày bế giảng sau buổi nghỉ, nếu không thì `ngày nghỉ + expiryDays` (`:132-134`) → nghỉ sát cuối khoá chỉ còn 1–2 ngày.
- Lớp đích phải cùng `courseId` và khác lớp gốc (`:226-230`); truy vấn ứng viên không lọc theo bài học (`BE/repositories/ClassScheduleRepository.java:255-257`), dù `ClassScheduleLesson` có sẵn liên kết buổi–bài.
- Không có loại buổi bù riêng/online/1-1.
- `expire()` so với `LocalDate.now()` (`:344-350`), trong khi `assertCanBook` dùng `clock.today(...)`. Job chạy 02:15 UTC (`BE/services/MakeupRightExpiryJob.java:29`) = 09:15 giờ VN nên ở VN chưa gây lỗi; với trung tâm ở múi giờ âm (Mỹ), quyền có thể bị hết hạn trước nửa đêm ngày cuối theo giờ địa phương.

Findings: A4-05, A4-06.

### H8. Múi giờ cứng — **ĐÚNG** (số lượng khớp: 16 chỗ `plusHours(7)` trong code, 21 chỗ `Asia/Ho_Chi_Minh` gồm 2 chỗ đúng cho VNPAY và 1 comment, 52 chỗ `LocalDate.now()` trong services) [Đã xác minh]

Phân loại theo ảnh hưởng nghiệp vụ với trung tâm ngoài GMT+7:

| Nhóm | Vị trí | Ảnh hưởng | Mức |
|---|---|---|---|
| "Hôm nay" theo ngày máy chủ trong thao tác có hậu quả tiền/lương | `BE/services/ClassCancellationService.java:118-122` | Huỷ lớp trước 7:00 sáng giờ VN thì huỷ cả buổi đã dạy hôm qua (A5-03). | P1 |
| Ngày nghiệp vụ theo ngày máy chủ | `BE/services/impl/TuitionChargeServiceImpl.java:150` (hạn đóng), `BE/services/impl/CollectionHubServiceImpl.java:88` (quá hạn), `BE/services/MakeupService.java:346` (hết hạn học bù), `BE/services/EnrollmentChangeService.java:92`, `:155` (bảo lưu), `BE/services/RenewalOfferService.java:175`, `:273` (hạn ưu đãi sớm), `BE/services/PlacementTestService.java:213`, `:292` (hạn kết quả test), `BE/services/impl/KpiServiceImpl.java:201` và cohort tháng (`:533`), `BE/services/impl/LeadServiceImpl.java:1124` ("hết hôm nay" = 7:00 sáng VN), `BE/services/ClassEndDetectionJob.java:24`, `BE/services/OutputGuaranteeJob.java:23`, `BE/services/FreezeEndReminderJob.java:45` | Lệch tối đa một ngày quanh nửa đêm; ở VN lệch 7 giờ; với múi giờ âm (Mỹ) quyền/ưu đãi có thể hết hạn trước ngày cuối. | P3 (P2 nếu có tenant ở châu Âu/Mỹ) |
| So giờ treo tường của buổi/lịch với giờ máy chủ | `BE/services/PlacementTestService.java:81`, `:107`, `:135` (`scheduledAt` so với `LocalDateTime.now()`) | Đặt lịch test "trong quá khứ" vẫn lọt ở VN; tenant UTC− bị chặn nhầm. | P3 |
| Mốc lưu bằng giờ VN trong khi cột khác là giờ máy chủ | `BE/models/MoovPassKey.java:200`, `:246`; `BE/services/TrialService.java:396`; `BE/services/impl/GuestOrderServiceImpl.java:674`; `BE/services/impl/MoovPassKeyServiceImpl.java:861`; `BE/services/impl/MoovPassServiceImpl.java:489`, `:580`, `:731` | Hạn dùng vé ngày/vé vào (30 ngày, 24 giờ) vẫn đúng vì so cùng hệ +7; nhưng giao diện (vốn coi giờ BE là UTC) hiện lệch +7 giờ; thứ tự thời gian lẫn giữa các bảng sai. | P3 |
| "Hôm nay" theo +7 cho sự kiện | `BE/models/Event.java:154`; `BE/services/impl/EventCheckInServiceImpl.java:82`, `:105`; `BE/services/impl/TenantServiceImpl.java:189`, `:1045` | Sự kiện ở SG/MY lệch 1 giờ quanh nửa đêm; châu Âu/Mỹ lệch nhiều giờ (check-in sai ngày, sự kiện ẩn sớm/muộn). | P3 |
| Job và ranh giới ngày của ví điểm, khảo sát, báo cáo tuần chạy theo giờ VN cho mọi tenant | `BE/services/points/PointBonusExpiryJob.java:26`, `PointStaffAllowanceService.java:70-76`, `PointRewardJob.java:55-61`, `PointCardService.java:54` (hạn mức ngày), `PointCampaignService.java:45` (ngày chiến dịch), `PointTopupCleanupJob.java:32`, `PointBalanceReconciliationJob.java:26`, `PointBonusExpiryWarningJob.java:60-63`; `BE/services/CourseEndSurveyJob.java:18`; `BE/services/ExecutiveWeeklySummaryJob.java:44`, `:60`; `BE/services/TeacherMissingDataReminderJob.java:28`; `BE/services/impl/EmailServiceImpl.java:259` | Tenant khác múi giờ nhận job/ranh giới ngày theo giờ VN. | P3 |
| Đúng, không cần sửa | `BE/services/payment/impl/VnPayGateway.java:74`, `VnPayTuitionGateway.java:99` (VNPAY yêu cầu GMT+7) | — | — |

Đã dùng đúng `TenantClock`/múi giờ tenant: `TrialService`, `MakeupService` (trừ `expire()`), `ClassEndService.isEnded`, quét cổng (`MoovPassServiceImpl` dùng `LocalDate.now(zone)`), `AdmissionReminderJob` (quét dư ±1 ngày rồi lọc theo giờ trung tâm), `OutputGuaranteeService`. Hai bộ suy múi giờ chưa thống nhất: `TenantClock.zoneOf` lấy quốc gia của trung tâm mẹ khi chi nhánh chưa khai, còn `MoovPassServiceImpl.resolveZoneForPartner` (`:451`) rơi thẳng về mặc định Singapore. `TimeZoneResolver` chỉ có WIB cho Indonesia (`BE/utils/TimeZoneResolver.java:41`) và mặc định `Asia/Singapore` khi thiếu quốc gia (`:147`).

Finding: A14-01 (và A5-03).

### H9. Học phí: một charge mỗi đơn, không prorate, thiếu trả góp/thu tháng/giảm anh chị em/phí trễ/đặt cọc, `dueDate` theo ngày máy chủ — **ĐÚNG** [Đã xác minh]

- Một phiếu thu mỗi đơn: `existsByRegistrationRequestIdAndStatusNot(..., CANCELLED)` chặn phiếu thứ hai (`BE/services/impl/TuitionChargeServiceImpl.java:108-111`).
- Không tính theo buổi còn lại: số tiền = giá ghi đè của lớp hoặc `TuitionPlan.resolveAmount(class.numberOfSessions)` (`TuitionChargeServiceImpl.java:124`, `BE/models/TuitionPlan.java:97-106`); số buổi = `plan.sessions` hoặc `class.numberOfSessions` (`:151`). Thẻ buổi học: số buổi = số nhân viên gõ lúc xác nhận tay, nếu không thì `numberOfSessions` của lớp (`BE/services/impl/MoovPassKeyServiceImpl.java:292-294`, `:345-349`). Luồng phụ huynh trả online lấy `charge.sessions` (đủ khoá). Lớp không có lịch và không có cấu hình thì rơi về hằng số 10 buổi (`:372`).
- Trả góp, thu tháng, giảm anh chị em: chưa có; comment thừa nhận (`BE/dto/request/GenerateTuitionChargeRequest.java:16-17`, `BE/models/enums/TuitionChargeType.java:7-18`). Phí trễ hạn, đặt cọc: không có code nào (tìm `deposit`, `installment`, `late` chỉ ra mã của gói SaaS).
- `dueDate = LocalDate.now().plusDays(dueDays)` theo ngày máy chủ UTC (`TuitionChargeServiceImpl.java:150`); trạng thái "quá hạn" cũng so với `LocalDate.now()` (`BE/services/impl/CollectionHubServiceImpl.java:88`, `:158-160`). Ở VN, phiếu tạo từ 0:00 đến 7:00 sáng bị lùi một ngày.
- Phát hiện thêm khi kiểm H9: hạn đóng và hạn giữ chỗ lệch nhau, phiếu thu bị huỷ trước hạn đóng (A2-01).

Findings liên quan: A2-01 đến A2-06.

### H10. Mã loại thẻ không thống nhất (`PassType` vs `PassTypePolicy` vs `== 3`) — **MỘT PHẦN** [Đã xác minh]

- Enum `PassType` (DAILY=1, SESSION=2, `BE/models/enums/PassType.java:6-22`) không có import hay tham chiếu nào trong code → mã chết, nhưng gây hiểu nhầm; comment `BE/dto/request/AuthRequests.java:59` vẫn nói ClassPass là `PassType == 2`.
- Mọi chỗ chạy thật đều dùng cùng một quy ước với `PassTypePolicy` (ENTRY=1, DAY=2, SESSION=3): `MoovPassKey.isTimeExpired` (`BE/models/MoovPassKey.java:287-305`), quét cổng (`MoovPassServiceImpl.java:568-634`), sổ buổi (`SessionLedgerService.java:57`), nạp thêm, đơn website (`GuestOrderServiceImpl.java:656-658`), cấu hình giá (`KeyConfigServiceImpl.java:275-309`). Khoảng 20 chỗ so số ma.
- Không tìm thấy chỗ phân loại nhầm lúc chạy. Một ngoại lệ có chủ đích: vé học thử phát loại 1 (ENTRY) cả ở cây CENTER (`BE/services/TrialService.java:393`), không đi qua `PassTypePolicy.assertAllowed`.

Finding: A3-05.

### H11. `isReversal()` thiếu các loại đảo của ví điểm → doanh thu thuần bị cộng dư — **SAI ở ý chính, nhưng có lỗi khác** [Đã xác minh]

- `isReversal()` chỉ gồm `REGISTRATION_REVERSAL`, `EVENT_TICKET_REVERSAL`, `ENROLLMENT_REFUND` (`BE/models/enums/RevenueSourceType.java:124-126`). Việc không gồm các dòng của ví điểm là cố ý và có lý do ghi trong javadoc (`:76-79`, `:91`): huỷ đơn tiêu điểm thì tiền quay lại ví khách; huỷ nạp nhầm thì tiền rời két thật.
- `isReversal()` chỉ được dùng để tạo `REVERSAL_TYPES` cho các view "tiền đang giữ" và chia theo chi nhánh (`BE/services/impl/RevenueLedgerServiceImpl.java:59-60`, `:598`, `:628`, `:673`). Ở các view này, `POINT_TOPUP_VOID` và `POINT_REFUND` (số âm) được cộng vào → đúng, vì tiền đã trả lại khách.
- Trang Doanh thu (`getSummaryForPartner`, `RevenueLedgerServiceImpl.java:463-520`) cộng **mọi** dòng gồm cả dòng đảo → doanh thu thuần không bị cộng dư vì ví điểm.
- Lỗi thật nằm ở chỗ khác: dashboard điều hành dùng danh sách loại trừ viết cứng trong SQL `NOT IN ('REGISTRATION_REVERSAL','EVENT_TICKET_REVERSAL')` (`BE/repositories/RevenueLedgerRepository.java:30`, `:418`), khác với cả trang Doanh thu lẫn `isReversal()`. Hệ quả: đơn bị huỷ đảo toàn bộ vẫn được tính vào doanh thu của dashboard; còn `ENROLLMENT_REFUND` lại bị trừ. Ba màn hình, ba định nghĩa (A2-10).
- Ghi chú: rút lớp có ghi có vào ví sinh đồng thời `ENROLLMENT_REFUND` (âm) và `POINT_TOPUP` (dương) (`BE/services/points/PointTopupService.java:417-446`), nên tổng doanh thu không đổi nhưng chuyển từ "học phí" sang "bán điểm". Xem rủi ro thuế ở mảng 12.

### H12. Hai state machine song song `StudentStatus` và `EnrollmentStatus` — **MỘT PHẦN** [Đã xác minh]

- Có đồng bộ: mọi thay đổi ghi danh đi qua `EnrollmentService` và gọi `refreshStudentStatus` (`BE/services/EnrollmentService.java:163-188`): còn lớp sống → "đang học"; không còn nhưng có lớp bảo lưu → "bảo lưu"; có lớp hoàn thành → "đã học xong"; còn lại → "đã nghỉ".
- Vẫn có trạng thái mâu thuẫn:
  - Sửa tay qua `updateStudent`/`toggleStatus` gán bất kỳ trạng thái hợp lệ mà không nhìn ghi danh (`BE/services/impl/StudentServiceImpl.java:322`, `:343-355`) → "Currently studying" trong khi mọi ghi danh đã WITHDRAWN là làm được, và tồn tại tới lần đổi ghi danh kế tiếp.
  - Tạo học viên không truyền trạng thái thì mặc định "Currently studying" (`:240`) dù chưa có ghi danh.
  - Lớp COHORT đã qua ngày kết thúc nhưng học vụ chưa chốt rà soát: ghi danh vẫn ACTIVE, không có kết quả → học viên vẫn "đang học" vô hạn (`deriveStatus` chỉ coi là xong khi có `completionResult`).
  - "Pending enrollment" không có hạn.
- Hệ quả: quota gói, cổng đăng nhập app phụ huynh, danh sách rủi ro rời bỏ đọc `StudentStatus` nên lệch theo.

Finding: A5-07.

### H13. `EnrollmentExitPolicy` lấy mặc định từ config; call site có đọc `academic_policies` theo trung tâm không — **SAI (call site có đọc)**, nhưng nhiều khoá chính sách khác không được đọc [Đã xác minh]

- Nơi duy nhất gọi `suggest(...)` là `EnrollmentChangeService.exitFacts` (`BE/services/EnrollmentChangeService.java:276-280`), truyền `withdrawal.creditMinRemainingPercent` và `withdrawal.adminFeePercent` đọc từ `academic_policies` theo ROOT → BRANCH → COURSE, chỉ rơi về config (50%, 0%) khi trung tâm chưa đặt. Cả xem trước lẫn thực hiện rút lớp đều đi qua `exitFacts`.
- Nhưng: nhiều khoá có trong gói chính sách (`src/main/resources/report-packs/global-default.json:9-16`, `vn.json`) và được validate, mà không có code nào đọc: `registration.approvalMode`, `registration.waitlistEnabled`, `registration.waitlistOfferHours`, `withdrawal.noticeDays/refundRule/refundAs`, `attendance.lateCountsPresent`, `makeup.centerCancelRule`, `freeze.keepsSeat/requiresEvidence/noticeDays`, `completion.requireFinalTest/certificateAutoSuggest`, `renewal.windowDaysBeforeEnd/lowBalanceThreshold`. Áp gói cho trung tâm thì các giá trị này nằm trong chính sách nhưng không có hiệu lực (A11-01).
- Gói `global-default` đặt `attendance.absenceConsumesSession = true`, ngược với mặc định trong code là `false` (`BE/services/SessionLedgerService.java:41-48`); gói `vn` không có nhóm `attendance`. Trung tâm ngoài VN bấm "áp gói" sẽ âm thầm bật "vắng không phép trừ buổi".
- Cách tính giá trị mỗi buổi khi rút lớp có lỗi tiền riêng (A5-01).

### H14. `Student.parentId` chỉ một giá trị; mô hình nhiều người giám hộ — **ĐÚNG** [Đã xác minh]

- `Student.parentId` là một cột đơn (`BE/models/Student.java:26-27`). Không có bảng người giám hộ/người đón; `ParentClass` (`BE/models/ParentClass.java`) chỉ là bảng nối phụ huynh–lớp cũ.
- Mọi kiểm quyền của phụ huynh so bằng `student.getParentId()`: đơn nghỉ (`BE/services/impl/AttendanceServiceImpl.java:212`), xem điểm danh (`:392`), đăng ký (`BE/services/impl/RegistrationServiceImpl.java:354`), phiếu thu (`BE/services/impl/TuitionChargeServiceImpl.java:449`), quyền học bù (`BE/services/MakeupService.java:181`). Thông báo chỉ gửi cho một người (`BE/services/EnrollmentNotifier.java:32-41`).
- Một phụ huynh nhiều con: có (nhiều `Student` cùng `parentId`). Một con nhiều người giám hộ, ông bà đưa đón, giới hạn quyền khi bố mẹ ly thân: không có.

Findings: A9-01, A9-02.

### H15. Comment lỗi encoding (mojibake) — **ĐÚNG, chỉ trong comment** [Đã xác minh]

Quét các mẫu `á»`, `Æ°`, `Ä‘`, `â€…`, `Ã¡`, `Ã¢`, `Ã©`… trong `.java/.sql/.ts/.tsx/.json/.md/.yml` của 8 repo (bỏ `node_modules`, `build`, `.next`):

- `moovpark-backend`: 25 file, toàn bộ trong `BE/models/` — nhiều nhất `Partner.java` (24 dòng), `TenantSetting.java` (18), `GuestOrder.java` (16), `RegistrationRequest.java` (14), `CenterKeyConfig.java` (9), `EventRegistration.java` (8); còn lại 1–5 dòng: `Testimonial`, `Investment`, `Invoice`, `Message`, `Event`, `TeacherRequest`, `Student`, `Stat`, `Report`, `GalleryImage`, `CourseData`, `TranslationReview`, `TenantMapPin`, `Teacher`, `SafetyPillar`, `Parent`, `Notification`, `Lesson`, `Course`.
- `moovpark-web`: 1 file (`src/app/admin/(dashboard)/keys/_components/config-form-modal.tsx:35`, comment).
- Các repo còn lại: 0. Migration SQL và file resource: 0.
- Không có dòng mojibake nào nằm ngoài comment (đã lọc dòng bắt đầu bằng `//`, `*`, `/*`) → không ảnh hưởng dữ liệu hay giao diện; chỉ làm mất "spec trong comment" của các entity cốt lõi (ví dụ javadoc của `Student`, `Parent`, `Partner`). Mức P3; sửa bằng cách chuyển mã lại từ Windows-1252 sang UTF-8 cho đúng các file trên.


## 3. Bảng findings

| ID | Mảng | Mức | Mô tả | Bằng chứng | Kịch bản | Tác động | Đề xuất | Effort | Cần chủ TT chốt? |
|---|---|---|---|---|---|---|---|---|---|
| A1-01 | 1 Tuyển sinh | P1 | Chỉ luồng AI chat chống trùng lead (7 ngày, cùng node). Form website, webhook, nhập tay và đặt học thử công khai luôn tạo lead mới. Màn hồ sơ 360° chỉ liệt kê lead trùng, không chặn, không gộp. | `BE/services/impl/LeadServiceImpl.java:235-273`, `:786-822`, `:889-901`; `BE/services/LeadParentProfileService.java:136-157` | Mẹ bé An điền form website sáng thứ Hai, chiều gọi hotline, tối để lại số trên fanpage → 3 lead. Hai SALES cùng nhận, cùng gọi. Báo cáo phễu đếm 3 lead nên tỉ lệ chuyển đổi bị kéo xuống. | Phụ huynh bị gọi trùng; KPI và hoa hồng sale sai; tranh chấp giữa sale | Khi tạo lead từ mọi nguồn: tìm lead đang mở (không WON/LOST) cùng hash SĐT/email trong cây → ghi hoạt động "quay lại qua kênh X" vào lead cũ và báo người phụ trách; thêm thao tác gộp lead. | M | Đã chốt Q20 |
| A1-02 | 1 Tuyển sinh | P1 | Webhook fanpage/Zalo bị chặn khi website của trung tâm không mở. Comment nói webhook CỐ Ý không qua luật này, code thì có. | `BE/services/impl/LeadServiceImpl.java:787-791`; `BE/controllers/PublicLeadController.java:94-126`; `BE/services/PublicWebsitePolicy.java:102-124` | Trung tâm gói Professional chưa mua add-on Website (hoặc add-on hết hạn, hoặc đang Trial) chạy Facebook Lead Ads đổ về webhook → mọi lead nhận 404 "Tenant not available", không vào phễu. | Mất lead đã trả tiền quảng cáo | Webhook chỉ kiểm tenant tồn tại + chữ ký HMAC, không gọi `requireOpenPublicSite`; tách hàm `submitFromWebhook` riêng như comment mô tả. | S | N |
| A1-03 | 1 Tuyển sinh | P2 | Đổi stage tự do; LOST không có lý do; chủ trường đổi thẳng sang WON không cần học viên và lớp. | `BE/services/impl/LeadServiceImpl.java:278-303`; `BE/dto/request/LeadRequests.java:110-113` | Cuối tháng chủ trung tâm muốn biết vì sao 40% lead mất (giá, lịch, xa nhà, chọn nơi khác) → hệ thống không có dữ liệu để trả lời. | Không cải thiện được tuyển sinh | Bắt buộc `lostReason` (danh mục) + ghi chú khi chuyển LOST; WON chỉ đi qua convert, hoặc gắn cờ "chốt ngoài hệ thống". | S | Đã chốt Q32 |
| A1-04 | 1 Tuyển sinh | P2 | KPI SLA phản hồi bỏ qua lead chưa ai liên hệ và tính phút liên tục 24/7. | `BE/services/impl/KpiServiceImpl.java:70`, `:557`, `:594-615` | SALES A bỏ mặc 10/20 lead, gọi 10 lead còn lại trong 30 phút → KPI hiện trung bình 30 phút, 0 vi phạm. Lead vào lúc 22:00, gọi lúc 8:15 sáng hôm sau → tính vi phạm 615 phút dù trung tâm đóng cửa ban đêm. | KPI và thưởng sale sai | Lead quá SLA mà chưa có liên hệ thì tính là vi phạm; tính SLA theo giờ làm việc của chi nhánh. | M | Đã chốt Q30 |
| A1-05 | 1 Tuyển sinh | P2 | Không kiểm tuổi/trình độ khi đăng ký vào lớp. `Course.minAge/maxAge/level` chỉ dùng để gợi ý; kết quả test đầu vào không gắn vào đơn đăng ký. | `BE/models/Course.java:37-58`; `BE/services/impl/RegistrationServiceImpl.java:350-395`; `BE/services/impl/CourseRenewalServiceImpl.java:176`; `BE/services/PlacementTestService.java:270-285` | Phụ huynh tự đăng ký bé 4 tuổi vào lớp "Kids 8–10" trên app; lễ tân duyệt hàng loạt cuối ngày → bé vào sai lớp, giáo viên phát hiện ở buổi 1. | Trải nghiệm phụ huynh; phải chuyển lớp, xử lý tiền | Cảnh báo ở bước duyệt (tuổi ngoài khoảng, chưa có test hoặc kết quả hết hạn, level không khớp) + bắt nhập lý do khi vượt; app phụ huynh chỉ hiện lớp hợp tuổi. | M | Đã chốt Q21 |
| A1-06 | 1 Tuyển sinh / 4 Học bù | P1 | Ba công thức đếm chỗ khác nhau (H1) → một buổi học có thể vượt sĩ số. | `BE/services/SeatWaitlistService.java:51-58`; `BE/services/impl/RegistrationServiceImpl.java:469-489`; `BE/services/TrialService.java:347-355`; `BE/services/MakeupService.java:291-302` | Lớp 12 chỗ, 10 bé đang học. Sale đặt 2 bé học thử buổi 7 (học thử thấy còn 2 chỗ). Lễ tân đặt tiếp 2 bé học bù vào buổi 7 (học bù không đếm học thử) → buổi 7 có 14 bé. | Chất lượng buổi học, an toàn phòng học, phụ huynh phàn nàn | Một `ClassOccupancyService` duy nhất: chỗ cố định (đang học + đơn giữ chỗ + lời mời) và chỗ theo buổi (chỗ cố định − nghỉ có phép nếu chính sách cho + học thử + học bù). | M | N |
| A1-07 | 1 Tuyển sinh | P2 | Giới hạn "1 buổi học thử miễn phí mỗi lead" bị lách qua đặt chỗ công khai, vì mỗi lần đặt tạo một lead mới. | `BE/services/TrialService.java:171-175`, `:196-218`; `BE/repositories/TrialBookingRepository.java:59-67` | Phụ huynh đặt học thử trên website 3 tuần liền với cùng SĐT → 3 lead, 3 buổi học thử miễn phí, mỗi lần chiếm 1 chỗ của lớp. | Chiếm chỗ, mất doanh thu nhỏ | Đếm giới hạn học thử theo hash SĐT/email + tên bé trong cây, không theo `leadId`. | S | Đã chốt Q22 |
| A1-08 | 1 Tuyển sinh | P2 | Không có nguồn REFERRAL và người giới thiệu. | `BE/models/enums/LeadSource.java:4-14` | Phụ huynh cũ giới thiệu bạn → sale chọn OTHER, không gắn được người giới thiệu → không trả thưởng giới thiệu, không đo được kênh truyền miệng. | Marketing; giữ chân phụ huynh cũ | Thêm `REFERRAL` + `referrerParentId`; thưởng điểm khi lead được giới thiệu nhập học. | S | Đã chốt Q23 |
| A1-09 | 1 Tuyển sinh | P3 | Lead chỉ có một tên con, không có ngày sinh, trường, trình độ; tuổi lấy từ AI chat chỉ nằm trong ghi chú tự do. | `BE/models/Lead.java:69-71`, `:92-95`; `BE/services/impl/LeadServiceImpl.java:874-884` | Gia đình 2 con hỏi 2 khoá → 2 lead rời rạc; không lọc được lead theo độ tuổi để mời khi mở lớp mới. | Hiệu quả sale | Bảng `lead_children` (tên, ngày sinh, trình độ, trường). | M | N |
| A1-10 | 1 Tuyển sinh | P3 | Hàng chờ chỉ theo thứ tự đến trước; không ưu tiên học viên cũ hay anh chị em; phụ huynh không thấy vị trí của mình. | `BE/repositories/RegistrationRequestRepository.java:71-79` | Em ruột của học viên đang học xếp sau 5 gia đình mới → không vào được lớp cùng giờ với anh. | Giữ chân | Thêm mức ưu tiên (cờ + lý do) do học vụ đặt; hiện vị trí hàng chờ trong app. | S | Đã chốt Q33 |
| A1-11 | 1 Tuyển sinh | P3 | Thông báo lỗi khi xoá đơn đã duyệt chờ tiền vẫn nói "chưa có API huỷ", dù `cancelAwaitingPayment` đã có. | `BE/services/impl/RegistrationServiceImpl.java:301-335` so với `:569-598` | Lễ tân xoá đơn chờ tiền → nhận lời nhắn "liên hệ đội kỹ thuật" thay vì được chỉ tới nút huỷ. | Hỗ trợ khách hàng | Sửa message trỏ tới thao tác "Huỷ đơn chờ thanh toán". | S | N |
| A1-12 | 1 Tuyển sinh | P3 | Chốt lead mà không chọn giới tính thì học viên mặc định là nam. | `BE/models/Student.java:57-60`; `BE/dto/request/LeadRequests.java:159` | Bé gái được tạo từ lead thiếu thông tin → báo cáo theo giới tính và cách xưng hô trong thông báo sai. | Chất lượng dữ liệu | Thêm giá trị "chưa rõ" thay vì mặc định MALE. | S | N |
| A2-01 | 2 Học phí | P1 | Hạn đóng hiển thị cho phụ huynh (`dueDate` = hôm nay + `dueDays` của gói) không ăn khớp với hạn giữ chỗ (mặc định 72 giờ). Hết hạn giữ chỗ thì job huỷ luôn phiếu thu còn trong hạn. | `BE/services/impl/TuitionChargeServiceImpl.java:150`; `BE/services/impl/RegistrationServiceImpl.java:114-115`, `:600-620`; `BE/services/RegistrationPaymentCleanup.java:98-110` | Duyệt đơn 9:00 thứ Hai (giữ chỗ tới 9:00 thứ Năm). Lễ tân chọn gói có hạn đóng 7 ngày → app báo "hạn đóng thứ Hai tuần sau". Phụ huynh định trả thứ Sáu khi có lương → 9:05 thứ Năm job chuyển đơn sang EXPIRED, huỷ phiếu thu, chỗ chuyển cho người chờ. | Mất học viên; phụ huynh mất niềm tin | Khi sinh phiếu thu: kéo hạn giữ chỗ tới cuối ngày `dueDate`, hoặc chặn `dueDate` không vượt hạn giữ chỗ; hiển thị một hạn duy nhất. | S | Đã chốt Q4 |
| A2-02 | 2 Học phí | P1 | Vào giữa khoá COHORT vẫn tính đủ giá và đủ số buổi (H9). Muốn tính theo buổi còn lại, nhân viên phải tự gõ số buổi lúc xác nhận tay và tự giảm giá, nhưng giảm vượt trần 20% thì phải chủ trung tâm. | `BE/models/TuitionPlan.java:97-106`; `BE/services/impl/TuitionChargeServiceImpl.java:124`, `:151`; `BE/services/impl/MoovPassKeyServiceImpl.java:292-294`, `:345-349` | Lớp COHORT 12 buổi, 3.600.000đ. Bé A vào từ buổi 5 → phiếu thu 3.600.000đ, thẻ 12 buổi. Lớp hết sau buổi 12, bé còn 4 buổi "dư" và chịu luật buổi dư (chuyển hoặc mất). Muốn thu 2.400.000đ (8 buổi) thì phải giảm 33% → vượt trần của lễ tân. | Thu sai tiền; tranh chấp với phụ huynh | Thêm chế độ tính theo buổi còn lại cho COHORT: số buổi = buổi còn lại tính từ ngày vào, giá = giá/buổi × buổi còn lại (làm tròn theo tiền tệ); thẻ phát đúng số buổi còn lại. | M | Đã chốt Q3 |
| A2-03 | 2 Học phí | P2 | Không có trả góp, chia đợt, đặt cọc. Mỗi đơn chỉ một phiếu thu; xác nhận thanh toán = vào lớp ngay với toàn bộ số buổi; chứng từ chuyển khoản được duyệt như đã trả đủ. | `BE/services/impl/TuitionChargeServiceImpl.java:108-111`; `BE/services/impl/RegistrationServiceImpl.java:790-855`, `:1320-1366` | Khoá IELTS 18.000.000đ, phụ huynh xin đóng 2 đợt (9 triệu bây giờ, 9 triệu sau 1 tháng) → hệ thống chỉ có hai lựa chọn: xác nhận đủ (mất dấu khoản còn nợ) hoặc chờ (đơn hết hạn giữ chỗ). Đặt cọc 1.000.000đ giữ chỗ lớp khai giảng sau 3 tuần → không có khái niệm. | Thất thoát công nợ; mất học viên giá trị cao | Lịch thanh toán nhiều đợt trên phiếu thu; vào lớp khi đóng đợt 1 (theo chính sách); cọc = đợt 1 có ý nghĩa giữ chỗ; đợt quá hạn → nhắc → khoá. | L | Đã chốt Q5 |
| A2-04 | 2 Học phí | P2 | Lớp ROLLING không có thu theo tháng; chỉ có mua thêm buổi (top-up). Comment thừa nhận chưa làm. | `BE/models/enums/TuitionChargeType.java:7-18` | Lớp piano học liên tục, học phí 1.200.000đ/tháng → lễ tân phải nhớ tạo top-up từng tháng cho từng bé, dễ sót tháng. | Thất thu | Bộ sinh phiếu thu hằng tháng cho ROLLING (ngày 1, tính theo ngày cho tháng đầu, dừng khi bảo lưu/rút). | L | Đã chốt Q6 |
| A2-05 | 2 Học phí | P2 | Không có luật giảm giá anh chị em, combo, voucher; chỉ có giảm tay (trần % của nhân viên) và ưu đãi tái tục sớm. | `BE/dto/request/GenerateTuitionChargeRequest.java:16-17`; `BE/services/impl/TuitionChargeServiceImpl.java:129-148` | Chính sách giảm 10% cho bé thứ hai → mỗi lần lễ tân tự gõ, người quên người nhớ; chủ không kiểm được ai được giảm vì sao. | Sai tiền; khó kiểm soát | Danh mục luật giảm giá (anh chị em, combo, trung thành, voucher) có thứ tự ưu tiên và quy tắc cộng dồn, tự áp kèm mã lý do. | M | Đã chốt Q7 |
| A2-06 | 2 Học phí | P2 | Không nhắc nợ: chỉ báo một lần lúc tạo phiếu thu; "quá hạn" chỉ để hiển thị. | `BE/services/impl/TuitionChargeServiceImpl.java:272-294`; `BE/services/impl/CollectionHubServiceImpl.java:158-160` | 30 phiếu quá hạn → kế toán gọi từng phụ huynh; không có lịch sử đã nhắc. | Thất thu, tốn công | Lịch nhắc theo chính sách (D-3, D0, D+3, D+7), nút "nhắc" thủ công, báo chủ khi quá X ngày. | M | Đã chốt Q34 |
| A2-07 | 2 Học phí | P2 | Doanh thu ghi một lần lúc thu tiền (cơ sở tiền mặt); không có báo cáo doanh thu đã thực hiện theo buổi đã dạy. | `BE/services/impl/RegistrationServiceImpl.java:1343`; `BE/services/impl/RevenueLedgerServiceImpl.java:80-115` | Tháng 9 thu 600 triệu cho khoá 3 tháng → dashboard tháng 9 lãi lớn, tháng 10–11 gần như không có doanh thu; khi học viên rút giữa chừng không biết phần chưa thực hiện là bao nhiêu. | Quyết định kinh doanh sai; kế toán phải làm lại ngoài hệ thống | Thêm báo cáo "doanh thu đã thực hiện" = buổi đã tiêu (`session_ledger`) × đơn giá chụp lúc bán; giữ báo cáo tiền thu riêng. | M | N |
| A2-08 | 2 Học phí | P2 | Khoản tiền vào cổng mà không áp được chỉ đóng được bằng "xử lý tay" hoặc "đã hoàn ngoài"; không áp được vào đơn hay ghi có vào ví trong hệ thống. | `BE/services/UnappliedPaymentService.java:40-41`, `:105-128` | Phụ huynh trả qua link sau khi đơn hết hạn giữ chỗ → tiền nằm ở PayOS, đơn EXPIRED. Kế toán duyệt lại đơn và xác nhận tay như "chuyển khoản" → dòng doanh thu không gắn mã giao dịch PayOS, đối soát sao kê lệch. | Đối soát sai | Thêm thao tác "áp vào đơn" (mở lại + xác nhận bằng chứng từ cổng) và "ghi có vào ví". | M | N |
| A2-09 | 2 Học phí | P2 | Chưa có đối soát chuyển khoản tự động: interface `BankReconcileProvider` chưa có bản cài đặt nào; mọi chuyển khoản/VietQR phải duyệt ảnh tay. | `BE/services/payment/BankReconcileProvider.java` (javadoc "chưa có implementation nào") | Đầu khoá 300 phụ huynh chuyển khoản → lễ tân duyệt 300 ảnh, nội dung chuyển khoản gõ sai. | Tốn công, sai sót | Tích hợp SePay/Casso hoặc API ngân hàng, khớp theo mã tham chiếu (`TuitionReferenceCode` đã có). | M | Còn mở: chọn nhà cung cấp (Q35) |
| A2-10 | 2 Học phí | P2 | Ba định nghĩa "doanh thu" (H11): trang Doanh thu cộng mọi dòng; dashboard điều hành loại cứng `REGISTRATION_REVERSAL`/`EVENT_TICKET_REVERSAL` trong SQL; view tiền đang giữ loại theo `isReversal()` (có cả `ENROLLMENT_REFUND`). | `BE/repositories/RevenueLedgerRepository.java:23-33`, `:411-424`; `BE/services/impl/RevenueLedgerServiceImpl.java:59-60`, `:498-506`; `BE/models/enums/RevenueSourceType.java:120-126` | Lễ tân xác nhận nhầm bé A vào lớp B, huỷ đảo toàn bộ rồi xác nhận lại vào lớp C → trang Doanh thu tính 1 lần, dashboard điều hành tính 2 lần học phí. | Chủ và kế toán thấy hai con số | Định nghĩa rõ hai chỉ số "tiền thu thuần" và "doanh thu thuần" bằng phương thức trên enum, mọi truy vấn dùng chung, bỏ danh sách cứng trong SQL. | S | N |
| A2-11 | 2 Học phí | P3 | Phụ huynh tự trả qua app không yêu cầu được hoá đơn công ty (cờ `invoiceRequested` gán cứng false); mô tả thanh toán gửi cổng gán cứng "Hoc phi". | `BE/services/impl/RegistrationServiceImpl.java:1183-1184`; `BE/services/impl/TuitionChargeServiceImpl.java:241` | Công ty trả học phí cho con nhân viên cần hoá đơn đỏ → phụ huynh phải liên hệ lễ tân sau khi đã trả. | Trải nghiệm; kế toán | Thêm thông tin hoá đơn công ty ở bước trả trong app; mô tả theo ngôn ngữ trung tâm. | S | N |
| A3-01 | 3 Sổ buổi | P1 | Giáo viên điểm danh không kiểm số buổi còn lại (H6): thẻ xuống âm, không ai được báo; còn quét cổng thì chặn ở 0. Không có khái niệm "nợ buổi". | `BE/services/SessionLedgerService.java:80-115`; `BE/services/impl/MoovPassServiceImpl.java:574-575`; `BE/services/LowBalanceReminderJob.java:33` | Lớp ROLLING, bé B dùng hết 10/10 buổi, phụ huynh chưa nạp. Giáo viên vẫn điểm danh "có mặt" 3 buổi → thẻ −3. Phụ huynh và lễ tân không nhận cảnh báo nào; nếu không nạp thì 3 buổi mất trắng, nếu nạp 10 buổi thì app chỉ hiện 7 mà không giải thích. Cùng lúc đó bé khác bị cổng chặn vì hết buổi. | Thất thu; phụ huynh thắc mắc | Chính sách "nợ buổi": cho nợ tối đa N buổi (cấu hình), báo phụ huynh + lễ tân khi về 0 và mỗi buổi nợ, giáo viên thấy cảnh báo, vượt N thì chặn; nạp thêm trừ nợ trước và ghi rõ trên app. | M | Đã chốt Q2 |
| A3-02 | 3 Sổ buổi | P1 | Giá nạp thêm buổi lấy từ một giá thẻ buổi học chung của cả trung tâm (`CenterKeyConfig.pricePerSession`), không theo gói học phí của lớp. | `BE/services/impl/MoovPassTopUpServiceImpl.java:300-322`, `:659-667` | Trung tâm có Kids English 150.000đ/buổi và IELTS 300.000đ/buổi, giá thẻ chung đặt 150.000đ → phụ huynh IELTS nạp 10 buổi trả 1.500.000đ thay vì 3.000.000đ. | Thất thu hoặc thu thừa | Giá nạp = giá/buổi của gói học phí gắn với lớp (có giá ghi đè), chỉ dùng giá chung khi lớp không có gói. | S | N |
| A3-03 | 3 Sổ buổi | P2 | Bút toán không gắn thẻ (khi học viên không có thẻ sống) không được job đối soát nhìn thấy; bảo lưu không huỷ học bù đã đặt (H5). | `BE/services/SessionLedgerService.java:94-114`; `BE/repositories/SessionLedgerRepository.java:51-58`; `BE/services/EnrollmentChangeService.java:84-104` | Bé C đặt học bù thứ Bảy. Thứ Năm phụ huynh xin bảo lưu → thẻ bị khoá, lượt học bù vẫn còn. Thứ Bảy giáo viên điểm danh bé C có mặt ở buổi bù → sổ ghi −1 không gắn thẻ; thẻ đang khoá vẫn giữ số cũ. Khi quay lại, thẻ hiện nhiều hơn sổ 1 buổi; job đối soát không báo. | Sai số buổi; tranh cãi với phụ huynh | Bảo lưu huỷ học bù/học thử đang đặt; `applyAttendance` từ chối hoặc gắn vào thẻ đang khoá; thêm đối soát theo cặp (học viên, lớp). | S | N |
| A3-04 | 3 Sổ buổi | P3 | Một lần quét cổng tiêu mọi buổi trong ngày của lớp và đánh "có mặt" cho tất cả, bất kể giờ quét. | `BE/services/impl/MoovPassServiceImpl.java:620-676` | Lớp trại hè có buổi sáng và chiều cùng ngày; bé quét thẻ 7:30, về lúc trưa → bị tính có mặt cả buổi chiều và trừ 2 buổi. | Sai buổi; an toàn (báo có mặt sai) | Quét chỉ tiêu buổi có khung giờ chứa thời điểm quét (± dung sai). | S | N |
| A3-05 | 3 Sổ buổi | P3 | Mã loại thẻ (H10): enum `PassType` (DAILY=1, SESSION=2) không còn ai dùng nhưng vẫn nằm trong code; comment `AuthRequests` vẫn nói ClassPass = 2; vé học thử dùng loại 1 (ENTRY) ở cả cây CENTER, trong khi `PassTypePolicy` nói ENTRY chỉ dành cho COMPLEX. | `BE/models/enums/PassType.java:6-22`; `BE/dto/request/AuthRequests.java:59`; `BE/services/TrialService.java:393`; `BE/services/PassTypePolicy.java:27-36` | Lập trình viên mới đọc `PassType` và viết `passType == 2` cho thẻ buổi học → thẻ buổi học bị xử lý như vé ngày (24 giờ). Hiện chưa có chỗ nào phân loại nhầm. | Rủi ro bảo trì | Xoá enum chết, dùng một enum duy nhất (ENTRY=1, DAY=2, SESSION=3) thay cho số ma; nêu rõ vé học thử là ngoại lệ có chủ đích. | S | N |
| A4-01 | 4 Điểm danh | P1 | Duyệt đơn nghỉ không đồng bộ lại điểm danh đã có và sổ buổi (H2). | `BE/services/impl/AttendanceServiceImpl.java:261-279` so với `:68-127` | Lớp bật "vắng không phép trừ buổi". 17:30 giáo viên điểm danh bé D vắng → trừ 1 buổi. 20:00 phụ huynh gửi đơn (bé ốm), giáo viên duyệt → đơn "đã duyệt" nhưng điểm danh vẫn "vắng", buổi vẫn bị trừ, nháp nhận xét AI coi là vắng không phép. | Sai buổi; phụ huynh khiếu nại | Khi duyệt: nếu đã có điểm danh khác "có mặt" thì chuyển sang LEAVE_APPROVED và gọi `applyAttendance` để hoàn buổi; khi từ chối: áp chính sách vắng. | S | Đã chốt Q9 |
| A4-02 | 4 Điểm danh | P1 | Học viên có đơn nghỉ đang chờ lúc điểm danh thì app giáo viên không ghi dòng điểm danh nào; đơn bị từ chối sau đó cũng không sinh "vắng". | `moovpark-teacher-web/src/screens/attendance.tsx:105-114`, `:180-190`; `moovpark-mobile-rn/apps/teacher/src/screens/attendance.tsx:91-107`; `BE/services/impl/AttendanceServiceImpl.java:284-300` | Phụ huynh xin nghỉ 16:00 cho buổi 17:30 (đơn chờ). Giáo viên dạy, app bỏ qua bé. Hôm sau giáo viên từ chối đơn → bé không có dòng điểm danh nào: không trừ buổi dù trung tâm bật luật vắng; tỉ lệ chuyên cần trên học bạ thiếu một buổi. | Thất thu; số liệu học bạ sai | Ghi LEAVE_REQUESTED ngay khi điểm danh; từ chối → ABSENT theo chính sách; duyệt → LEAVE_APPROVED; báo cáo "buổi chưa có điểm danh". | S | N |
| A4-03 | 4 Điểm danh | P1 | Đơn nghỉ (H3): gửi được cho buổi đã qua hoặc đã huỷ; đơn bị từ chối chặn gửi lại; chỉ giáo viên được phân công mới duyệt/từ chối, lễ tân và học vụ không có đường duyệt. | `BE/services/impl/AttendanceServiceImpl.java:206-247`, `:261-300`, `:309-314`; `BE/controllers/AttendanceController.java:230-237`, `:349-356` | Giáo viên nghỉ ốm một tuần, 15 đơn nghỉ nằm chờ; học vụ không duyệt được. Phụ huynh bị từ chối nhầm không gửi lại được đơn đúng. | Phụ huynh bức xúc; quyền học bù sai | Cho học vụ/lễ tân duyệt; chặn buổi đã kết thúc và buổi đã huỷ; cho gửi lại sau khi bị từ chối; luật tự duyệt khi báo trước đủ X giờ. | S | Đã chốt Q8 |
| A4-04 | 4 Điểm danh | P1 | Không có cửa sổ/khoá sửa điểm danh (H4): sửa được buổi tương lai, buổi rất cũ, buổi đã huỷ; chỉ giáo viên ghi được, nhân viên không có đường sửa có kiểm soát. | `BE/services/impl/AttendanceServiceImpl.java:68-127`; `BE/controllers/AttendanceController.java:60-95` | Tháng 11 giáo viên sửa buổi tháng 9 của bé G từ "có mặt" thành "vắng" → sổ hoàn 1 buổi, học bạ đã duyệt vẫn ghi chuyên cần cũ, không ai được báo. Giáo viên điểm danh "có mặt" cho buổi trung tâm đã huỷ → trừ buổi của cả lớp cho buổi không dạy. | Sai buổi, sai học bạ | Cửa sổ ghi (ví dụ từ giờ bắt đầu − 15 phút đến + 48 giờ); ngoài cửa sổ phải học vụ duyệt kèm lý do + nhật ký; chặn buổi CANCELLED và buổi tương lai; khoá sau khi kỳ học bạ khoá. | M | Đã chốt Q10 |
| A4-05 | 4 Học bù | P1 | Học bù (H7): hạn = ngày bế giảng nên có thể chỉ còn 1–2 ngày; bảo lưu không dừng hạn; chỉ bù ở lớp khác cùng khoá, không theo bài học; không có buổi bù riêng/online/1-1; `expire()` dùng ngày máy chủ. | `BE/services/MakeupService.java:45`, `:132-134`, `:226-230`, `:344-350`; `BE/repositories/ClassScheduleRepository.java:255-257` | Lớp kết thúc 30/11; bé E nghỉ có phép 28/11 → quyền hết hạn 30/11, không lớp cùng khoá nào có buổi trong 2 ngày → mất buổi. Bé F bảo lưu 60 ngày → quyền học bù hết hạn trong lúc bảo lưu. Bé H bù vào lớp khác đang học bài 12 trong khi bé nghỉ bài 8. | Mất buổi đã trả tiền; phụ huynh khiếu nại | Hạn = max(bế giảng, ngày nghỉ + N ngày) hoặc quy đổi buổi chưa bù khi hết khoá; dừng hạn khi bảo lưu; gợi ý buổi bù cùng bài (`ClassScheduleLesson`); cho phép buổi bù riêng/online do học vụ tạo. | M | Đã chốt Q11 |
| A4-06 | 4 Học bù | P2 | Đã có quyền học bù vì xin nghỉ, nhưng bé vẫn đi học và quét cổng → vẫn giữ quyền học bù. | `BE/services/impl/AttendanceServiceImpl.java:276`; `BE/services/impl/MoovPassServiceImpl.java:656-676` | Phụ huynh xin nghỉ thứ Tư (được duyệt, có quyền học bù). Sáng thứ Tư bé khoẻ, đi học, quét thẻ → có mặt và vẫn còn quyền học bù → thêm một buổi miễn phí. | Thất thu nhỏ | Khi điểm danh "có mặt" ở buổi có đơn nghỉ: huỷ quyền học bù sinh từ đơn đó (nếu chưa dùng). | S | N |
| A4-07 | 4 Điểm danh | P2 | Check-in của giáo viên: giờ do app gửi lên, bản có ảnh không kiểm giáo viên có được phân công buổi đó không, không có vị trí; dữ liệu check-in không dùng cho lương. | `BE/controllers/AttendanceController.java:253-276`; `BE/services/impl/AttendanceServiceImpl.java:342-366` | Giáo viên gửi giờ check-in 7:55 dù đến 8:20; một giáo viên check-in hộ buổi của người khác. Trung tâm không đo được đi muộn, vắng dạy. | Kỷ luật giảng dạy; lương | Dùng giờ máy chủ; kiểm phân công (hoặc ghi rõ "dạy thay" chờ duyệt); tuỳ chọn vị trí/Wi-Fi; nối với lương (xem A10). | S | Đã chốt Q36 |
| A5-01 | 5 Thay đổi ghi danh | P0 | Giá trị mỗi buổi khi rút lớp và khi trung tâm huỷ lớp = tiền của đơn đăng ký ÷ TỔNG buổi trên thẻ. Tổng buổi gồm cả buổi nạp thêm, buổi chuyển từ khoá trước, buổi tặng; tiền thì chỉ tính hoá đơn của đơn đăng ký. Tín dụng khi trung tâm huỷ lớp còn bị chặn trần bằng tiền của đơn. | `BE/services/EnrollmentChangeService.java:258-276`; `BE/services/EnrollmentExitService.java:161-170`; `BE/models/MoovPassKey.java:219`; `BE/services/SessionLedgerService.java:195` | Lớp ROLLING: đăng ký 10 buổi 2.000.000đ, nạp thêm 10 buổi 2.000.000đ, đã học 6, còn 14. Trung tâm huỷ lớp → hệ thống ghi có 2.000.000 ÷ 20 × 14 = 1.400.000đ, trong khi giá trị chưa học là 14 × 200.000 = 2.800.000đ. Phụ huynh thiệt 1.400.000đ dù lỗi thuộc về trung tâm. | Sai tiền với phụ huynh; rủi ro khiếu nại theo luật bảo vệ người tiêu dùng | Tính theo lô mua: mỗi bút toán PURCHASE mang đơn giá (hoá đơn đăng ký, hoá đơn nạp, 0đ nếu tặng); tiêu theo FIFO; tín dụng = Σ đơn giá × buổi còn lại của từng lô; "đã thu" = mọi hoá đơn gắn với thẻ. | M | N |
| A5-02 | 5 Thay đổi ghi danh | P1 | Tín dụng khi rút lớp/huỷ lớp chỉ đi vào ví điểm; trung tâm chưa bật ví điểm (ví điểm cần gói có `allow_points` và cây COMPLEX hoặc CENTER Hyper) thì huỷ lớp không hoàn tất được cho học viên đã đóng tiền. Lớp đã đóng, buổi tương lai đã huỷ, nhưng học viên vẫn ACTIVE với số buổi còn lại. | `BE/services/EnrollmentExitService.java:120-135`; `BE/services/points/PointTopupService.java:417-420`, `:650-656`; `BE/services/ClassCancellationService.java:56-100` | Trung tâm gói Pro huỷ lớp vì không đủ học viên → 8 bé rơi vào danh sách lỗi "points program is turned off"; lớp đã đóng nên không học được, không có đường tín dụng, chủ trung tâm phải rút từng bé bằng "đã hoàn ngoài hệ thống". | Kẹt tiền và kẹt trạng thái; phụ huynh không biết được bù gì | Cho chọn hình thức bù khi huỷ lớp: chuyển lớp (giữ buổi), tín dụng học phí (sổ tín dụng riêng, không cần ví điểm), hoàn tiền ngoài. Không đóng lớp khi còn học viên chưa xử lý xong. | M | Đã chốt Q13 |
| A5-03 | 5 Thay đổi ghi danh | P1 | Huỷ lớp và các thao tác dùng `LocalDate.now()` của máy chủ làm "hôm nay". Huỷ lớp đánh CANCELLED cả các buổi của hôm nay (kể cả buổi đã dạy sáng nay); trước 7:00 sáng giờ VN thì "hôm nay" của máy chủ là hôm qua. | `BE/services/ClassCancellationService.java:118-122` | 6:30 sáng 20/10 (giờ VN) chủ trung tâm huỷ lớp → máy chủ coi hôm nay là 19/10 → buổi đã dạy chiều 19/10 bị đổi thành CANCELLED → giáo viên mất lương buổi đó (lương đếm buổi không bị huỷ), học viên vẫn bị trừ buổi. | Lương giáo viên sai; số liệu buổi sai | Chỉ huỷ buổi có giờ bắt đầu sau thời điểm hiện tại theo `TenantClock`. | S | N |
| A5-04 | 5 Thay đổi ghi danh | P1 | Chuyển lớp không tính chênh lệch học phí và không có đường thu bổ sung: đơn mới không có đăng ký nên không sinh được phiếu thu; thẻ giữ chi nhánh cũ nên chuyển sang chi nhánh khác thì quét cổng ở chi nhánh mới bị từ chối; doanh thu ở lại chi nhánh cũ, không có đối soát nội bộ; quyền học bù của lớp cũ bị huỷ. | `BE/services/EnrollmentChangeService.java:186-222`, `:327-345`; `BE/services/impl/MoovPassServiceImpl.java:432-441` | Bé I chuyển từ lớp 2.400.000đ/12 buổi ở chi nhánh A sang lớp IELTS 300.000đ/buổi ở chi nhánh B, còn 8 buổi → chênh 900.000đ không có cách thu; quét thẻ ở cổng chi nhánh B báo "thẻ không thuộc đơn vị này"; chi nhánh A giữ toàn bộ doanh thu dù B dạy 8 buổi; 1 quyền học bù (do trung tâm huỷ buổi) mất. | Thất thu; đối soát chi nhánh sai; phụ huynh mất quyền | Chuyển lớp tính chênh lệch theo giá/buổi hai lớp (thu thêm hoặc ghi có), cập nhật `partnerId` của thẻ, sinh bút toán chuyển doanh thu chưa thực hiện giữa chi nhánh, chuyển quyền học bù còn sống sang lớp mới. | M | Đã chốt Q14 |
| A5-05 | 5 Thay đổi ghi danh | P2 | Buổi dư cuối khoá chỉ được chuyển khi học viên tái tục qua đề nghị tái tục (CARRY_TO_NEXT). Đăng ký thường hoặc không tái tục thì buổi dư nằm mãi trên thẻ của lớp đã kết thúc, không dùng được, không hết hạn, không báo phụ huynh. | `BE/services/RenewalCarryService.java:50-75`; `BE/services/ClassEndService.java:157-183` | Bé J còn 3 buổi khi khoá kết thúc; phụ huynh đăng ký khoá sau tại quầy (không qua đề nghị) → 3 buổi không được chuyển; app vẫn hiện "còn 3 buổi" mà không dùng được. | Phụ huynh khiếu nại; nợ phải trả treo | Áp luật buổi dư cho mọi trường hợp: chuyển khi có ghi danh mới cùng chương trình, nếu không thì hết hạn sau N ngày kèm thông báo, hoặc quy đổi tín dụng. | S | Đã chốt Q15 |
| A5-06 | 5 Thay đổi ghi danh | P2 | Rà soát cuối khoá tính chuyên cần = có mặt ÷ (buổi của LỚP đã diễn ra − nghỉ có phép), không tính từ ngày học viên vào lớp và không trừ thời gian bảo lưu. | `BE/services/ClassEndService.java:236-249`, `:392-411` | Bé K vào lớp từ buổi 5/12, đi đủ 8 buổi → chuyên cần 67% < 80% → hệ thống gợi ý "chưa hoàn thành", không cấp chứng chỉ, không theo dõi cam kết đầu ra. | Kết quả học tập sai; phụ huynh phàn nàn | Mẫu số = buổi diễn ra trong thời gian học viên ACTIVE ở lớp. | S | N |
| A5-07 | 5 Thay đổi ghi danh | P2 | Hai máy trạng thái (H12): trạng thái học viên tự suy từ ghi danh khi ghi danh đổi, nhưng vẫn sửa tay tự do được; tạo học viên không chọn trạng thái thì mặc định "đang học" dù chưa có lớp; lớp COHORT đã kết thúc mà chưa chốt rà soát thì học viên mãi "đang học"; "chờ ghi danh" không có hạn. | `BE/services/EnrollmentService.java:163-188`; `BE/services/impl/StudentServiceImpl.java:240`, `:322`, `:343-355` | Lễ tân bấm "đang học" cho học viên đã rút hết lớp → học viên vẫn tính quota gói, vẫn vào danh sách rủi ro rời bỏ, phụ huynh vẫn đăng nhập; khoá kết thúc tháng 6 mà học vụ chưa chốt → tháng 9 vẫn tính 30 học viên "đang học". | Quota và báo cáo sai | Bỏ sửa tay trạng thái (hoặc chỉ cho "lưu trữ"); tạo học viên mặc định "chờ ghi danh"; job tự chốt hoặc nhắc rà soát quá hạn; "chờ ghi danh" quá N ngày → báo sale. | S | N |
| A6-01 | 6 Lịch | P1 | Không có lịch nghỉ lễ/ngày đóng cửa. `AcademicCalendarServiceImpl` chỉ quản lý năm học và kỳ báo cáo; bộ tạo lịch theo tuần sinh buổi vào mọi ngày khớp thứ, kể cả Tết và ngày lễ. | `BE/services/impl/ScheduleServiceImpl.java:265-350`; `BE/services/impl/AcademicCalendarServiceImpl.java:48-600` (không có khái niệm ngày nghỉ); tìm `holiday` trong code và migration không ra | Học vụ tạo lịch T2-T4-T6 cho quý 1 → hệ thống tạo các buổi trong tuần Tết. Học vụ phải huỷ tay từng buổi; mỗi lần huỷ, mỗi bé nhận một quyền học bù riêng thay vì cả lớp được dời buổi; số buổi thực tế ít hơn số buổi đã bán. | Thiếu buổi đã bán; tốn công học vụ; phụ huynh hỏi | Lịch ngày nghỉ (gói quốc gia + trung tâm tự thêm); bộ tạo lịch bỏ qua ngày nghỉ và kéo dài tới đủ số buổi; thêm ngày nghỉ sau khi đã có lịch thì đề xuất dời các buổi bị ảnh hưởng về cuối khoá và báo phụ huynh. | M | Đã chốt Q29 |
| A6-02 | 6 Lịch | P1 | Trung tâm huỷ một buổi thì chỉ có một cách bù: mỗi học viên một quyền học bù (bù ở lớp khác cùng khoá). Không có buổi bù cả lớp, không dời ngày được (cập nhật buổi không cho đổi ngày). Đổi giờ, đổi giáo viên không báo phụ huynh; huỷ buổi chỉ được báo gián tiếp qua tin "được cấp quyền học bù". Chính sách `makeup.centerCancelRule` có trong gói nhưng không có code đọc. | `BE/services/impl/ScheduleServiceImpl.java:201-243` (đổi giáo viên/giờ/trạng thái, không đổi ngày, không thông báo), `:226` | Giáo viên ốm, học vụ huỷ buổi thứ Tư của lớp 12 bé; khoá chỉ có một lớp → 12 quyền học bù không có lớp nào để bù, hết hạn khi bế giảng. Học vụ dời buổi 18:00 sang 19:00 → phụ huynh không được báo, đưa con tới sớm một tiếng. | Mất buổi đã bán; an toàn đưa đón; phụ huynh bức xúc | Quy trình huỷ buổi có lựa chọn: dời ngày (cùng lớp), thêm buổi bù cả lớp cuối khoá, hoặc quyền học bù cá nhân; mọi thay đổi ngày/giờ/giáo viên/huỷ đều báo phụ huynh và giáo viên ngay. | M | Đã chốt Q12 |
| A6-03 | 6 Lịch | P2 | Kiểm trùng lịch chỉ xét cùng giáo viên hoặc cùng lớp. Không có phòng học/tài nguyên, không kiểm học viên trùng giờ giữa hai lớp, không có lịch bận/nghỉ của giáo viên. | `BE/repositories/ClassScheduleRepository.java:32-40`, `:56-66` | Hai lớp được xếp cùng phòng 201 lúc 18:00. Bé L học cả lớp Tiếng Anh và lớp Toán, hai lớp đều xếp sáng thứ Bảy 9:00. | Vận hành rối; trải nghiệm phụ huynh | Danh mục phòng (sức chứa) gắn vào buổi; cảnh báo học viên trùng giờ khi ghi danh/chuyển lớp; lịch nghỉ của giáo viên. | M | N |
| A6-04 | 6 Lịch | P2 | Xoá buổi là xoá cứng: bị chặn (lỗi DB) nếu buổi đã có điểm danh/bài học, còn nếu không thì kéo theo xoá quyền học bù sinh từ buổi đó và các lượt học thử (khoá ngoại `ON DELETE CASCADE`). | `BE/services/impl/ScheduleServiceImpl.java:245-261`; `BE-db/V53__makeup_rights.sql:16`; `BE-db/V58__admissions_placement_trial.sql:46` | Học vụ "dọn lịch" bằng cách xoá các buổi đã huỷ trong tuần Tết → mọi quyền học bù sinh từ các buổi đó bị xoá theo, phụ huynh mất quyền mà không ai biết. | Mất quyền lợi phụ huynh; mất dữ liệu | Không cho xoá buổi đã phát sinh dữ liệu (chỉ huỷ); đổi khoá ngoại sang RESTRICT; thêm thao tác đổi ngày buổi. | S | N |
| A6-05 | 6 Lịch | P2 | Bộ tạo lịch theo tuần sinh buổi theo khoảng ngày, không theo số buổi của lớp (`numberOfSessions`), trong khi thẻ phát đúng `numberOfSessions`. | `BE/services/impl/ScheduleServiceImpl.java:265-350`; `BE/services/impl/MoovPassKeyServiceImpl.java:345-349` | Lớp bán 24 buổi, học vụ chọn khoảng ngày ra 26 buổi → bé hết buổi trước 2 buổi cuối (cổng chặn hoặc thẻ âm); chọn ra 22 buổi → mỗi bé dư 2 buổi. | Sai buổi, sai tiền | Tạo lịch theo số buổi (dừng khi đủ, bỏ qua ngày nghỉ) và cảnh báo khi số buổi lịch khác số buổi đã bán. | S | N |
| A7-01 | 7 Học vụ | P1 | Học bạ đã duyệt, đã ký, đã phát hành vẫn hiển thị chuyên cần, sĩ số lớp, thứ hạng tính trực tiếp lúc xem, không chụp lúc duyệt; mã băm chữ ký không bao phủ các số này. Kết hợp A4-04 (sửa điểm danh không khoá) → học bạ đã ký tự đổi nội dung. | `BE/services/impl/PeriodReportServiceImpl.java:701-709`, `:740-751`, `:964-980` | Học bạ kỳ 1 duyệt và ký ngày 15/12 với chuyên cần 18/20. Tháng 1 giáo viên sửa điểm danh 2 buổi tháng 11 → PDF học bạ và trang xác minh QR (vẫn báo "hợp lệ") hiện 16/20; thứ hạng của bé đổi khi điểm bạn khác được sửa. | Mất tính toàn vẹn của học bạ; tranh chấp với phụ huynh | Chụp chuyên cần, sĩ số, thứ hạng, điểm trung bình lớp vào revision lúc duyệt và đưa vào mã băm; màn xác minh so với bản chụp. | S | N |
| A7-02 | 7 Học vụ | P1 | Cam kết đầu ra (và các luật khác theo chính sách) đọc chính sách HIỆN HÀNH lúc chốt, không đọc bản chính sách phụ huynh đã chấp nhận lúc đăng ký (bản chụp có lưu nhưng không ai đọc, xem A11-02). | `BE/services/OutputGuaranteeService.java:69-82`; `BE/services/impl/RegistrationServiceImpl.java:1484-1505` | Khi đăng ký IELTS: cam kết "chuyên cần ≥ 80%, học lại miễn phí trong 180 ngày". Giữa khoá trung tâm sửa thành 90% và 90 ngày → lúc bế giảng bé M chuyên cần 85% bị đánh "không đủ điều kiện" dù lúc ký là đủ. | Rủi ro pháp lý (đơn phương đổi điều khoản); mất uy tín | Mọi quyết định theo chính sách cho một ghi danh đọc từ bản chụp của đơn; chính sách mới chỉ áp cho đơn mới; hiện điều khoản đã chấp nhận trong app phụ huynh. | M | N |
| A7-03 | 7 Học vụ | P3 | Cấp chứng chỉ lẻ không kiểm học viên đã hoàn thành (chỉ cấp hàng loạt mới kiểm); xoá chứng chỉ không để lại dấu vết thu hồi, mã xác minh cũ thành "không tồn tại". | `BE/services/impl/CertificateServiceImpl.java:136-218`, `:234-240`, `:343-360` | Nhân viên cấp nhầm chứng chỉ cho bé chưa hoàn thành rồi xoá → người đã nhận bản in tra mã thấy "không tồn tại" thay vì "đã thu hồi". | Uy tín chứng chỉ | Cấp lẻ cũng cảnh báo khi chưa hoàn thành; thu hồi thay vì xoá, trang xác minh hiện "đã thu hồi". | S | N |
| A8-01 | 8 Tái tục | P2 | Hoa hồng: chỉ có hoa hồng tái tục cho giáo viên lớp cũ; không thu hồi khi học viên rút lớp và được trả lại tiền; không có hoa hồng tuyển sinh cho SALES; tháng tính theo giờ máy chủ. | `BE/services/RenewalCommissionService.java:107-140`; `BE/services/impl/PayrollServiceImpl.java:461-485` | Giáo viên A nhận 5% hoa hồng tái tục (600.000đ) khi bé N đóng 12 triệu khoá mới; hai tuần sau bé rút lớp, được ghi có 9 triệu vào ví → hoa hồng giữ nguyên. Sale chốt 30 học viên mới mỗi tháng nhưng hệ thống không tính hoa hồng tuyển sinh, kế toán làm Excel. | Chi sai lương; tranh chấp nội bộ | Dòng điều chỉnh âm ở kỳ lương kế tiếp khi có `ENROLLMENT_REFUND` trong N ngày; luật hoa hồng tuyển sinh theo người phụ trách lead (tỉ lệ theo khoá, thời gian giữ học viên). | M | Đã chốt Q18 |
| A9-01 | 9 Phụ huynh | P0 | Không có danh sách người được đón trẻ và không có ghi nhận đón về (check-out). Quét cổng chỉ ghi lúc đến và báo phụ huynh "đã đến lớp"; không có báo "đã được đón", không có ghi chú hạn chế (bố/mẹ bị toà hạn chế quyền thăm nuôi). | Không có model/bảng nào cho người giám hộ, người đón (`BE/models/`: chỉ `Parent`, `ParentClass`); `BE/services/impl/MoovPassServiceImpl.java:640-676` (chỉ check-in) | Bé 5 tuổi tan học 17:30, một người họ hàng không được bố mẹ uỷ quyền tới đón; lễ tân không có danh sách trên hệ thống để đối chiếu, bố mẹ không nhận thông báo bé đã rời trung tâm. Bố mẹ ly thân, mẹ có quyết định nuôi con nhưng bố tới đón — không có cảnh báo. | An toàn trẻ; trách nhiệm pháp lý của trung tâm | Danh sách người đón theo học viên (tên, quan hệ, ảnh, SĐT), ghi chú hạn chế; lễ tân/giáo viên ghi "đã đón bởi …"; báo phụ huynh khi đón; mã đón (QR) cho người được uỷ quyền; báo cáo đón muộn. | M | Đã chốt Q24 |
| A9-02 | 9 Phụ huynh | P1 | Một học viên chỉ có một phụ huynh (H14). Mọi kiểm quyền so `student.parentId`; người giám hộ thứ hai không có tài khoản riêng. | `BE/models/Student.java:26-27`; `BE/services/impl/AttendanceServiceImpl.java:212`, `:392`; `BE/services/impl/RegistrationServiceImpl.java:354`; `BE/services/impl/TuitionChargeServiceImpl.java:449`; `BE/services/MakeupService.java:181`; `BE/services/EnrollmentNotifier.java:32-41` | Bố và mẹ cùng muốn nhận thông báo, xem học bạ, đóng học phí → phải dùng chung một mật khẩu. Ông bà đưa đón không xem được lịch. Bố mẹ ly thân: không có cách giới hạn quyền của một bên. | Bảo mật tài khoản; trải nghiệm; an toàn trẻ | Bảng `student_guardians` (người giám hộ, quan hệ, chính/phụ, quyền: xem / đóng tiền / đón / nhận thông báo, hạn chế pháp lý); chuyển `parentId` hiện có thành người giám hộ chính. | L | Đã chốt Q25 |
| A9-03 | 9 Phụ huynh | P2 | Thông báo cho phụ huynh dựng theo ngôn ngữ của trung tâm, không theo `Parent.preferredLang` (trường này chỉ dùng cho nháp nhận xét AI); nội dung lưu sẵn dạng văn bản. | `BE/services/EnrollmentNotifier.java:27-41`; `BE/services/TenantLanguageService.java:109-115`; `BE/models/Parent.java:101`; `BE/services/impl/ReportServiceImpl.java:426-430` | Phụ huynh người Hàn ở một trung tâm tiếng Anh tại TP.HCM dùng app tiếng Anh nhưng mọi thông báo học phí, nghỉ học, học bù đều tới bằng tiếng Việt. | Trải nghiệm phụ huynh quốc tế | Dựng thông báo theo `preferredLang` của người nhận (rơi về ngôn ngữ trung tâm), hoặc lưu khoá + tham số và dịch khi hiển thị. | S | N |
| A9-04 | 9 Phụ huynh | P2 | Phụ huynh chưa có tài khoản app thì mọi thông báo bị bỏ qua im lặng; không có kênh Zalo ZNS, SMS hay email dự phòng. | `BE/services/EnrollmentNotifier.java:36-38`; `BE/services/impl/NotificationServiceImpl.java:818-845` | 40% phụ huynh chưa kích hoạt app → không nhận tin học phí, đơn nghỉ đã duyệt, lớp bị huỷ; lễ tân phải gọi từng người. | Vận hành; thất thu; an toàn (không biết lớp huỷ) | Kênh dự phòng theo thứ tự (Zalo ZNS → SMS → email) cho các tin quan trọng; nhật ký gửi. | M | Đã chốt Q28 |
| A10-01 | 10 Lương | P1 | Lương theo buổi đếm mọi buổi chưa huỷ của `schedule.teacherId` trong cả tháng (tới ngày cuối tháng), không xét buổi đã diễn ra, giáo viên đã check-in hay đã điểm danh; buổi có dữ liệu thay đổi sau khi khoá kỳ không được báo hay điều chỉnh. | `BE/services/impl/PayrollServiceImpl.java:507`, `:545-549`, `:614-618`, `:1283-1300`; `BE/repositories/ClassScheduleRepository.java:143-151` | Kế toán tạo và khoá lương tháng 10 ngày 28/10 → 3 buổi 29–31/10 của giáo viên A đã được tính. Ngày 30/10 A nghỉ, B dạy thay nhưng học vụ quên đổi giáo viên của buổi → A được trả, B không. Buổi 31/10 bị huỷ sau khi khoá → A vẫn được trả. | Chi sai lương; tranh chấp giáo viên | Chỉ trả buổi đã kết thúc và có xác nhận (check-in hoặc điểm danh, tuỳ chính sách); danh sách "buổi chờ xác nhận"; quy trình dạy thay cập nhật người được trả; thay đổi sau khi khoá sinh gợi ý dòng ADJUSTMENT cho kỳ sau. | M | Đã chốt Q16 |
| A10-02 | 10 Lương | P2 | Một hợp đồng giáo viên chỉ có một đơn giá mỗi buổi; không phân theo khoá, thời lượng, sĩ số; không có vai trò trợ giảng trên buổi học. | `BE/services/impl/PayrollServiceImpl.java:614-618` | Giáo viên dạy lớp 60 phút (200.000đ/buổi) và lớp IELTS 120 phút (450.000đ/buổi) → hợp đồng chỉ có một đơn giá; kế toán bù tay bằng dòng điều chỉnh mỗi tháng. Trợ giảng không có trong lịch nên không tính được công. | Chi sai lương; tốn công kế toán | Bảng đơn giá theo giáo viên × khoá/loại buổi/thời lượng; thêm trợ giảng vào buổi học và vào lương. | M | Đã chốt Q17 |
| A11-01 | 11 Chuỗi | P2 | Nhiều khoá chính sách có trong gói và được validate nhưng không có code đọc (H13); gói `global-default` bật `absenceConsumesSession = true`, ngược với mặc định của code. | `src/main/resources/report-packs/global-default.json:9-16`; `src/main/resources/report-packs/vn.json:9-15`; `BE/services/LowBalanceReminderJob.java:33`; `BE/services/SeatWaitlistService.java:46-48`; `BE/services/SessionLedgerService.java:41-48` | Chủ chuỗi áp gói "vn" rồi sửa JSON: hạn nhận chỗ hàng chờ 48 → 24 giờ, ngưỡng nhắc sắp hết buổi 2 → 4, tắt hàng chờ → không có tác dụng. Trung tâm ở Singapore áp gói global → âm thầm bật "vắng không phép trừ buổi". | Chủ trung tâm tưởng đã cấu hình | Nối các khoá còn thiếu vào code hoặc xoá khỏi gói; giao diện chỉ hiện khoá có hiệu lực; cảnh báo khi áp gói làm đổi hành vi. | M | N |
| A11-02 | 11 Chuỗi | P1 | Bản chụp chính sách và điều khoản lúc đăng ký (`policy_snapshot`, `terms_snapshot`) được ghi nhưng không có chỗ nào đọc; mọi quyết định (tín dụng rút lớp, học bù, bảo lưu, cam kết, vắng trừ buổi) dùng chính sách hiện hành; phụ huynh và nhân viên không xem lại được điều khoản đã chấp nhận. | `BE/services/impl/RegistrationServiceImpl.java:1484-1505`; `BE/models/RegistrationRequest.java:88-103` | Tháng 9 phụ huynh đăng ký với điều khoản "còn ≥ 50% buổi thì được tín dụng". Tháng 11 trung tâm đổi thành 70%. Bé rút lớp khi còn 60% buổi → hệ thống gợi ý 0đ. | Rủi ro pháp lý (đổi điều khoản đơn phương); tranh chấp | `policyFor(ghi danh)` đọc từ bản chụp của đơn; chính sách mới chỉ áp cho đơn mới; hiện điều khoản đã đồng ý trong app và màn nhân viên. | M | N |
| A11-03 | 11 Chuỗi | P2 | Vai trò ACADEMIC được tạo và công bố chính sách, kể cả luật dính tiền (phần trăm tín dụng rút lớp, phí xử lý, giờ giữ chỗ, giới hạn học thử); công bố có hiệu lực ngay cho mọi ghi danh (do A11-02). | `BE/controllers/AcademicPolicyController.java:23-24`, `:41-55` | Nhân viên học vụ đổi `withdrawal.adminFeePercent` từ 0 lên 30% → mọi gợi ý tín dụng rút lớp giảm ngay, chủ trung tâm không được hỏi. | Kiểm soát nội bộ | Khoá liên quan tiền chỉ chủ trung tâm/kế toán được sửa; công bố cần người thứ hai duyệt; nhật ký thay đổi. | S | Đã chốt Q19 |
| A11-04 | 11 Chuỗi | P2 | View "tiền đang giữ" dùng để đối soát chi nhánh loại `ENROLLMENT_REFUND` như một dòng đảo "không làm tiền rời két", nhưng loại này dùng chung cho cả tín dụng ví (tiền ở lại) và hoàn tiền ngoài hệ thống (tiền đã rời két). | `BE/models/enums/RevenueSourceType.java:113-126`; `BE/services/impl/SettlementServiceImpl.java:67`, `:104`, `:198`; `BE/services/EnrollmentExitService.java:148-150` | Chi nhánh nhượng quyền thu học phí qua tài khoản trụ sở 10 triệu; học viên rút, trụ sở hoàn ngoài 4 triệu → bảng tiền đang giữ vẫn ghi trụ sở giữ 10 triệu của chi nhánh → cuối tháng chi nhánh đòi đủ 10 triệu (trừ hoa hồng). | Đối soát chuỗi sai | Tách loại nguồn cho hoàn tiền ngoài (tiền rời két) và tín dụng (tiền ở lại); view tiền đang giữ tính dòng hoàn tiền ngoài. | S | N |
| A12-01 | 12 Ví điểm | P0 | Ví điểm giữ tiền phụ huynh dưới dạng điểm "không hoàn lại, không chuyển nhượng", dùng được ở nhiều đơn vị (khu cho thuê là pháp nhân khác, chi nhánh trong chuỗi CENTER Hyper), và nhận cả tín dụng học phí khi rút lớp. Plan tự ghi "cần luật sư xác nhận trước khi mở cho khách thật"; chưa thấy kết luận pháp lý nào trong repo. | `moovpark-backend/docs/WALLET_POINTS_PLAN.md:194-212`, `:970-1033`; `BE/services/points/PointTopupService.java:417-446`; `BE/services/points/PointsAccessGuard.java` | Phụ huynh nạp 5 triệu, con chuyển trường, xin hoàn phần chưa tiêu → trung tâm trả lời "điểm không hoàn lại". Phụ huynh khiếu nại theo luật bảo vệ người tiêu dùng; hoặc cơ quan quản lý xem việc nhận tiền rồi cho tiêu ở nhiều pháp nhân là cung ứng dịch vụ trung gian thanh toán không phép. | Rủi ro pháp lý; uy tín | Có ý kiến luật sư về NĐ 52/2024 và Luật BVQLNTD 2023 trước khi mở thật; điều khoản ví hiển thị và được chấp nhận khi nạp; tách "tín dụng học phí" khỏi ví điểm; quy trình hoàn khi chấm dứt quan hệ. | M | Còn mở: cần ý kiến luật sư |
| A12-02 | 12 Ví điểm | P1 | Tín dụng rút lớp vào ví được ghi như một lần "nạp" (`POINT_TOPUP`) nhưng không qua bước lập hoá đơn/biên nhận của lần nạp thường (không hoá đơn, không thuế suất, không số biên nhận), vẫn xuất hiện trong bảng kê lần nạp gửi kế toán. Mô hình thuế "VAT lúc nạp" làm phần hàng hoá mua bằng điểm tín dụng này không bao giờ có hoá đơn. [Suy luận — cần kế toán xác nhận] | `BE/services/points/PointTopupService.java:417-446` so với `:561-591`; `BE/services/impl/RevenueLedgerServiceImpl.java:269-281`; `BE/services/points/PointAdminService.java:420-460` | Bé rút lớp, 3.000.000đ học phí chưa học thành 3.000 điểm. Phụ huynh dùng điểm mua đồng phục và đồ ăn ở quầy → không có hoá đơn VAT cho 3 triệu hàng hoá; trong bảng kê, kế toán thấy một "lần nạp" 3 triệu thuế suất trống và có thể xuất hoá đơn VAT cho khoản vốn là học phí (không chịu thuế). | Rủi ro thuế | Tín dụng học phí là sổ riêng chỉ dùng cho học phí; nếu vẫn cho tiêu ở quầy thì lập chứng từ/hoá đơn lúc tiêu; loại kênh CREDIT khỏi bảng kê VAT lần nạp. | M | Đã chốt Q26 |
| A13-01 | 13 Pháp lý | P0 | Không ghi nhận sự đồng ý xử lý dữ liệu cá nhân của trẻ theo từng mục đích ở bất kỳ điểm thu thập nào (form website, nhân viên tạo học viên, kích hoạt app, đăng ký lớp). Chỉ có đồng ý nhận ưu đãi và đồng ý điều khoản học vụ. | `BE/dto/request/LeadRequests.java:71-107`; `BE/services/impl/StudentServiceImpl.java:233-260`; `BE/models/Parent.java:24-38`; `BE/services/impl/RegistrationServiceImpl.java:414-427` | Phụ huynh điền form website kèm tên con; hệ thống lưu, chuyển sang AI tư vấn, đăng ảnh lớp lên website. Khi thanh tra hỏi bằng chứng đồng ý cho từng mục đích, trung tâm không xuất được gì. | Pháp lý (Luật 91/2025/QH15: đồng ý theo từng mục đích, im lặng không phải đồng ý; trẻ từ đủ 7 tuổi cần cả trẻ và người đại diện khi công bố thông tin đời tư) | Sổ đồng ý: chủ thể, mục đích (vận hành học tập, xử lý AI, công bố hình ảnh, marketing), phiên bản thông báo, thời điểm, kênh, rút lại; thu ở form, đăng ký, kích hoạt app; tải lên phiếu giấy khi nhân viên nhập tay. | M | Đã chốt Q37 |
| A13-02 | 13 Pháp lý | P0 | Dữ liệu học tập của trẻ (tuổi, giới tính, chuyên cần, ghi chú của giáo viên theo buổi, nhận xét bài tập, bài đã học) được gửi sang dịch vụ AI và từ đó tới nhà cung cấp LLM (mặc định Qwen/DashScope) để viết nháp nhận xét. Tên được che, nhưng dữ liệu vẫn gắn với một trẻ cụ thể. Không có hồ sơ đánh giá tác động chuyển dữ liệu xuyên biên giới, không có công tắc theo đồng ý của phụ huynh. | `BE/services/impl/ReportServiceImpl.java:439-479`; `BE/services/impl/ReportAiDraftSupport.java:131` (NameMasker); `moovpark-ai-service/CLAUDE.md` (mục Model/provider) | Giáo viên bấm "AI gợi ý" cho 25 bé → dữ liệu 25 hồ sơ đi ra máy chủ ở nước ngoài; trung tâm (bên kiểm soát) chưa lập hồ sơ chuyển dữ liệu xuyên biên giới trong 60 ngày kể từ lần chuyển đầu, chưa báo phụ huynh. | Pháp lý: phạt tới 5% doanh thu năm trước với vi phạm chuyển dữ liệu xuyên biên giới | MoovPark cung cấp mẫu hồ sơ đánh giá tác động + DPA với nhà cung cấp LLM; công tắc AI theo trung tâm và theo đồng ý của phụ huynh; giảm thiểu dữ liệu (bỏ ghi chú tự do, chỉ gửi số liệu); chọn vùng xử lý. | M | Đã chốt Q27 |
| A13-03 | 13 Pháp lý | P1 | Xử lý yêu cầu xoá dữ liệu chỉ đổi tên, xoá CCCD, mô tả và dữ liệu do AI sinh; giữ nguyên ngày sinh, ghi chú tự do của giáo viên ở điểm danh, nhận xét học bạ, lý do và ảnh đính kèm đơn nghỉ (thường là giấy khám bệnh), bài nộp, tin nhắn/ảnh chat, dữ liệu liên hệ của phụ huynh; không theo dõi hạn xử lý; không có yêu cầu xuất dữ liệu. | `BE/services/impl/DataDeletionRequestServiceImpl.java:80-120` (comment "GIỚI HẠN CHƯA XỬ LÝ"), `:109`; `BE/services/impl/AttendanceServiceImpl.java:229` | Phụ huynh yêu cầu xoá dữ liệu của bé sau khi nghỉ học → hệ thống hiện "Học viên đã xoá #123" nhưng vẫn giữ ảnh giấy khám, ghi chú "bé hay khóc, nghi tăng động", ảnh bài làm, SĐT bố mẹ. | Pháp lý (dữ liệu sức khoẻ cần đồng ý riêng; quyền xoá) | Bản đồ xoá theo loại dữ liệu: giữ chứng từ kế toán theo luật kế toán, ẩn danh/xoá phần còn lại; hạn xử lý + nhắc; xuất dữ liệu cho phụ huynh; xoá tài khoản phụ huynh. | M | N |
| A13-04 | 13 Pháp lý | P1 | Thu thập dư dữ liệu nhạy cảm: học viên có trường CCCD; ảnh đính kèm đơn nghỉ (thường là giấy tờ y tế) không có hạn lưu (job dọn đính kèm chỉ áp cho chat). | `BE/models/Student.java:62-68`; `BE/services/impl/AttendanceServiceImpl.java:225-230`; `BE/services/AttachmentRetentionJob.java` | Lễ tân nhập CCCD của bé 15 tuổi "cho đủ hồ sơ"; ảnh giấy khám bệnh nằm vĩnh viễn trên kho file. | Pháp lý; rò rỉ dữ liệu | Bỏ hoặc ẩn trường CCCD với học viên; hạn lưu ảnh đơn nghỉ (ví dụ 90 ngày sau buổi học) rồi xoá tự động. | S | Đã chốt Q38 |
| A13-05 | 13 Pháp lý | P2 | Hoá đơn điện tử cho học phí: hệ thống chỉ lưu trạng thái/số hoá đơn do kế toán gõ tay; không tích hợp nhà cung cấp hoá đơn, không có bảng kê theo ngày với loại "không chịu thuế". Dạy học không chịu thuế GTGT nhưng vẫn phải lập hoá đơn khi thu tiền (cần kế toán xác nhận theo NĐ 254/2026). | `BE/controllers/PartnerInvoiceController.java:140-155`; `BE/models/Invoice.java:143-157` | Đầu khoá 300 khoản thu học phí → kế toán gõ lại từng khoản vào phần mềm hoá đơn, dễ sót. | Thuế; tốn công | Xuất bảng kê theo mẫu nhà cung cấp hoá đơn (MISA, Viettel, VNPT, BKAV…) hoặc tích hợp API; tự gắn loại thuế suất "KCT" cho học phí. | M | Còn mở: chọn nhà cung cấp (Q31) |
| A14-01 | 14 Đa quốc gia | P2 | Giờ cứng GMT+7 và ngày của máy chủ (H8): 16 chỗ `plusHours(7)`, 18 chỗ dùng múi `Asia/Ho_Chi_Minh` cho job/ngày nghiệp vụ, 52 chỗ `LocalDate.now()` trong services. `TenantClock` mới dùng ở một phần luồng. Indonesia chỉ có WIB; không có múi giờ riêng cho chi nhánh. | Xem bảng ở H8 | Trung tâm ở Singapore: hạn mức ngày của thẻ bé, ngày chạy chiến dịch nạp điểm, điểm phúc lợi tháng đổi ngày lúc 1:00 sáng giờ địa phương; trung tâm ở Bali (UTC+8) bị tính "hôm nay" theo Jakarta. Thời điểm khoá/phát hành thẻ hiện lệch 7 giờ trên giao diện. | Sai ngày nghiệp vụ; hiển thị sai giờ | Dùng `TenantClock` cho mọi "hôm nay/bây giờ" nghiệp vụ; lưu thời điểm dạng có múi giờ; job duyệt theo từng tenant theo giờ địa phương; cho chi nhánh khai múi giờ riêng. | L | N |
| A14-02 | 14 Đa quốc gia | P2 | Không lưu đơn vị tiền trên hoá đơn và sổ doanh thu; đơn vị tiền suy từ quốc gia của partner lúc đọc; thiếu quốc gia thì mặc định SGD. Chuỗi có chi nhánh ở hai nước sẽ cộng lẫn tiền. | `BE/services/impl/RevenueLedgerServiceImpl.java:522`; `BE/services/impl/RegistrationServiceImpl.java:858-898` (comment: không có cột currency); `BE/utils/CurrencyResolver.java:156-159` | Chuỗi có chi nhánh TP.HCM (VND) và Singapore (SGD) cùng một root → dashboard cộng 50.000.000 VND với 5.000 SGD thành 50.005.000; trung tâm VN chưa khai quốc gia → báo cáo doanh thu ghi SGD. | Báo cáo tài chính sai | Thêm cột tiền tệ (chụp lúc ghi) cho hoá đơn và sổ doanh thu; cấm cộng khác tiền tệ hoặc quy đổi có tỉ giá chụp. | M | N |
| A14-03 | 14 Đa quốc gia | P3 | Số tiền VND có phần lẻ thập phân trong tính tín dụng rút lớp (giá trị buổi làm tròn 2 chữ số); quy đổi sang điểm làm tròn xuống, phần lẻ mất. | `BE/services/EnrollmentExitPolicy.java:39-42`, `:56-60`; `BE/services/points/PointTopupService.java:420` | Học phí 1.000.000đ cho 3 buổi → giá trị buổi 333.333,33đ; tín dụng 666.666,66đ, quy ra 666 điểm (mệnh giá 1.000đ), 666,66đ không đi đâu. | Sai lệch nhỏ, khó đối soát | Làm tròn theo đơn vị nhỏ nhất của tiền tệ (`CurrencyResolver.minorUnitsPerMajor`) ở mọi phép tính tiền; báo phần lẻ khi quy đổi điểm. | S | N |

## 4. Gap analysis so với phần mềm quản lý trung tâm phổ biến

Đối chiếu với tính năng mà các phần mềm quản lý trung tâm phổ biến ở VN (Eduspace, Center Pro, Faceworks, Bado, MONA LMS, MISA EMIS) và SEA (SchoolTracs ở Singapore, SimTrain ở Malaysia, LittleLives cho mầm non Singapore) giới thiệu trên trang của họ. Tính năng của đối thủ lấy theo trang giới thiệu của nhà cung cấp, chưa kiểm thử thực tế.

| # | Tính năng chuẩn | MoovPark | Ghi chú |
|---|---|---|---|
| 1 | CRM tuyển sinh: lead, phễu, gán sale, nhắc gọi lại, KPI | Có một phần | Có phễu, claim, nhật ký, follow-up, KPI cohort. Thiếu chống trùng (A1-01), lý do mất (A1-03), chia lead tự động, SLA theo giờ làm việc (A1-04). |
| 2 | Thu lead đa kênh (form, Facebook Lead Ads, Zalo OA) | Có một phần | Form, webhook HMAC, AI chat. Webhook bị chặn khi website tắt (A1-02); Zalo OA đã ngừng nhận (`LeadSource.ZALO` deprecated). |
| 3 | Kiểm tra đầu vào, xếp lớp theo trình độ/độ tuổi | Có một phần | Có test, khung chấm, gợi ý khoá. Không kiểm tuổi/trình độ khi đăng ký (A1-05). |
| 4 | Học thử | Có | Lách được giới hạn qua đặt chỗ công khai (A1-07). |
| 5 | Đăng ký online, giữ chỗ, hàng chờ | Có | Hàng chờ chỉ FIFO (A1-10); đếm chỗ không nhất quán (A1-06). |
| 6 | Bảng giá học phí theo khoá/gói, giá riêng theo lớp | Có | Có phiên bản giá, hiện trên website. |
| 7 | Học phí theo tháng/chu kỳ | Chưa có | A2-04. |
| 8 | Đặt cọc, trả góp, nhiều đợt | Chưa có | A2-03. |
| 9 | Giảm giá theo luật (anh chị em, combo, voucher) | Chưa có | Chỉ giảm tay trong trần % và ưu đãi tái tục sớm (A2-05). |
| 10 | Cổng thanh toán, QR | Có | PayOS, VNPAY, Stripe, PayPal, VietQR tĩnh + ảnh chứng từ. |
| 11 | Đối soát chuyển khoản tự động | Chưa có | A2-09. Phần mềm VN thường tích hợp Casso/SePay. |
| 12 | Nhắc học phí tự động (Zalo/SMS/email) | Chưa có | A2-06, A9-04. Eduspace, Center Pro, Faceworks giới thiệu thông báo học phí qua Zalo. |
| 13 | Phiếu thu/biên lai học phí, hoá đơn điện tử | Có một phần | Biên nhận có cho ví điểm; học phí chỉ có hoá đơn nội bộ, hoá đơn điện tử nhập tay (A13-05). SimTrain giới thiệu tích hợp MyInvois. |
| 14 | Báo cáo doanh thu đã thực hiện theo buổi | Chưa có | A2-07. |
| 15 | Điểm danh (giáo viên, QR/cổng) | Có | Thiếu đường cho lễ tân/trợ giảng và khoá sửa (A4-04). |
| 16 | Đơn xin nghỉ qua app | Có một phần | Chỉ giáo viên duyệt, không đồng bộ điểm danh (A4-01..03). |
| 17 | Học bù | Có một phần | Chỉ lớp khác cùng khoá, hạn ngắn (A4-05). Eduspace, SchoolTracs nêu học bù là tính năng chính. |
| 18 | Bảo lưu, chuyển lớp, rút lớp | Có một phần | Có quy trình và giới hạn; thiếu tiền chênh lệch khi chuyển (A5-04), tín dụng phụ thuộc ví (A5-02). |
| 19 | Lịch học, kiểm trùng giáo viên | Có | Không có phòng học, ngày nghỉ lễ (A6-01, A6-03). |
| 20 | Dạy thay | Có một phần | Đổi giáo viên của buổi; không lưu giáo viên gốc; lương đi theo lịch (A10-01). |
| 21 | Giáo án theo buổi, bài tập | Có | — |
| 22 | Nhận xét định kỳ, học bạ, khung đánh giá tuỳ biến | Có | Mạnh hơn mặt bằng (chữ ký, mã xác minh, nhiều bước duyệt, PDF đa ngôn ngữ). Số liệu sau duyệt chưa đóng băng (A7-01). |
| 23 | Chứng chỉ có mã xác minh | Có | Chưa có thu hồi (A7-03). |
| 24 | Cam kết đầu ra | Có | Hiếm ở đối thủ; điều kiện đọc chính sách hiện hành (A7-02). |
| 25 | Tái tục, giữ chỗ, ưu đãi sớm | Có | — |
| 26 | Cảnh báo bỏ học, khảo sát hài lòng, mời quay lại | Có | Có đồng ý nhận ưu đãi. |
| 27 | App phụ huynh (lịch, điểm danh, học phí, học bạ, chat) | Có | Web PWA + RN. |
| 28 | Thông báo qua Zalo ZNS/SMS | Chưa có | A9-04. Phổ biến ở phần mềm VN. |
| 29 | Nhiều người giám hộ, phân quyền theo người | Chưa có | A9-02. |
| 30 | Check-in/check-out, người được đón, ảnh đón | Chưa có | A9-01. LittleLives giới thiệu check-in/out có ảnh gửi người giám hộ. |
| 31 | Lương giáo viên theo buổi/giờ, phụ cấp, khấu trừ | Có một phần | Theo lịch, một đơn giá (A10-01, A10-02). |
| 32 | Hoa hồng sale/tái tục | Có một phần | Chỉ tái tục, không thu hồi (A8-01). |
| 33 | Đa chi nhánh, nhượng quyền, đối soát nội bộ | Có | Đối soát chưa phân biệt hoàn tiền thật (A11-04). |
| 34 | Dashboard điều hành | Có | Định nghĩa doanh thu lệch trang Doanh thu (A2-10). |
| 35 | Ví trả trước, điểm thưởng, POS | Có | Vượt nhu cầu trung tâm thường; rủi ro pháp lý (A12-01). |
| 36 | Đồng ý xử lý dữ liệu, yêu cầu xoá/xuất dữ liệu | Có một phần | Có xoá một phần; thiếu đồng ý theo mục đích, xuất dữ liệu (A13-01, A13-03). |
| 37 | Đa ngôn ngữ, đa tiền tệ, múi giờ | Có một phần | 6 locale; thông báo theo ngôn ngữ trung tâm (A9-03); tiền tệ, múi giờ chưa chặt (A14-01, A14-02). |
| 38 | Nhập dữ liệu từ Excel/phần mềm cũ | Có | `MigrationService`, `StudentImportService`, `ClassImportService`. |
| 39 | Website trung tâm, đăng ký học thử online | Có | — |
| 40 | AI tư vấn tuyển sinh, AI nháp nhận xét | Có | Khác biệt so với đối thủ; cần hồ sơ chuyển dữ liệu (A13-02). |

Nhận xét: MoovPark mạnh ở học vụ (học bạ, khung đánh giá, cam kết đầu ra), tái tục và chuỗi; yếu ở các việc vận hành hằng ngày mà phần mềm VN coi là cơ bản: nhắc học phí qua Zalo, đối soát chuyển khoản, trả góp/thu tháng, học bù linh hoạt, ngày nghỉ lễ, đón trẻ.

Nguồn: [Eduspace](https://eduspace.vn/), [Center Pro](https://centerpro.vn/phan-mem-quan-ly-trung-tam-ngoai-ngu/), [Faceworks](https://faceworks.vn/phan-mem-quan-ly-trung-tam-ngoai-ngu/), [Bado](https://bado.vn/giai-phap/ngoai-ngu-tin-hoc), [MONA LMS](https://mona.media/mona-lms/), [SchoolTracs](https://www.schooltracs.com/sg/blog/best-tuition-centre-management-software-singapore/), [SimTrain](https://www.getapp.sg/software/2082371/simtrain), [LittleLives Check In](https://littlelives.com/product/little-checkin).


## 5. Câu hỏi nghiệp vụ cần chủ trung tâm chốt

Mỗi câu nên chốt thành một khoá chính sách (ROOT → BRANCH → COURSE) và được chụp vào điều khoản lúc đăng ký (xem C3).

**Trạng thái: đã chốt ngày 2026-10-19.** User quyết định làm theo khuyến nghị cho mọi câu hỏi. Cột "Khuyến nghị" dưới đây là quyết định. Q32–Q38 được bổ sung sau khi chốt: đó là các finding có cờ "cần chốt = Y" mà danh sách ban đầu thiếu, áp cùng quyết định "theo khuyến nghị". Còn mở: Q31 và Q35 (cần tên nhà cung cấp), ý kiến luật sư cho A12-01. Chi tiết giá trị mặc định ở mục 5.1.

| # | Câu hỏi | Phương án | Khuyến nghị | Liên quan |
|---|---|---|---|---|
| Q1 | Vắng không phép có trừ buổi không? | A. Không trừ (mặc định hiện nay): phụ huynh dễ chịu, dễ bị lạm dụng, thất thu. B. Luôn trừ: đúng tinh thần "giữ chỗ", dễ phản ứng. C. Trừ từ lần vắng không phép thứ N trong khoá. | C, N = 2, cấu hình theo khoá; thống nhất gói `global-default` với `vn`. | H13, A11-01 |
| Q2 | Hết buổi mà chưa nạp: cho học nợ bao nhiêu buổi? | A. 0 — chặn ngay. B. Tối đa 1–2 buổi rồi chặn. C. Không giới hạn, chỉ cảnh báo. | B (2 buổi), báo phụ huynh và lễ tân mỗi buổi nợ. | A3-01, H6 |
| Q3 | Vào giữa khoá COHORT tính tiền thế nào? | A. Thu đủ khoá, buổi thiếu bù ở khoá sau. B. Thu theo buổi còn lại. C. Theo buổi còn lại + phí nhập học cố định. | B; làm tròn tới nghìn đồng. | A2-02 |
| Q4 | Hạn đóng học phí và hạn giữ chỗ, cái nào thắng? | A. Giữ chỗ kéo dài tới hết hạn đóng. B. Hạn đóng không được vượt hạn giữ chỗ. | A; hạn đóng mặc định 3–5 ngày cho lớp sắp khai giảng. | A2-01 |
| Q5 | Có nhận đặt cọc và trả góp không? | A. Không. B. Cọc giữ chỗ (ví dụ 20%) + phần còn lại trước buổi 1. C. Trả 2–3 đợt cho khoá trên ngưỡng giá. | B + C với khoá trên ngưỡng (ví dụ ≥ 10 triệu); vào lớp khi đã đóng đợt 1; đợt quá hạn 7 ngày thì nhắc rồi tạm ngừng điểm danh. | A2-03 |
| Q6 | Lớp học liên tục thu theo tháng hay theo gói buổi? | A. Gói buổi nạp trước (như hiện nay). B. Thu tháng tự động. C. Cả hai, theo khoá. | C. | A2-04 |
| Q7 | Mức giảm anh chị em/combo; có cộng dồn không? | A. Không có luật, giảm tay. B. Anh chị em 5–10% từ bé thứ hai, combo 2 khoá 5%; không cộng dồn, lấy mức cao nhất. C. Cho cộng dồn có trần tổng. | B, trần tổng 20%; ưu đãi tái tục sớm được cộng thêm. | A2-05 |
| Q8 | Ai duyệt đơn nghỉ; có tự duyệt không? | A. Chỉ giáo viên (hiện nay). B. Học vụ/lễ tân duyệt, giáo viên chỉ xem. C. Tự duyệt khi báo trước ≥ X giờ, còn lại học vụ duyệt. | C (X = 24 giờ). | A4-03 |
| Q9 | Đơn nghỉ gửi sau giờ học thì sao? | A. Từ chối. B. Ghi nhận "có phép" (không trừ buổi) nhưng không sinh quyền học bù. C. Như B nếu có giấy tờ y tế, ngược lại như vắng không phép. | C. | A4-01 |
| Q10 | Cửa sổ sửa điểm danh? | A. Không giới hạn (hiện nay). B. Sửa tự do trong 48 giờ, sau đó học vụ duyệt kèm lý do. C. Khoá theo kỳ lương/kỳ học bạ. | B, cộng khoá cứng khi kỳ học bạ LOCKED. | A4-04 |
| Q11 | Hạn và hình thức học bù? | A. Như hiện nay (hạn = bế giảng, chỉ lớp cùng khoá). B. Hạn = max(bế giảng, ngày nghỉ + 30 ngày), được bù ở khoá kế, dừng hạn khi bảo lưu. C. B + buổi bù chung cuối tháng/online do học vụ mở. | C. | A4-05 |
| Q12 | Trung tâm huỷ một buổi thì bù thế nào? | A. Quyền học bù cá nhân (hiện nay). B. Dời buổi/buổi bù cả lớp cuối khoá. C. Tín dụng tiền buổi đó. | B mặc định, A khi không xếp được buổi bù. | A6-02 |
| Q13 | Trung tâm huỷ cả lớp thì bù gì? | A. Tín dụng vào ví (hiện nay). B. Chuyển sang lớp tương đương, giữ nguyên buổi. C. Hoàn tiền phần chưa học. | Cho phụ huynh chọn B hoặc C; không bắt buộc ví điểm. | A5-02, A12-01 |
| Q14 | Chuyển lớp khác giá thì tính chênh lệch thế nào? | A. Không tính (hiện nay). B. (Giá/buổi lớp mới − giá/buổi lớp cũ) × buổi còn lại, thu thêm hoặc ghi có. | B. | A5-04 |
| Q15 | Buổi dư cuối khoá xử lý thế nào? | A. Giữ nguyên (KEEP). B. Chuyển sang khoá kế nếu ghi danh trong N ngày, quá hạn thì mất. C. Quy đổi tín dụng học phí. | B (N = 60 ngày), báo phụ huynh trước hạn 14 ngày. | A5-05 |
| Q16 | Lương giáo viên theo buổi căn cứ vào đâu? | A. Lịch (hiện nay). B. Check-in của giáo viên. C. Buổi đã điểm danh. | B, có danh sách buổi chờ xác nhận để học vụ duyệt ngoại lệ. | A10-01 |
| Q17 | Đơn giá giáo viên theo loại buổi? | A. Một đơn giá. B. Theo khoá/thời lượng. C. Theo khoá + phụ cấp sĩ số. | B. | A10-02 |
| Q18 | Hoa hồng tuyển sinh/tái tục và thu hồi? | A. Chỉ tái tục, không thu hồi (hiện nay). B. Tuyển sinh + tái tục, thu hồi nếu học viên rút trong 30 ngày. C. Như B, thu hồi tỉ lệ theo buổi đã học. | B. | A8-01 |
| Q19 | Ai được sửa chính sách liên quan tiền? | A. Chủ, học vụ (hiện nay). B. Chỉ chủ và kế toán; học vụ đề xuất. | B. | A11-03 |
| Q20 | Chống trùng lead trong phạm vi nào; lead đã LOST quay lại? | A. Theo chi nhánh. B. Cả chuỗi. Với LOST: mở lại lead cũ hoặc tạo lead mới có liên kết. | B; mở lại lead cũ, giữ người phụ trách nếu còn làm việc. | A1-01 |
| Q21 | Kiểm tuổi/trình độ khi xếp lớp? | A. Không kiểm (hiện nay). B. Chặn cứng. C. Cảnh báo, vượt phải ghi lý do. | C. | A1-05 |
| Q22 | Giới hạn học thử miễn phí? | A. Theo lead (hiện nay). B. Theo bé. C. Theo gia đình. | B. | A1-07 |
| Q23 | Thưởng giới thiệu? | A. Không. B. Điểm thưởng/giảm giá cho người giới thiệu khi bé mới nhập học. | B. | A1-08 |
| Q24 | Danh sách người đón có bắt buộc không? | A. Tuỳ chọn. B. Bắt buộc với học viên dưới 10 tuổi. C. Bắt buộc với mọi học viên dưới 16 tuổi. | B. | A9-01 |
| Q25 | Quyền mặc định của người giám hộ phụ? | A. Chỉ nhận thông báo. B. Xem + nhận thông báo; đóng tiền và đón do người chính cấp. | B. | A9-02 |
| Q26 | Tín dụng học phí để ở đâu? | A. Ví điểm (hiện nay). B. Sổ tín dụng học phí riêng, chỉ trừ vào học phí. | B. | A12-02 |
| Q27 | AI xử lý dữ liệu trẻ? | A. Bật cho mọi trung tâm (hiện nay). B. Tắt mặc định, trung tâm bật sau khi có hồ sơ chuyển dữ liệu và đồng ý của phụ huynh. | B. | A13-02 |
| Q28 | Kênh thông báo dự phòng? | A. Chỉ app. B. Zalo ZNS. C. ZNS + SMS + email theo mức quan trọng. | C cho tin học phí, huỷ buổi, đón trẻ; còn lại B. | A9-04 |
| Q29 | Ngày nghỉ và lịch bù? | A. Học vụ huỷ tay. B. Lịch nghỉ quốc gia + trung tâm; tạo lịch tự bỏ ngày nghỉ, kéo dài đủ số buổi. | B. | A6-01 |
| Q30 | SLA phản hồi lead? | A. Phút liên tục (hiện nay). B. Phút trong giờ làm việc; lead chưa liên hệ quá SLA tính vi phạm. | B, SLA khác nhau theo nguồn (quảng cáo 15 phút, form 2 giờ). | A1-04 |
| Q31 | Nhà cung cấp hoá đơn điện tử? | MISA, Viettel, VNPT, BKAV… | Chọn theo đơn vị kế toán đang dùng; ưu tiên có API. | A13-05 |
| Q32 | Danh mục lý do mất lead? | A. Ghi chú tự do. B. Danh mục cố định + ghi chú. | B: giá, lịch học, khoảng cách, chọn trung tâm khác, bé chưa sẵn sàng, không liên lạc được, khác; trung tâm thêm mục được. | A1-03 |
| Q33 | Hàng chờ có ưu tiên không? | A. Chỉ đến trước được mời trước (hiện nay). B. Ưu tiên anh chị em của học viên đang học và học viên cũ, sau đó theo thứ tự đến. | B; app phụ huynh hiện vị trí hàng chờ. | A1-10 |
| Q34 | Lịch nhắc học phí? | A. Chỉ báo khi tạo phiếu (hiện nay). B. D-3, D0, D+3, D+7 và báo chủ trung tâm khi quá hạn 14 ngày. | B, kèm nút nhắc thủ công. | A2-06 |
| Q35 | Nhà cung cấp đối soát chuyển khoản? | SePay, Casso, API ngân hàng. | Chọn theo ngân hàng trung tâm đang dùng; làm một nhà cung cấp trước. | A2-09 |
| Q36 | Check-in giáo viên kiểm gì? | A. Như hiện nay. B. Giờ máy chủ + giáo viên phải được phân công (dạy thay thì chờ học vụ duyệt). C. B + vị trí/Wi-Fi. | B bắt buộc; C do trung tâm tự bật. | A4-07 |
| Q37 | Xin đồng ý cho những mục đích nào? | A. Một ô đồng ý chung. B. Tách riêng: vận hành học tập (bắt buộc để học), xử lý bằng AI, công bố hình ảnh/tên bé, marketing. | B (luật yêu cầu đồng ý theo từng mục đích). | A13-01 |
| Q38 | CCCD học viên và ảnh đơn nghỉ? | A. Giữ như hiện nay. B. Ẩn trường CCCD với học viên dưới 14 tuổi; ảnh đính kèm đơn nghỉ xoá sau 90 ngày kể từ buổi học. | B. | A13-04 |

### 5.1 Quyết định đã chốt và giá trị mặc định

Với nền tảng SaaS, mỗi quyết định gồm hai phần: cơ chế phải xây, và giá trị mặc định trong gói chính sách mà từng trung tâm chỉnh được. Tên khoá chính sách là đề xuất, đặt theo nhóm của gói hiện có.

| Q | Quyết định | Mặc định / khoá cấu hình đề xuất | Ghi chú triển khai |
|---|---|---|---|
| Q1 | Lần vắng không phép đầu tiên trong một ghi danh không trừ buổi; từ lần thứ hai thì trừ. | `attendance.absenceChargeFrom = 2` (0 = không bao giờ trừ, 1 = luôn trừ), thay `absenceConsumesSession` | Sửa gói `global-default` cho thống nhất với `vn` (A11-01). |
| Q2 | Cho học nợ tối đa 2 buổi; báo phụ huynh và lễ tân mỗi buổi nợ; quá 2 buổi thì chặn điểm danh và quét cổng; nạp thêm thì trừ nợ trước, app ghi rõ. | `attendance.maxDebtSessions = 2` | A3-01. |
| Q3 | Vào giữa khoá COHORT: thu theo buổi còn lại × giá/buổi, thẻ phát đúng số buổi còn lại. Gói ONE_TIME: giá/buổi = giá gói ÷ số buổi của khoá. | `tuition.prorateCohort = true`, làm tròn tới 1.000đ với VND (theo đơn vị nhỏ nhất của tiền tệ khác) | A2-02. |
| Q4 | Hạn giữ chỗ kéo dài tới hết ngày hạn đóng; app chỉ hiện một hạn. | Hạn đóng theo `TuitionPlan.dueDays` (gợi ý 3–5 ngày cho lớp sắp khai giảng) | A2-01. |
| Q5 | Nhận cọc giữ chỗ; phần còn lại đóng trước buổi 1. Khoá từ ngưỡng giá trở lên được trả 2–3 đợt; vào lớp khi đã đóng đợt 1; đợt quá hạn thì nhắc, quá 7 ngày thì tạm ngừng điểm danh. | `tuition.depositPercent = 20`, `tuition.installmentMinAmount = 10.000.000đ`, `tuition.maxInstallments = 3`, `tuition.overdueBlockDays = 7` | A2-03, theo C4. |
| Q6 | Lớp ROLLING chọn theo khoá: gói buổi nạp trước hoặc thu tháng tự động. | `tuition.rollingBilling = SESSION_PACK` (giữ hành vi hiện nay), có tuỳ chọn `MONTHLY` | A2-04. |
| Q7 | Luật giảm giá: anh chị em từ bé thứ hai, combo 2 khoá; không cộng dồn với nhau (lấy mức cao nhất); ưu đãi tái tục sớm được cộng thêm; trần tổng 20%. | Mức do từng trung tâm đặt (gợi ý anh chị em 5–10%, combo 5%), mặc định chưa bật; `discount.maxTotalPercent = 20` | A2-05. |
| Q8 | Đơn nghỉ báo trước ≥ 24 giờ thì tự duyệt; còn lại học vụ hoặc lễ tân duyệt; giáo viên chỉ xem. | `leave.autoApproveNoticeHours = 24`; người duyệt: ACADEMIC, RECEPTION, chủ | A4-03. |
| Q9 | Đơn gửi sau giờ học: có giấy tờ y tế thì tính có phép (không trừ buổi) nhưng không sinh quyền học bù; không có giấy tờ thì tính như vắng không phép (theo Q1). Học vụ xét. | `leave.lateRequestPolicy = MEDICAL_ONLY` | A4-01. |
| Q10 | Sửa điểm danh tự do trong 48 giờ từ giờ bắt đầu buổi; sau đó học vụ duyệt kèm lý do và nhật ký; khoá cứng khi kỳ học bạ LOCKED. | `attendance.editWindowHours = 48` | A4-04, theo C7. |
| Q11 | Hạn học bù = max(ngày bế giảng, ngày nghỉ + 30 ngày); được bù ở khoá kế cùng chương trình; dừng hạn khi bảo lưu; học vụ mở được buổi bù chung/online. | `makeup.expiryDays = 30` (khoá có sẵn), `makeup.allowNextCourse = true`, `makeup.pauseOnFreeze = true` | A4-05. |
| Q12 | Trung tâm huỷ buổi: mặc định dời buổi hoặc thêm buổi bù cả lớp cuối khoá; chỉ cấp quyền học bù cá nhân khi không xếp được buổi bù. | `makeup.centerCancelRule = RESCHEDULE_CLASS` (khoá có sẵn trong gói, cần nối vào code) | A6-02, theo C6. |
| Q13 | Trung tâm huỷ lớp: phụ huynh chọn chuyển sang lớp tương đương (giữ buổi) hoặc hoàn phần chưa học; không bắt buộc ví điểm. | `withdrawal.centerCancelOptions = [TRANSFER, REFUND]` | A5-02, theo C8. |
| Q14 | Chuyển lớp: chênh lệch = (giá/buổi lớp mới − giá/buổi lớp cũ) × buổi còn lại; dương thì thu thêm, âm thì ghi có. | — | A5-04, theo C2. |
| Q15 | Buổi dư cuối khoá chuyển sang khoá kế nếu ghi danh trong 60 ngày, quá hạn thì mất; báo phụ huynh trước hạn 14 ngày. | `completion.leftoverRule = CARRY_TO_NEXT`, `completion.leftoverCarryDays = 60`, nhắc trước 14 ngày | A5-05. |
| Q16 | Lương theo buổi căn cứ check-in của giáo viên; có danh sách buổi chờ xác nhận để học vụ duyệt ngoại lệ. | `payroll.sessionBasis = CHECK_IN` | A10-01, theo C7. |
| Q17 | Đơn giá giáo viên theo khoá/thời lượng. | Bảng đơn giá giáo viên × khoá | A10-02. |
| Q18 | Có hoa hồng tuyển sinh (người phụ trách lead) và tái tục; thu hồi nếu học viên rút trong 30 ngày. | `commission.clawbackDays = 30`; tỉ lệ do trung tâm đặt | A8-01. |
| Q19 | Khoá chính sách liên quan tiền chỉ chủ và kế toán được sửa/công bố; học vụ tạo bản nháp đề xuất. | — | A11-03. |
| Q20 | Chống trùng lead trong cả chuỗi; lead LOST quay lại thì mở lại lead cũ, giữ người phụ trách nếu còn làm việc. | — | A1-01. |
| Q21 | Tuổi/trình độ không khớp thì cảnh báo, vượt phải ghi lý do. | — | A1-05. |
| Q22 | Giới hạn học thử miễn phí tính theo bé (hash SĐT/email + tên bé). | `admissions.trialMaxPerChild = 1`, thay `trialMaxPerLead` | A1-07. |
| Q23 | Có thưởng giới thiệu khi bé được giới thiệu nhập học: voucher giảm học phí kỳ sau, hoặc điểm thưởng nếu trung tâm có ví điểm. | Mức do trung tâm đặt | A1-08; điểm thưởng phụ thuộc kết luận pháp lý A12-01. |
| Q24 | Danh sách người đón bắt buộc với học viên dưới 10 tuổi. | `safety.pickupListRequiredUnderAge = 10` | A9-01. |
| Q25 | Người giám hộ phụ mặc định được xem và nhận thông báo; quyền đóng tiền và đón do người chính cấp. | — | A9-02, theo C5. |
| Q26 | Tín dụng học phí nằm ở sổ riêng, chỉ dùng trừ học phí. | — | A12-02, theo C8. |
| Q27 | AI xử lý dữ liệu trẻ tắt mặc định; trung tâm bật sau khi có hồ sơ chuyển dữ liệu ra nước ngoài và đồng ý của phụ huynh (Q37). | `ai.reportDraftEnabled = false` | A13-02. |
| Q28 | Tin học phí, huỷ buổi, đón trẻ gửi ZNS + SMS + email theo mức quan trọng; tin khác gửi ZNS. | Cần tài khoản ZNS/SMS của từng trung tâm (có chi phí) | A9-04. |
| Q29 | Lịch ngày nghỉ quốc gia + ngày nghỉ của trung tâm; tạo lịch tự bỏ ngày nghỉ, kéo dài tới đủ số buổi; thêm ngày nghỉ sau thì đề xuất dời buổi về cuối khoá. | Danh sách ngày lễ VN theo năm trong gói `vn` | A6-01, theo C6. |
| Q30 | SLA tính theo giờ làm việc; lead quá SLA mà chưa liên hệ là vi phạm; SLA theo nguồn. | Quảng cáo 15 phút, form 2 giờ | A1-04. |
| Q31 | **Còn mở**: chọn nhà cung cấp hoá đơn điện tử theo đơn vị kế toán đang dùng, ưu tiên có API. | — | A13-05: cần tên nhà cung cấp. |
| Q32 | Danh mục lý do mất lead như ở bảng trên, trung tâm thêm mục được. | — | A1-03. |
| Q33 | Hàng chờ ưu tiên anh chị em và học viên cũ; app hiện vị trí. | — | A1-10. |
| Q34 | Nhắc học phí D-3, D0, D+3, D+7; báo chủ khi quá hạn 14 ngày; có nút nhắc tay. | `tuition.reminderDays = [-3, 0, 3, 7]`, `tuition.escalateAfterDays = 14` | A2-06, theo C4. |
| Q35 | **Còn mở**: chọn SePay, Casso hoặc API ngân hàng theo ngân hàng trung tâm đang dùng. | — | A2-09: cần tên nhà cung cấp. |
| Q36 | Check-in giáo viên dùng giờ máy chủ, phải được phân công (dạy thay chờ duyệt); vị trí/Wi-Fi tuỳ trung tâm bật. | `checkin.requireLocation = false` | A4-07. |
| Q37 | Đồng ý tách theo 4 mục đích: vận hành học tập (bắt buộc), xử lý AI, công bố hình ảnh/tên bé, marketing (đã có). | — | A13-01, theo C9. |
| Q38 | Ẩn trường CCCD với học viên dưới 14 tuổi; ảnh đính kèm đơn nghỉ xoá sau 90 ngày kể từ buổi học. | `privacy.leaveAttachmentRetentionDays = 90` | A13-04. |

Không thuộc quyền quyết định của chủ trung tâm, vẫn **còn mở**: ý kiến luật sư cho ví điểm (A12-01) và xác minh các văn bản ghi "cần xác minh" ở A.13.


## 6. Đề xuất thay đổi nghiệp vụ

Các đề xuất dưới đây thay cách làm, không chỉ vá. Theo ghi chú dự án, môi trường production chưa có dữ liệu khách thật (cần xác nhận lại trước khi làm); nếu đúng thì không cần backfill, chỉ cần dựng lại dữ liệu demo.

| # | Đổi gì | Vì sao | Chuyển đổi dữ liệu cũ | Findings |
|---|---|---|---|---|
| C1 | **Một dịch vụ đếm chỗ** (`ClassOccupancyService`) với hai khái niệm: chỗ cố định của lớp và chỗ theo buổi. Đăng ký, duyệt, hàng chờ, tái tục dùng chỗ cố định; học thử và học bù dùng chỗ theo buổi. | Bốn chỗ tự đếm theo ba công thức → vượt sĩ số; mỗi lần thêm loại giữ chỗ mới lại phải sửa nhiều nơi. | Không cần (giá trị tính). Thêm test chéo học thử × học bù × đơn giữ chỗ. | A1-06, H1 |
| C2 | **Sổ buổi theo lô mua có đơn giá.** Mỗi bút toán PURCHASE mang đơn giá và nguồn (học phí, nạp, tặng, chuyển sang); tiêu theo FIFO. Tín dụng/hoàn, chuyển lớp, doanh thu đã thực hiện đều tính từ lô. | Công thức "tiền đơn ÷ tổng buổi" sai khi có nạp thêm, buổi chuyển, buổi tặng; không tách được doanh thu đã dạy. | Tạo lô từ các bút toán PURCHASE hiện có: đơn giá = hoá đơn gắn đơn/thẻ ÷ số buổi; buổi tặng đơn giá 0. Dữ liệu demo: dựng lại. | A5-01, A2-07, A5-04, A3-02 |
| C3 | **Ghi danh là một hợp đồng có điều khoản bất biến.** Mọi luật (vắng trừ buổi, học bù, bảo lưu, rút lớp, cam kết, buổi dư) đọc từ bản chụp chính sách của đơn; chính sách mới chỉ áp cho đơn mới. Phụ huynh và nhân viên xem được điều khoản đã chấp nhận. | Hiện bản chụp có lưu nhưng không ai đọc; đổi chính sách là đổi quyền lợi của học viên đang học. | Đơn có `policy_snapshot` (từ V62) dùng ngay; đơn cũ hơn gắn bản chính sách hiện hành và đánh dấu "trước khi có điều khoản". | A11-02, A7-02, H13 |
| C4 | **Lịch thanh toán thay cho "một phiếu thu mỗi đơn".** Một đơn có nhiều đợt (cọc, đợt 1..n, tháng); kích hoạt ghi danh khi đợt đầu được trả; hạn giữ chỗ gắn với hạn đợt đầu; nhắc nợ theo đợt. | Không có cọc, trả góp, thu tháng; hai đồng hồ hạn đóng/giữ chỗ lệch nhau. | Mỗi phiếu thu hiện có thành lịch một đợt. | A2-01, A2-03, A2-04, A2-06 |
| C5 | **Người giám hộ thay `Student.parentId`.** Bảng người giám hộ (quan hệ, chính/phụ, quyền xem/đóng tiền/đón/nhận tin, hạn chế pháp lý) + danh sách người đón + ghi nhận đón về. | Gia đình nhiều người chăm con; an toàn đón trẻ; ly thân. | `parentId` hiện tại thành người giám hộ chính có đủ quyền. | A9-01, A9-02, H14 |
| C6 | **Lịch theo khoá có ngày nghỉ.** Tạo lịch theo số buổi đã bán, tự bỏ ngày nghỉ; huỷ buổi là sự kiện cấp lớp với lựa chọn dời buổi/bù cả lớp; quyền học bù cá nhân chỉ dùng cho nghỉ có phép. | Hiện mọi tình huống trung tâm huỷ buổi đều biến thành quyền học bù cá nhân, khoá một lớp thì không bù được. | Không cần; buổi đã tạo giữ nguyên. | A6-01, A6-02, A6-05, A4-05 |
| C7 | **Điểm danh có vòng đời.** Ghi trong cửa sổ, khoá sau đó; sửa ngoài cửa sổ cần duyệt và có nhật ký; đơn nghỉ đồng bộ hai chiều với điểm danh; lương tính trên buổi đã xác nhận (check-in hoặc điểm danh). | Hiện điểm danh sửa được mọi lúc, lệch đơn nghỉ, lệch học bạ đã ký, và lương không dựa vào buổi dạy thật. | Khoá mọi điểm danh cũ hơn 48 giờ tại thời điểm triển khai. | A4-01..04, A7-01, A10-01 |
| C8 | **Tín dụng học phí là sổ riêng**, chỉ dùng để trừ học phí; ví điểm chỉ cho hàng hoá/dịch vụ phụ và chỉ mở sau khi có ý kiến pháp lý. | Tránh trộn khoản không chịu thuế vào ví hàng hoá; huỷ lớp không phụ thuộc gói có ví. | BE V94 đã ghi tín dụng mới và trả đủ phiếu học phí. Còn đối soát CREDIT lịch sử rồi trừ điểm cũ, đảo phần `POINT_TOPUP` tương ứng và ghi nghĩa vụ tín dụng còn lại; không copy nguyên số tiền nếu đã tiêu một phần. | A5-02, A12-01, A12-02 |
| C9 | **Module quyền dữ liệu**: sổ đồng ý theo mục đích, yêu cầu của chủ thể (xem/xuất/sửa/xoá/rút đồng ý) có hạn xử lý, lịch lưu giữ theo loại dữ liệu, công tắc AI theo đồng ý. | Luật 91/2025/QH15 và NĐ 356/2025 đã có hiệu lực từ 01/01/2026. | Thu lại đồng ý qua app/phiếu giấy; dữ liệu chưa có đồng ý thì giới hạn xử lý ở mục đích vận hành học tập. | A13-01..04 |
| C10 | **Chuẩn thời gian**: lưu thời điểm dạng có múi giờ, mọi "hôm nay/bây giờ" nghiệp vụ qua `TenantClock`, chi nhánh khai múi giờ riêng. | 16 chỗ GMT+7 cứng, 52 chỗ ngày máy chủ. | Trừ 7 giờ cho các cột đang lưu giờ VN (`moov_pass_keys.generated_at`, `revoked_at`, `first_scan_at`) để về cùng hệ máy chủ. | A14-01, A5-03, H8 |
| C11 | **Tiền tệ trên chứng từ**: cột tiền tệ chụp lúc ghi cho hoá đơn và sổ doanh thu; báo cáo không cộng khác tiền tệ. **Có phần nền V104 và guard summary/dashboard, đối soát nội bộ, revenue executive và nguồn tiền tệ royalty đến 2026-10-24**, xem [CURRENCY_C11.md](CURRENCY_C11.md); còn metric tiền khác, response chia nhóm, nguồn giá chưa rõ/đối soát, chính sách cơ sở phí và FE. | Chuỗi đa quốc gia; quốc gia của partner có thể đổi. | V104 không backfill theo quốc gia hiện tại; dòng cũ giữ NULL, chờ chứng cứ lịch sử. | A14-02 |
| C12 | **Một định nghĩa doanh thu**: "tiền thu thuần", "doanh thu thuần", "doanh thu đã thực hiện" là ba chỉ số có tên, cùng một bộ lọc trong code cho mọi màn hình. | Ba màn hình đang ra ba con số. | Không cần. | A2-10, A11-04 |


## 7. Lộ trình

Effort: S ≤ 3 ngày công, M ≤ 2 tuần, L > 2 tuần (ước lượng thô cho 1 dev BE + 1 dev FE). Mỗi mục có câu hỏi ở mục 5 thì phải chốt câu hỏi đó trước khi làm — **đã chốt hết ngày 2026-10-19 (mục 5.1), trừ Q31, Q35 (chọn nhà cung cấp) và ý kiến luật sư cho A12-01**. Cột "Phụ thuộc" giữ mã câu hỏi để tra giá trị mặc định ở mục 5.1.

### Tiến độ triển khai, cập nhật 2026-10-24

- Tiếp C11 phần 8: matrix/overview/export kiểm tiền tệ nguồn công nợ và tỷ lệ chi phí nhân sự trước cộng tiền. Công nợ giữ semantics số dư DUE trước ngày cuối; tỷ lệ kiểm cả payroll item và ledger doanh thu, không suy nhãn từ quốc gia. Thêm hai errorCode HTTP 400; không đổi DTO thành công, migration, số tiền hoặc quyền. Main/test compile, **437 test/42 lớp qua** (21 ca mới) và actual-query SQL PostgreSQL offline qua; **3 integration test chưa chạy assertion** vì chặn socket. Review độc lập chạy lại 437/437 test, phát hiện **6/6 mutation Java và 6/6 mutation SQL**; source thật giữ nguyên. Chưa commit/deploy; còn staff-cost trend, KPI, nguồn giá thiếu snapshot, lịch sử, FE và cash/custody C12. Contract Q13 đã đánh dấu READY cho Claude; không đổi route/payload Q13. Xem [CURRENCY_C11.md, phần 8](CURRENCY_C11.md#phần-8--guard-công-nợ-và-tỷ-lệ-chi-phí-nhân-sự-executive).

- Tiếp C11 phần 7/V105: vé bán tại quầy chụp tiền tệ từ đúng cấu hình giá vào key, PURCHASE, doanh thu và phí nền tảng; vé thu tiền thiếu/sai mã bị chặn trước lưu. Key cũ giữ NULL, không suy theo quốc gia hoặc bảng giá hiện tại. Trigger giữ mã bất biến và cho cập nhật số buổi. Toàn bộ main/test Java compile, **416 test/41 lớp qua**, gồm 17 ca standalone mới; migration V105 và fixture bảo toàn qua PostgreSQL offline. Tự rà và thử lỗi phát hiện **5/5 mutation Java, 1/1 mutation SQL**; chưa có verifier độc lập cho phần này. **2 integration test chưa chạy assertion** vì PostgreSQL nhúng bị chặn socket; chưa chứng minh Flyway/JPA/security/rollback runtime. Code và kiểm chứng offline V105 hoàn tất; chưa commit/deploy. C11/C12, dữ liệu lịch sử và FE vẫn còn việc. Xem [CURRENCY_C11.md, phần 7](CURRENCY_C11.md#phần-7--snapshot-tiền-tệ-vé-bán-tại-quầy-v105).

- Tiếp C11 phần 6, ngày 2026-10-24: phí nền tảng lấy tiền tệ từ invoice và ledger hoàn điểm; key bán lẻ thiếu snapshot giữ NULL. Ước tính royalty và DRAFT dùng mã nguồn đã xác minh; nhiều mã/NULL/rỗng trả `ROYALTY_CURRENCY_REVIEW_REQUIRED` (HTTP 400), kể cả lịch sử tổng bằng 0. Điều chỉnh ràng buộc mã của kỳ dù triệt tiêu nhau; CLOSED/COLLECTED giữ snapshot. `computeAll` kiểm riêng từng root để bảo vệ các consumer admin/thống kê phí. Main/test compile và **350 test/33 lớp** qua; rà soát độc lập map 6/6 tiêu chí và phát hiện **9/9 lỗi thử nghiệm**; **13 integration test chưa chạy assertion** vì PostgreSQL nhúng bị chặn socket, gồm 4 ca royalty mới và 9 ca settlement hiện có. Chưa chứng minh security/JPA/rollback runtime; không migration hoặc sửa dữ liệu lịch sử. Chưa commit do git metadata chỉ đọc; chưa deploy. Còn nguồn giá thiếu snapshot, các reader tiền khác, đối soát lịch sử, FE và C12. Xem [CURRENCY_C11.md](CURRENCY_C11.md#phần-6--tiền-tệ-nguồn-phí-nền-tảng-và-royalty).

- Tiếp C11 phần 5: revenue provider của matrix kiểm ledger cả kỳ hiện tại và kỳ trước phải cùng tiền tệ với nhãn chung. Nhiều mã/NULL hoặc USD dưới nhãn VND trả `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED` trước cộng tiền; không tự đổi nhãn công nợ theo doanh thu. Lỗi qua worker bất đồng bộ được truyền đúng để matrix/overview/XLSX/PDF trả HTTP 400; lỗi worker khác giữ nguyên wrapper. Giữ số tiền, so sánh 60/40 = tăng 50%, ô thiếu dữ liệu, scope, country guard và các metric khác. Main/test compile, **295 test/28 lớp** và SQL annotation PostgreSQL offline qua; HTTP standalone xác nhận đủ bốn route. Rà soát độc lập map 8/8 tiêu chí, chạy lại đủ 295 test và phát hiện **6/6 lỗi thử nghiệm**. **14 integration test chưa chạy assertion** do chặn socket; Spring security/JPA/async proxy/isolation còn pending. C11 chưa hoàn tất: còn công nợ/lương/KPI, royalty, nguồn giá thiếu snapshot, đối soát lịch sử và FE. Chưa commit hoặc deploy. Xem [CURRENCY_C11.md](CURRENCY_C11.md#phần-5--guard-doanh-thu-matrix-overview-và-export-executive).
- Tiếp C11 phần 4: revenue trend executive dùng tiền tệ ledger trong đúng root/chi nhánh được chọn/khoảng ngày; thu 100 USD rồi đảo 40 USD trên trung tâm VN trả USD và 60. Nhiều mã hoặc NULL trả HTTP 400 với `EXECUTIVE_REVENUE_CURRENCY_REVIEW_REQUIRED` trước query cộng tiền, kể cả dòng 0/âm và lịch sử đã đảo hết; kỳ rỗng giữ series và trả tiền tệ NULL. Giữ bucket, scope và metric khác; reader khai báo snapshot riêng. Main/test compile, **266 unit test/24 lớp** và query PostgreSQL offline qua; rà soát độc lập map 6/6 tiêu chí, chạy lại 31/31 ca tập trung và phát hiện **5/5 lỗi thử nghiệm**. **16 integration test chưa chạy assertion** vì chặn socket; HTTP/JPA/isolation runtime chưa được chứng minh. Chưa chốt C11; còn matrix/overview/export executive, royalty, các reader khác, nguồn giá thiếu snapshot, đối soát lịch sử và FE. Chưa commit hoặc deploy. Xem [CURRENCY_C11.md](CURRENCY_C11.md#phần-4--guard-cho-revenue-trend-executive).
- Tiếp C11 phần 3: đối soát nội bộ dùng mã ledger cho kỳ mở và mã snapshot cho CLOSED/SETTLED; root kiểm chung các nguồn liên quan trước khi trả một tổng. Nhiều mã/NULL trả `SETTLEMENT_CURRENCY_REVIEW_REQUIRED` (HTTP 400), kể cả dòng 0/âm; không suy nhãn theo quốc gia hoặc tính lại kỳ đã chốt. Chốt/ghi nhận chuyển tiền dùng snapshot transaction riêng; lỗi báo cáo root rollback thao tác ghi. Main/test compile, **226 unit test/20 lớp** và query PostgreSQL offline qua; rà soát độc lập map 6/6 tiêu chí, phát hiện **19/19 lỗi thử nghiệm** trong bản sao tạm. **27 integration test** chưa chạy assertion vì chặn socket. Chưa chứng minh HTTP/JPA/isolation/rollback runtime. Không migration mới hoặc deploy; còn royalty/executive, response chia nhóm, nguồn giá thiếu snapshot và FE. Xem [CURRENCY_C11.md](CURRENCY_C11.md#phần-3--guard-cho-đối-soát-nội-bộ).
- Tiếp C11 phần 2: summary một tiền tệ và dashboard trung tâm dùng mã ledger, không dùng quốc gia cho giao dịch đã có chứng cứ. Kỳ có nhiều mã hoặc bất kỳ dòng NULL nào trả `REVENUE_CURRENCY_REVIEW_REQUIRED` (HTTP 400), kể cả lịch sử có tổng 0; kỳ rỗng vẫn trả 0. Giữ số tiền/phí/trend/custody/phạm vi, khai báo snapshot đọc riêng. **390 unit test**, main/test compile và query SQL offline qua; rà soát độc lập map 5/5 tiêu chí, phát hiện **12/12 lỗi thử nghiệm**. **49 integration test** chưa chạy assertion vì chặn socket; chưa chứng minh HTTP/JPA/tranh chấp runtime. Không migration mới hoặc sửa dữ liệu; còn chia nhóm, executive/settlement, nguồn giá thiếu snapshot và FE. Chưa chốt C11/commit/deploy. Xem [CURRENCY_C11.md](CURRENCY_C11.md#phần-2--guard-cho-summary-một-tiền-tệ).
- Tiếp C11/A14-02 phần nền, V104: receipt và revenue chụp tiền tệ từ nguồn giao dịch; hoàn/đảo giữ mã gốc, dữ liệu thiếu chứng cứ giữ NULL. Chuẩn hoá `usd` thành `USD` khi ghi mới, không đổi nguồn giá; DB chặn đổi tiền tệ và hoàn khác mã. **374 unit test**, main/test compile và **104 migration + fixture V101–V104 qua offline**. Rà soát độc lập map 6/6 tiêu chí, phát hiện **12/12 lỗi thử nghiệm**. **39 integration test** chưa chạy assertion do chặn socket. Còn reader đa tiền tệ, nguồn giá thiếu snapshot, đối soát và FE; chưa chốt C11 hoặc commit/deploy. Xem [CURRENCY_C11.md](CURRENCY_C11.md).
- Tiếp C12/A11-04 phần 3: hai query custody chung cho Doanh thu/đối soát nhận lại dòng âm ENROLLMENT_REFUND khi exit liên kết là REFUNDED_OUTSIDE. Thu 1.000, hoàn ngoài 400 thì bucket còn 600; cấp tín dụng/đảo logic/thiếu exit giữ cách loại cũ, kỳ chỉ hoàn hiện -400. Giữ root/branch/date/NULL custodian và snapshot kỳ đã chốt. **327 unit test** và main/test compile qua; query SQL tái hiện trước vá rồi qua sau vá, net revenue SQL cũ vẫn qua. Rà soát độc lập map 6/6 tiêu chí, phát hiện **11/11 lỗi thử nghiệm**; **38 integration test** chưa chạy assertion vì chặn socket, chưa có JPA/HTTP/đối soát runtime. Không migration/data rewrite; chưa chốt toàn bộ C12, còn cash movement/tín dụng dùng lại và C11. Xem [REVENUE_C12.md](REVENUE_C12.md#phần-3--a11-04-hoàn-ngoài-làm-giảm-tiền-đang-giữ).
- Rà tiếp tương thích C8/V102 ngày 2026-10-23: luồng nạp bằng điểm cũng khoá thẻ trước khi đọc số dư; refresh request đã khoá rồi kiểm lại chủ sở hữu/trạng thái trước khi trừ ví, tránh dùng APPROVED cũ khi tín dụng đã trả xong. Giữ quote, công thức điểm và receipt POINTS. **302 unit test** qua, main/test compile; 5 ca mới và rà soát độc lập phát hiện **9/9 lỗi thử nghiệm**. **36 integration test** chưa chạy assertion vì chặn socket. Không migration; chưa commit/deploy. Xem [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#bổ-sung-tương-thích-v102--nạp-bằng-điểm-ngày-2026-10-23).
- Tiếp C12/A2-07 phần 2, ngày 2026-10-23: API finance `GET /api/partner/revenue/classes/{classId}/earned` báo giá trị buổi đã tiêu theo ngày ghi sổ, dùng FIFO C2, tách tiền tệ, đảo đúng giá lô gốc và đếm riêng buổi tặng/thiếu giá. Giữ lịch sử thẻ thu hồi/lớp đóng/học viên rút; không tự restate theo ngày lịch dạy. **297 unit test** và main/test compile qua; rà soát độc lập map 8/8 tiêu chí, phát hiện **10/10 lỗi thử nghiệm**. **33 integration test**, gồm 3 ca HTTP mới, chưa chạy assertion vì chặn socket. Không migration/data rewrite, chưa commit/deploy; còn tiền thu/custody C12, C11, báo cáo toàn chuỗi/ngày dạy và UI. Xem [REVENUE_C12.md](REVENUE_C12.md#phần-2--giá-trị-buổi-đã-tiêu-theo-ngày-ghi-sổ).
- Tiếp C12 phần 1, ngày 2026-10-23: matrix/trend executive và đóng góp partner cùng cộng mọi dòng doanh thu có dấu, bao gồm đảo/hoàn/điều chuyển; không còn giữ dư doanh thu đã đảo. Payroll ratio không tính khi doanh thu thuần không dương. Churn/custody/phạm vi/query thời gian giữ riêng; chưa giải quyết C11, tiền thu thuần, A11-04 hoặc A2-07. **285 unit test**, main/test compile và sáu query SQL đối chiếu qua offline; rà soát độc lập phát hiện **15/15 lỗi thử nghiệm**. **30 integration test** chưa chạy assertion do chặn socket, JPA/HTTP chưa xác minh. Không migration/data rewrite; chưa commit/deploy. Xem [REVENUE_C12.md](REVENUE_C12.md).
- Tiếp C8/V103: endpoint chuyển lớp nhận TUITION_CREDIT để trả đủ chênh lệch dương theo quote đã xác nhận. Giữ FIFO/nguồn/người giữ tiền và giá lô đích; không thu tiền mới. Khoá account trước lớp/thẻ, đọc lại thẻ, kiểm quyền tài chính trên replay, chặn đổi tín dụng/manual. Schema chỉ mở rộng link ghi nợ và ràng buộc, giữ phần lẻ giá trị lịch sử. **268 unit test/19 lớp qua**, main/test Java biên dịch; **103 migration và fixture V101/V102/V103 qua offline**. **24 integration test** chưa khởi động context vì chặn socket. Rà soát độc lập phát hiện 20/20 lỗi thử nghiệm. Chưa commit/deploy; còn mixed transfer/top-up, online, FE và C12. Chi tiết: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#tiếp-tục-c8--trả-chênh-lệch-chuyển-lớp-bằng-tín-dụng-v103).
- Tiếp C8/V102: trả đủ yêu cầu nạp buổi APPROVED bằng tín dụng qua API phụ huynh/staff. Giá/số buổi từ bản duyệt, FIFO đúng nguồn/người giữ tiền, PURCHASE có giá và receipt TUITION_CREDIT; gửi lặp không cấp lại. Khoá request/account/thẻ; intent/proof dùng chung khoá request và bị từ chối sau credit settlement. Bất kỳ lịch sử thanh toán ngoài nào cần đối soát trước, không tự huỷ/xoá. Các writer nạp cũ cũng khoá thẻ trước khi đọc số dư. Chưa commit/deploy, còn chênh lệch chuyển lớp, nạp kết hợp, online, FE và C12. Chi tiết: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#tiếp-tục-c8--nạp-buổi-bằng-tín-dụng-v102).
- Kiểm chứng V102: main/test Java biên dịch được, **259 unit test/19 lớp qua**; **102 migration V0–V102 (không V95) và fixture V101/V102 qua PostgreSQL offline**. **18 integration test** chưa chạy assertion vì PostgreSQL nhúng bị chặn socket; SQL offline không thay thế HTTP/rollback/concurrency qua Spring. Rà soát độc lập không phát hiện lỗi production; 12/12 tiêu chí có assertion, phát hiện 15/15 lỗi thử nghiệm trong bản sao tạm. Chưa chốt merge/deploy.
- Tiếp C8/V101: backend thanh toán kết hợp tín dụng và tiền mới tại quầy cho một phiếu DUE. API staff có quyền xác nhận tiền; kiểm tổng hai phần, tiền tệ và ngân hàng, giữ người giữ tiền từng nguồn, gửi lặp đúng request trả chứng từ cũ. Nullable snapshot và trigger giữ tổng/bất biến; không sửa lịch sử. Chưa commit/deploy; còn UI, online, nạp buổi/chuyển lớp, báo cáo C12 và kiểm chứng integration. Chi tiết: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#tiếp-tục-c8--thanh-toán-kết-hợp-tại-quầy-v101).
- Kiểm chứng V101: main/test Java biên dịch được, **213 unit test của 16 lớp qua**; **101 migration V0–V101 (không V95) và fixture V101 qua PostgreSQL offline**. **12 integration test** chưa chạy assertion do PostgreSQL nhúng bị chặn socket. Rà soát độc lập phát hiện và đã vá đường UPDATE đưa bút toán cũ vào phiếu kết hợp đã chốt; fixture có ca tái hiện. Chưa chốt merge/deploy hoặc coi SQL offline là bằng chứng HTTP/rollback/concurrency qua Spring.
- Tiếp Q13 sau commit V100 `1b901ea1`: hoàn thiện phần backend đang sửa dở cho màn hình chọn lớp. Thêm `GET /api/app/students/{studentId}/class-cancellations/{classId}/options`, nhãn lớp trong quyết định và `cancellationStartedAt` trong danh sách/chi tiết lớp. Options kiểm quyền PAY, ghi danh ACTIVE/FROZEN, cùng khoá/cây tenant, loại lớp đóng/đang huỷ và lớp đã ghi danh; giữ cờ đầy chỗ. Đã ghi lựa chọn thì không đề xuất lựa chọn khác. Không thêm migration; phần tiếp này chưa commit/deploy, UI vẫn chưa nối. Chi tiết: [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md#tiếp-tục-q13-dữ-liệu-cho-màn-hình-chọn-lớp).
- Kiểm chứng riêng bản tiếp Q13: toàn bộ Java main/test biên dịch được; **148 unit test của 13 lớp liên quan qua** bằng JUnit trực tiếp. **7 test `EnrollmentTransferIT` chưa chạy assertion** vì EmbeddedPostgres bị chặn mở socket (`java.net.SocketException: Operation not permitted`). Gradle cũng không khởi động được trong sandbox. Không chạy lại SQL migration vì bản tiếp không sửa schema. Các số 300 unit test/100 migration bên dưới là bằng chứng của bản V100 trước đó, không phải kết quả chạy lại lần này.
- V100 tiếp Q13/A5-02: đã có lựa chọn TRANSFER/REFUND của phụ huynh và quyết toán backend; giữ V99 làm điều kiện đóng cuối cùng. Không backfill đồng ý hoặc đảo tín dụng đã cấp. 300 unit test, 100 migration SQL và fixture V99/V100 qua offline; 35 integration test chưa khởi động context vì chặn socket. UI chưa nối. Chi tiết API, rollback và giới hạn: [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md).
- V99, giai đoạn 1 A5-02/Q13 trên `audit/sprint1-p0`: trạng thái đang huỷ chặn nhận mới nhưng chưa đóng lớp; chỉ đóng khi không còn ACTIVE/FROZEN hoặc đơn PENDING/PAID/WAITLISTED. Có API đọc tiến độ và gọi lại phần còn lỗi, không cấp lại tín dụng đã xử lý. Trigger chặn writer cũ nhận mới/đóng sớm và giữ metadata. Vẫn dùng tín dụng tự động như trước; **chưa có lựa chọn chuyển/hoàn của phụ huynh**, Q13 còn đang làm. 283 unit test qua, 99 migration + fixture qua offline; 23 integration test được chọn chưa khởi động context vì chặn socket. Chi tiết: [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md).
- Bản tiếp V98 trên `audit/sprint1-p0`: API SYSTEM_ADMIN ghi chứng cứ bất biến cho REDEEM/REFUND trộn nguồn, kiểm snapshot và bảo toàn số điểm, xử lý lần lượt giao dịch mơ hồ; ghi chứng cứ không đổi sổ tiền/điểm. Preview/migrate V97 dùng phân bổ đã xác nhận; huỷ đơn trả đúng nguồn. Còn ADJUST và dữ liệu thiếu/sai cần đối soát riêng. Kiểm lại đúng nhánh audit: 221 unit test qua; 98 migration V0–V98 (không có V95 của nhánh Talent) và fixture V96/V97/V98 qua PostgreSQL offline. Bộ chọn 15 integration test chưa khởi động context vì chặn socket. Chưa push/deploy. Chi tiết: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md).
- V96/V97 đã commit `9b16082a`: chuyển CREDIT chưa bị tiêu hoặc phần còn lại có nguồn xác định, có biên nhận, khoá ví/nguồn thu, giữ trần tiền/điểm và phần lẻ qua các lần chuyển. Các lần kiểm trước có 202 unit test qua và 98 migration bao gồm V95 của cây Talent lúc kiểm tra; bản V98 phía trên đã kiểm lại riêng trên audit. Không mang thay đổi Talent Wallet sang nhánh audit.
- Nhánh đang làm: `audit/sprint1-p0`; mốc C8 V96/V97 là `9b16082a`, V98 là `0f37e6f2`, nền V94 là `d1642426`, trước đó `37c3de31` (A5-04/V93) và `dc38d1be` (C2/C3/V92). V99 (`6e9f71d2`) sửa vòng đời huỷ; V100 nối lựa chọn và quyết toán. Tên nhánh giữ từ Sprint 1 nhưng đã triển khai nhiều phần Sprint 2; chưa coi toàn bộ các sprint đã hoàn tất.
- Sprint 1: cả 5 mục đã có backend theo trạng thái ghi bên dưới; A5-01 mới là bản tạm, A9-01 còn FE và các chức năng đón nâng cao. Không coi Sprint 1 đã hoàn tất toàn bộ sản phẩm.
- Sprint 2: đã có các bản backend cho sửa nhanh, quản trị đơn nghỉ/điểm danh, chính sách tiền, C3, nợ buổi, học phí giữa khoá, lịch/ngày nghỉ, đếm chỗ, chống trùng lead, lương theo buổi xác nhận, người giám hộ và quyền dữ liệu. Còn các giới hạn/FE ghi ở từng dòng. Các khối tiền chưa hoàn tất: C2 đã commit `dc38d1be` ngày 2026-10-22 nhưng còn xác minh Flyway/JPA/API integration và đối soát giá lịch sử; A5-04 có bản backend V93 (xem ngay dưới); C8 có bản backend V94: rút/huỷ lớp vào sổ tín dụng riêng, trả đủ phiếu học phí bằng tín dụng; còn chuyển CREDIT lịch sử, trả kết hợp và UI/kiểm chứng integration (A5-02/A12-02).
- Tiếp tục C8 ngày 2026-10-22, commit `d1642426`, V94: rút/huỷ lớp ghi tín dụng đúng tiền tệ theo học viên, không cần ví điểm/phụ huynh chính; request cũ WALLET_CREDIT chuyển sang TUITION_CREDIT. Trả đủ phiếu học phí DUE bằng tín dụng có khoá chống tiêu hai lần, kiểm quyền PAY/phạm vi tài chính và giữ nguồn/người giữ tiền; dùng lại lõi ghi danh/cấp buổi. CSV VAT nạp điểm bỏ CREDIT. Chưa chốt C8: chưa chuyển CREDIT lịch sử đã có thể tiêu một phần, chưa trả kết hợp tiền mới, chưa có lựa chọn chuyển/hoàn Q13 và sửa đóng lớp khi còn lỗi; còn FE/báo cáo và integration môi trường có socket. Main/test Java biên dịch được; 153 unit test qua, SQL V0–V94 (95 migration) và fixture tín dụng qua PostgreSQL offline; 30 integration test không khởi động context do chặn socket. Xem [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md).
- Tiếp tục A5-04 ngày 2026-10-22, commit `37c3de31`, V93: báo giá có hash xác nhận; thu thêm có receipt thủ công theo quyền xác nhận tiền, giá thấp hơn ghi sổ tín dụng học phí riêng; quyết toán lô, điều chuyển doanh thu giữa nơi bán nhưng giữ người giữ tiền, chống gửi lặp; giữ hợp đồng đã ký và chặn huỷ lại đơn cũ sau chuyển. Có API xem tín dụng cho phụ huynh có quyền PAY/nhân viên đúng phạm vi. Chưa có FE/thanh toán online; C8/V94 phía trên đã nối dùng tín dụng trả đủ phiếu học phí. Chi tiết: [CLASS_TRANSFER_A5_04.md](CLASS_TRANSFER_A5_04.md). C2/C3 trước đó đã commit `dc38d1be`; SQL V0–V93 (94 migration) và fixture quyết toán đã qua PostgreSQL offline; main/test Java biên dịch được, 127 unit test liên quan qua; 39 Spring/Flyway/API integration test không khởi động được vì chặn socket.
- Tiếp tục C2 ngày 2026-10-22 (đã code trên nhánh audit), V92: PURCHASE chụp tiền thực thu/tiền tệ; FIFO theo từng lô, hoàn điểm danh đúng lô, buổi nợ trừ lô mua tiếp theo; chuyển lớp/tái tục giữ giá và nguồn PURCHASE gốc; gợi ý rút lớp và huỷ lớp dùng tổng giá trị chưa học. Hoàn tiền truy về nguồn thu gốc và chặn vượt tổng đã thu qua nhiều lần hoàn. Preview trả thêm giá trị dư/tiền tệ/trạng thái đủ giá; lịch sử thiếu chứng từ phải đối soát trước khi hoàn. Chi tiết, giới hạn chuyển dữ liệu và test: [SESSION_LOTS_C2.md](SESSION_LOTS_C2.md). SQL/schema/backfill đã qua PostgreSQL 16.15 single-user (93 migration + fixture), 87 unit test liên quan qua; chưa chốt C2 để merge vì Flyway/JPA/API integration bị chặn socket; A5-04 đã nối ở V93 phía trên; C8 và báo cáo A2-07/C12 vẫn còn.
- Tiếp tục C3 ngày 2026-10-22 (đã code trên nhánh audit): tiêu chí hoàn thành và luật buổi dư nay đọc bản chụp từng ghi danh, chi tiết ở dòng **Hợp đồng ghi danh**. `completion.autoCloseDays` vẫn là lịch vận hành đóng cả lớp theo policy hiện hành.
- Xác minh lần này: biên dịch các file Java thay đổi bằng `javac` với dependencies đã cache; 16 unit test (`RenewalCarryServiceTest`, `ClassEndAssessmentRuleTest`, `OutputGuaranteeEvaluationTest`) qua bằng JUnit Launcher trực tiếp. Gradle không khởi động được vì `Could not determine a usable wildcard IP`; chạy integration trực tiếp cũng bị môi trường chặn socket PostgreSQL nhúng (`Operation not permitted`) nên chưa xác minh `EnrollmentTermsIT`, `ClassEndIT`, `RenewalOfferIT`. Cần chạy lại bằng Gradle trên môi trường cho phép socket trước khi merge.

### Kế hoạch tiếp theo sau C8/V94

Các ô đã đánh dấu là phần backend đã commit, chưa đồng nghĩa hoàn tất FE hoặc đủ điều kiện merge/deploy.

- [x] C2/C3 — FIFO theo lô và điều khoản ghi danh: `dc38d1be`, V92.
- [x] A5-04 — quyết toán chuyển lớp, thu thêm hoặc cấp tín dụng: `37c3de31`, V93.
- [x] C8 phần lõi — rút/huỷ lớp vào sổ riêng, trả đủ phiếu học phí bằng tín dụng: `d1642426`, V94.
- [ ] **Đang làm: chuyển CREDIT lịch sử, V96–V98.** V96/V97 đã commit `9b16082a`; V98 thêm chứng cứ phân bổ bất biến cho REDEEM/REFUND trộn nguồn. Người vận hành xác nhận chứng từ, phần mềm kiểm tổng điểm/phạm vi/snapshot; không coi tham chiếu tài liệu là bằng chứng đã tự xác thực. Preview/migrate dùng phân bổ đã xác nhận, giữ trần tiền/điểm, phần lẻ và nguồn khi huỷ đơn; gửi lặp không cấp trùng. Còn ADJUST, dữ liệu thiếu chứng từ/giá, sửa sai chứng cứ và xác minh integration/đối soát dữ liệu thật. 221 unit test, 98 migration trên audit và fixture V96/V97/V98 qua offline; 15 integration test chưa khởi động context vì chặn socket. Chi tiết: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md). Chưa chốt CREDIT lịch sử; phần độc lập tiếp theo trong kế hoạch là Q13/A5-02.
- [ ] **Q13 / A5-02, có backend V100:** `cancel-class` chờ phụ huynh có quyền PAY chọn, không tự cấp tín dụng. Chuyển lớp cùng course/tenant giữ buổi và giá trị, kể cả thẻ bảo lưu; hoàn phần chưa học chờ chủ sở hữu ghi chứng từ ngoài hệ thống. Lựa chọn và quyết toán có liên kết duy nhất, gửi lặp không xử lý lại; trigger chặn writer cũ và rút/chuyển để lách đồng ý. Còn UI, quy trình sửa lựa chọn, đối soát dữ liệu và integration trên môi trường có socket. Xem [CLASS_CANCELLATION_A5_02.md](CLASS_CANCELLATION_A5_02.md).
- [ ] **C8 mở rộng, có backend V101–V103:** áp một phần tín dụng và xác nhận đủ phần tiền mới tại quầy trong cùng transaction, giữ nguồn và chống gửi lặp. V102 trả đủ yêu cầu nạp đã duyệt; V103 trả đủ chênh lệch chuyển lớp tăng giá bằng tín dụng. Còn online, nạp/chuyển kết hợp, FE và integration. Xem [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md#tiếp-tục-c8--thanh-toán-kết-hợp-tại-quầy-v101).
- [ ] **A2-07/C11/C12 và FE, đang làm:** C12 phần 1 thống nhất net revenue có dấu; phần 2 báo giá trị buổi theo ngày ghi sổ cho một lớp; phần 3 trừ hoàn ngoài có chứng cứ khỏi custody. C11/V104 thêm tiền tệ từ nguồn vào receipt/ledger; summary/dashboard đã chặn kỳ có nhiều mã/NULL và dùng mã ledger cho kỳ đủ chứng cứ. Chưa chốt toàn bộ. Còn sửa reader để không cộng khác tiền tệ, phân biệt tiền thu mới với tín dụng dùng lại, bổ sung nguồn giá còn thiếu, nối UI tín dụng/Q13 và kiểm chứng integration. Xem [CURRENCY_C11.md](CURRENCY_C11.md).
- [ ] **Chốt kiểm chứng:** chạy Flyway/JPA/API và tranh chấp thanh toán trên môi trường cho phép socket; đối soát dữ liệu lịch sử trước khi merge/deploy. Bản V100 trên audit có 300 unit test qua, 100 migration SQL + fixture V99/V100 qua offline. Các integration test vẫn cần môi trường cho phép socket; kiểm SQL offline chưa thay thế Flyway/JPA/HTTP. Các bản trước cũng chưa đủ bằng chứng integration.

Chi tiết phạm vi C8 và giới hạn: [TUITION_CREDIT_C8.md](TUITION_CREDIT_C8.md). Giữ các mục C8/A5-02/A12-02 ở trạng thái **đang làm** cho đến khi xử lý các phần còn lại nêu trên.

**Sprint 1 — P0 (an toàn trẻ, tiền với phụ huynh, pháp lý)**

| Thứ tự | Việc | Phụ thuộc | Effort |
|---|---|---|---|
| 1 | **[Đã code 2026-10-19, nhánh `audit/sprint1-p0`]** A13-02: tắt mặc định "AI gợi ý" cho dữ liệu trẻ; trung tâm chỉ bật sau khi xác nhận đã có hồ sơ chuyển dữ liệu ra nước ngoài; ký DPA với nhà cung cấp LLM (việc ngoài code). Đã làm: `generateAiDraft` (`BE/services/impl/ReportServiceImpl.java`) chặn bằng `academic_policies.ai.reportDraftEnabled` (mặc định `false`, fallback `app.ai.report-draft-enabled`), ném `BusinessException AI_DRAFT_DISABLED` khi tắt. Còn lại: DPA với nhà cung cấp LLM và UI cho trung tâm tự bật policy — ngoài phạm vi code BE này. | Q27 | S |
| 2 | **[Backend đã code 2026-10-19, nhánh `audit/sprint1-p0`; còn phần FE/pháp lý]** A13-01: thông báo xử lý dữ liệu + ghi nhận đồng ý tối thiểu ở form website, đăng ký lớp, kích hoạt app; tải phiếu giấy khi nhân viên nhập tay. Đã làm (BE): sổ đồng ý append-only `parent_consents` (V84, `BE/models/ParentConsent.java`) theo 4 mục đích `ConsentPurpose` (vận hành học tập, AI, công bố hình ảnh/tên bé, marketing); `ParentConsentService` (silence = chưa đồng ý, dòng mới nhất thắng, marketing đồng bộ cờ `parents.marketing_consent` của V74, `WinbackService.setConsent` đi qua sổ); API phụ huynh `GET/PUT /api/app/consents` (không rút được vận hành học tập); API nhân viên nhập phiếu giấy `GET/PUT /api/partner/enrollments/parents/{id}/consents` (nguồn `PAPER`/`STAFF`, kiểm trung tâm); đăng ký lớp qua app (`AppRegistrationController`) ghi đồng ý vận hành học tập và nhận thêm `aiProcessingConsent`, `imagePublicationConsent`; `generateAiDraft` giờ cần thêm đồng ý `AI_PROCESSING` của phụ huynh bé (lỗi `AI_CONSENT_MISSING`). Test: `ParentConsentServiceTest`, `ReportServiceImplAiDraftDataTest`. **Chưa làm** (ngoài BE hoặc cần quyết định): văn bản thông báo xử lý dữ liệu và số phiên bản (cần pháp lý soạn), ô đồng ý trên form lead/đặt học thử website (chưa có `Parent` ở bước lead — cần lưu tạm trên lead rồi chuyển khi tạo phụ huynh), màn hình kích hoạt app, mẫu phiếu giấy PDF, UI nhân viên, thu lại đồng ý cho dữ liệu cũ. | Q37 | M |
| 3 | **[Phần code đã xong 2026-10-19, nhánh `audit/sprint1-p0`; luật sư vẫn mở]** A12-01: xin ý kiến luật sư về ví điểm (NĐ 52/2024, Luật BVQLNTD 2023); trong lúc chờ, không mở ví cho khách thật, lưu phiên bản điều khoản ví mỗi lần nạp. Đã làm: cầu chì `PointWalletLegalGate` (`BE/services/points/`) — `app.points.customer-funds-enabled` (env `APP_POINTS_CUSTOMER_FUNDS_ENABLED`, mặc định `false`) chặn đường tiền khách VÀO ví (nạp app, nạp quầy; trước V94 còn có quy đổi học phí rút lớp `WALLET_CREDIT`) bằng lỗi `POINT_LEGAL_HOLD`; điểm đã có, tiêu điểm, hoàn khi đóng ví không bị chặn. Mỗi lần nạp chụp `point_topups.terms_version` (V85, cấu hình `app.points.terms-version`). Profile test bật cầu chì để các test ví giữ nguyên. Còn lại: gửi câu hỏi cho luật sư (việc ngoài code), soạn văn bản điều khoản ví, bắt phụ huynh bấm đồng ý điều khoản khi nạp (cần FE), bật cầu chì khi có kết luận. Cập nhật V94: rút lớp `WALLET_CREDIT` là alias của `TUITION_CREDIT`, ghi vào sổ tín dụng học phí riêng nên không phụ thuộc cầu chì ví; việc mở ví cho khách thật vẫn chờ kết luận pháp lý. | — | S (code) |
| 4 | **[Bản tạm đã code 2026-10-19, nhánh `audit/sprint1-p0`; bản theo lô local 2026-10-22 ở C2 / `docs/SESSION_LOTS_C2.md`]** A5-01 (bản tạm): giá trị buổi khi rút/huỷ lớp tính trên mọi hoá đơn gắn với thẻ (đăng ký + nạp) và chỉ trên buổi có trả tiền; bản đầy đủ theo lô ở C2. Đã làm: `EnrollmentChangeService.exitFacts` cộng hoá đơn đăng ký + mọi hoá đơn nạp gắn thẻ (`invoices.moov_pass_key_id`), chia cho số buổi có trả tiền (bút toán PURCHASE nguồn `REGISTRATION`, `TOPUP_ONLINE/MANUAL/STAFF_PAID/POINTS`; buổi tặng `TOPUP_STAFF_FREE`, buổi chuyển, `STANDALONE` không tính; thẻ cũ không có bút toán mua quay về tổng buổi). Buổi đã học coi như lấy từ phần trả tiền trước. Tín dụng huỷ lớp và gợi ý rút lớp dùng số buổi trả tiền còn lại. `RevenueLedgerService.recordEnrollmentRefund` đảo doanh thu theo tỉ lệ trên cả dòng `REGISTRATION_FEE` và các dòng `MOOVPASS_TOPUP` của thẻ — nếu không, số hoàn lớn hơn dòng đăng ký sẽ bị từ chối. Ví dụ audit (10+10 buổi, mỗi đợt 2.000.000đ, đã học 6) nay ra 2.800.000đ thay vì 1.400.000đ. Test: `EnrollmentChangeIT`, `EnrollmentExitIT`. Giới hạn còn lại: thứ tự dùng buổi giả định trả tiền trước; vé `STANDALONE` không định giá được; dòng nạp trả bằng điểm được đảo ở dòng bán, không đụng dòng bù `POINT_SPEND_OFFSET`. | — | M |
| 5 | **[Backend đã code 2026-10-19, nhánh `audit/sprint1-p0`; còn phần FE]** A9-01 (bản tối thiểu): danh sách người được đón cho từng học viên, ghi nhận "đã đón bởi…" ở app giáo viên/lễ tân, báo phụ huynh. Đã làm (BE): V86 — `student_pickup_persons` (tên, quan hệ, SĐT mã hoá, ảnh), `student_pickups` (sổ đón về append-only, chụp tên người đón), `students.pickup_restriction_note` (hạn chế, vd. quyết định của toà). `StudentPickupService` + `StudentPickupController`: phụ huynh quản lý danh sách và ghi chú hạn chế (`/api/app/students/{id}/pickup*`), giáo viên của buổi ghi đón về (`POST /api/app/pickups`, phải dạy buổi đó và bé còn học lớp đó), nhân viên (CENTER/COMPLEX/PARTNER/RECEPTION/ACADEMIC) xem/sửa danh sách và ghi đón về (`/api/partner/enrollments/students/{id}/pickup*`, `POST /api/partner/enrollments/pickups`). Ghi nhận không bao giờ chặn bé ra về; người ngoài danh sách phải có lý do (`PICKUP_UNLISTED_REASON_REQUIRED`), sổ ghi `listed=false`, phụ huynh nhận cảnh báo riêng; kết quả ghi nhận trả kèm ghi chú hạn chế để nhân viên đối chiếu. Phụ huynh được báo ngay (8 ngôn ngữ). Q24: `safety.pickupListRequiredUnderAge` (mặc định 10, trong academic policy) → trạng thái trả `listRequired` / `listMissing`. Sửa kèm: endpoint nhân viên của sổ đồng ý (item 2) trước đây chỉ cho CENTER/COMPLEX, nay thêm PARTNER/RECEPTION/ACADEMIC cho khớp nhóm route. Test: `StudentPickupIT`. **Chưa làm**: màn hình app giáo viên/lễ tân/phụ huynh, mã QR đón cho người được uỷ quyền, báo cáo đón muộn, ảnh người đón (mới chỉ lưu URL), cảnh báo tự động khi người đón trùng người bị hạn chế (hạn chế mới là ghi chú tự do), người giám hộ thứ hai (A9-02/C5). | Q24 | M |

**Sprint 2 — P1 (sai nghiệp vụ hằng ngày)**

| Nhóm | Việc | Phụ thuộc | Effort |
|---|---|---|---|
| Sửa nhanh | **[A5-03 đã code 2026-10-19, nhánh `audit/sprint1-p0`: `ClassCancellationService` chỉ huỷ buổi chưa bắt đầu theo `TenantClock` của chi nhánh lớp; buổi hôm nay không rõ giờ bắt đầu giữ nguyên; test `EnrollmentExitIT`]** A5-03 (huỷ lớp theo giờ trung tâm), **[A2-01 đã code 2026-10-19, nhánh `audit/sprint1-p0`: `TuitionChargeServiceImpl.generateForRegistration` kéo hạn giữ chỗ tới hết ngày hạn đóng (giờ trung tâm) nếu hạn giữ chỗ ngắn hơn, giữ nguyên nếu dài hơn; ngày hạn đóng nay tính theo `TenantClock`; test `TuitionChargeServiceImplTest`. Chưa làm: app hiện một hạn duy nhất (FE)]** A2-01 (hạn đóng ↔ giữ chỗ), **[A1-02 đã code 2026-10-19, nhánh `audit/sprint1-p0`: `LeadService.submitFromWebhook` + `PublicWebsitePolicy.requireTenantRoot` — webhook HMAC của `PublicLeadController` và `MetaWebhookService` chỉ cần tenant tồn tại, không cần website mở; form công khai vẫn 404 khi website đóng; test `LeadWebhookWebsiteClosedIT`]** A1-02 (webhook lead), **[A3-02 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `SessionPriceResolver` — giá nạp thêm buổi = giá/buổi của gói học phí gắn với lớp (ưu tiên gói của phiếu thu đã trả gần nhất của học viên, rồi gói có mã nhỏ nhất; giá ghi đè chia cho số buổi của gói), giá thẻ chung chỉ là dự phòng; dùng ở báo giá, duyệt nạp và trần giảm giá nạp tại quầy; test `SessionPriceResolverTest`, `MoovPassTopUpServiceImplTest`]** A3-02 (giá nạp theo lớp), **[A4-01, A4-02 đã code 2026-10-20, nhánh `audit/sprint1-p0`: duyệt đơn nghỉ chuyển điểm danh ABSENT/LEAVE_REQUESTED thành LEAVE_APPROVED và hoàn buổi qua `applyAttendance`; bé đã PRESENT giữ nguyên; điểm danh vắng khi có đơn đang chờ ghi LEAVE_REQUESTED; từ chối đơn đổi LEAVE_REQUESTED thành ABSENT và áp chính sách vắng; test `SessionLedgerIT`. Chưa làm: app giáo viên (web, mobile) vẫn bỏ qua bé có đơn chờ — BE đã xử lý nên FE chỉ cần gửi ABSENT]** A4-01, A4-02 (đồng bộ đơn nghỉ ↔ điểm danh), **[A7-01 đã code 2026-10-20, nhánh `audit/sprint1-p0`: chuyên cần (có mặt/vắng/có phép) chụp vào nội dung revision APPROVE (`ReportRevision.Content.attendance`, NON_NULL để mã băm của revision cũ không đổi) nên nằm trong mã băm; học bạ đã phát hành đọc bản chụp, bản nháp và revision cũ vẫn tính trực tiếp; test `PeriodReportIT.attendanceIsFrozenAtApproval`. Chưa chụp: sĩ số lớp, thứ hạng, điểm trung bình lớp — các số này tính từ bản chụp đã phát hành của cả lớp và chỉ thay đổi khi học bạ khác được phát hành hoặc đính chính; chụp lúc duyệt sẽ làm chúng biến mất vì lúc đó các phiếu khác chưa phát hành. Cần quyết định riêng nếu muốn đóng băng cả ba]** A7-01 (chụp số liệu học bạ), **[A13-04 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `LeaveAttachmentRetentionJob` (04:30 hằng ngày) xoá file ảnh đính kèm đơn nghỉ sau `privacy.leaveAttachmentRetentionDays` ngày (mặc định 90, 0 = giữ mãi) kể từ buổi học, giữ đơn; `Student.getCccdForDisplay()` ẩn CCCD với học viên dưới 14 tuổi hoặc chưa có ngày sinh ở 3 chỗ trả `StudentDto` cho app giáo viên; test `LeaveAttachmentRetentionJobTest`, `StudentCccdDisplayTest`. Chưa làm: không có đường API ghi CCCD học viên trong BE hiện tại, nên chưa có gì để chặn nhập; FE nếu có ô CCCD cần ẩn theo tuổi]** A13-04 (CCCD, hạn lưu ảnh đơn nghỉ) | Q4, Q9 | S mỗi việc |
| Đơn nghỉ & điểm danh | **[A4-03, A4-04 đã code 2026-10-20, nhánh `audit/sprint1-p0`, V87]** A4-03 (người duyệt, gửi lại), A4-04 (cửa sổ sửa) → C7. Đã làm — đơn nghỉ: chặn buổi đã kết thúc/đã huỷ (giờ trung tâm); đơn bị từ chối gửi lại được (dùng lại dòng cũ, `submitted_at` tính lại hạn báo trước cho quyền học bù); báo trước ≥ `leave.autoApproveNoticeHours` (mặc định 24) thì tự duyệt (`auto_approved`); học vụ/lễ tân/chủ duyệt và từ chối qua `/api/partner/attendance/leave-requests/{id}/approve|reject` và xem hàng đợi `/pending` (có ghi `responded_by_user_id`, chi nhánh cần ủy quyền MANAGE_STUDENTS). Đã làm — điểm danh: chặn buổi đã huỷ, buổi ở ngày chưa tới và buổi thuộc kỳ học bạ đã khoá (mọi người, kể cả nhân viên); giáo viên chỉ ghi trong `attendance.editWindowHours` (mặc định 48) giờ kể từ giờ bắt đầu; ngoài cửa sổ học vụ/chủ sửa qua `PUT /api/partner/attendance/schedules/{id}/students/{id}` kèm lý do bắt buộc, nhật ký ở `attendance_corrections`. Test: `AttendanceGovernanceIT`; các IT cũ có buổi quá khứ/tương lai (`ClassEndIT`, `OutputGuaranteeIT`, `MakeupIT`) chỉnh lại dữ liệu mẫu. Chưa làm/khác Q8: giáo viên vẫn duyệt được đơn của buổi mình (Q8 nói chỉ xem — giữ để app giáo viên hiện hành không hỏng, cần FE trước khi bỏ); nhánh khoá kỳ học bạ chưa có test; FE (hàng đợi đơn nghỉ, màn sửa điểm danh) chưa làm; lương theo buổi xác nhận (A10-01/C7) chưa làm. Lưu ý khi triển khai: điểm danh của buổi cũ hơn 48 giờ (hoặc buổi tương lai) mà app giáo viên còn đang gửi sẽ nhận lỗi `ATTENDANCE_WINDOW_CLOSED` / `ATTENDANCE_SESSION_IN_FUTURE`; app cần hiện thông báo thay vì thử lại. | Q8, Q10 | S + M |
| Chính sách (A11-03) | **[A11-03 / Q19 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `AcademicPolicyService.publish/applyPack` từ chối (403) khi bản công bố làm đổi khoá dính tiền (`withdrawal.*`, `tuition.*`, `guarantee.*`, `registration.seatHoldHours`, `admissions.trialMaxPerLead`, `renewal.earlyBirdPercent/earlyBirdDaysBeforeEnd`, `attendance.absenceConsumesSession/maxDebtSessions`) so với bản đang hiệu lực cùng phạm vi, trừ khi người gọi là chủ trung tâm hoặc kế toán; học vụ vẫn tạo/sửa bản nháp đề xuất và công bố các khoá khác; kế toán đọc và công bố (không tạo/sửa); test `AcademicPolicyIT`. Chưa làm: bước duyệt người thứ hai (Q19 chỉ yêu cầu chủ/kế toán), trang FE hiện đề xuất chờ duyệt, nhật ký thay đổi riêng (mỗi phiên bản đã lưu `published_by_user_id`)]** | Q19 | S |
| Hợp đồng ghi danh | **[C3 / A11-02 / A7-02 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `EnrollmentTerms` — ghi danh có `registrationRequestId` đọc luật từ `policy_snapshot` của đơn (chính sách hiện hành chỉ áp cho đơn mới); ghi danh không có đơn/bản chụp dùng chính sách hiện hành và đánh dấu `preContract`; khoá thêm sau bản chụp rơi về mặc định của code. Đã nối: giới hạn bảo lưu và tín dụng/phí rút lớp (`EnrollmentChangeService`), học bù (`MakeupService.policyFor` theo từng học viên, kể cả khi trung tâm huỷ buổi), vắng có trừ buổi hay không (`SessionLedgerService.consumes(.., studentId)`), cam kết đầu ra (`OutputGuaranteeService.termsFor(.., studentId)`). Xem điều khoản đã ký: `GET /api/app/students/{sid}/classes/{cid}/terms` (phụ huynh của bé) và `GET /api/partner/enrollments/students/{sid}/classes/{cid}/terms` (nhân viên); test `EnrollmentTermsIT`. Bổ sung 2026-10-22 (đã code trên nhánh audit): `ClassEndService` xét `completion.minAttendancePct`, `requireFinalReport`, `requiredClassificationCodes` theo điều khoản từng ghi danh; mỗi `StudentEndRow` trả thêm ba tiêu chí thực tế, `completion_detail` lưu tiêu chí đã áp dụng khi chốt. Tiêu chí trên `EndReview` cấp lớp vẫn là policy hiện hành để tham khảo. `RenewalCarryService.leftoverRule(clazz, studentId)` dùng hợp đồng lớp cũ: FORFEIT khi chốt được xét riêng từng học viên; CARRY_TO_NEXT khi cấp thẻ lớp mới giữ quyền đã hứa ở lớp cũ. Không có bản chụp thì dùng policy hiện hành, thiếu khoá trong bản chụp thì mặc định code. `completion.autoCloseDays` giữ policy cấp lớp vì là thao tác vận hành chung. Thêm 3 integration test trong `EnrollmentTermsIT` (tiêu chí riêng + lưu chi tiết, KEEP/FORFEIT, carry lớp cũ + retry); thêm `RenewalCarryServiceTest` kiểm tra 6 tổ hợp snapshot/policy hiện hành. Unit test qua; integration chưa chạy được do hạn chế socket. Chưa làm: gia hạn cửa sổ đăng ký sớm/hàng chờ vẫn theo chính sách hiện hành, màn hình FE hiện điều khoản và hiển thị tiêu chí riêng từng học viên. A11-03/Q19 đã code, xem dòng Chính sách phía trên]** C3 → A11-02, A7-02 | — | M |
| Tiền | **[A3-01 đã code 2026-10-20, nhánh `audit/sprint1-p0`: học viên đã được cấp buổi (có bút toán PURCHASE/TRANSFER_IN ở lớp) được nợ tối đa `attendance.maxDebtSessions` (mặc định 2, cấu hình `app.attendance.max-debt-sessions`); `SessionLedgerService.applyAttendance` ném `SESSION_DEBT_LIMIT` khi vượt, mỗi buổi nợ báo phụ huynh (8 ngôn ngữ) và chuông cho chi nhánh; cổng quét `MoovPassServiceImpl.withinDebtAllowance` cùng giới hạn; nạp thêm cộng vào số âm nên tự trừ nợ trước; học viên không dùng thẻ giữ cách cũ (không giới hạn); test `SessionLedgerIT`. Chưa làm: app phụ huynh hiện riêng số nợ trên thẻ (thông báo đã giải thích), `LowBalanceReminderJob` vẫn dùng ngưỡng cấu hình chung]** A3-01 (nợ buổi), **[A2-02 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `CohortProration` — lớp COHORT đã có lịch, khi số buổi chưa diễn ra (từ hôm nay theo giờ trung tâm, trừ buổi huỷ) ít hơn số buổi của gói thì phiếu thu = giá đủ khoá ÷ số buổi × buổi còn lại (VND làm tròn 1.000đ, tiền tệ khác theo đơn vị nhỏ nhất) và phiếu/thẻ mang đúng số buổi còn lại, ghi chú trên phiếu; tắt bằng `tuition.prorateCohort=false`; lớp chưa khai giảng, chưa có lịch hoặc ROLLING giữ nguyên; test `CohortProrationTest`, `TuitionChargeServiceImplTest`. Chưa làm: tính theo ngày vào thật (hiện là ngày sinh phiếu thu) và gói ONE_TIME có số buổi của riêng gói khác số buổi lớp; nhập tay số buổi lúc xác nhận thủ công vẫn như cũ]** A2-02 (vào giữa khoá), **[A5-04 đã có BE V93 ngày 2026-10-22: báo giá, quyết toán thu thêm/tín dụng, điều chuyển giá trị và giữ điều khoản; xem `CLASS_TRANSFER_A5_04.md`; còn FE/online và kiểm chứng API trên môi trường có socket]**, **[A5-02 + A12-02 có BE V94 cho sổ tín dụng và trả đủ phiếu; còn chuyển CREDIT lịch sử, UI Q13 và integration; xem `TUITION_CREDIT_C8.md`]** | Q2, Q3, Q13, Q14, Q26; A5-04 cần C2 | M mỗi việc |
| Lịch | C6 → A6-01, A6-02, A4-05. **[A4-05 một phần đã code 2026-10-20: hạn quyền học bù = ngày muộn hơn giữa bế giảng và ngày nghỉ + `makeup.expiryDays` (30); bảo lưu xong (`EnrollmentChangeService.unfreeze`) dời hạn các quyền chưa đặt đúng số ngày đã bảo lưu (`MakeupService.extendForFreeze`, tắt bằng `makeup.pauseOnFreeze=false`); `expire()` dùng ngày của trung tâm; test `MakeupIT`. Chưa làm: bù ở khoá kế cùng chương trình, gợi ý buổi bù cùng bài, buổi bù chung/online do học vụ mở (Q11 phần C)]** **[C6 phần 2 (A6-02) đã code 2026-10-20: `ScheduleChangeService` — trung tâm huỷ buổi thì theo `makeup.centerCancelRule` (mặc định `RESCHEDULE_CLASS`, Q12) thêm một buổi bù cả lớp vào tuần sau buổi cuối của lớp, cùng thứ/giờ/giáo viên/bài, bỏ ngày nghỉ, dời `endDate` lớp nếu cần; không xếp được trong 12 tuần hoặc chính sách `MAKEUP_RIGHT` (giá trị của gói chính sách hiện có) thì cấp quyền học bù cá nhân như cũ; `PATCH /api/schedules/{id}` nhận thêm `date` để dời ngày (không về quá khứ, không dời buổi đã huỷ); huỷ, dời ngày/giờ, đổi giáo viên đều báo phụ huynh của lớp và giáo viên (8 ngôn ngữ); test `ScheduleChangeIT`, `MakeupIT` chỉnh. Lưu ý: trung tâm đã áp gói chính sách (`centerCancelRule=MAKEUP_RIGHT`) giữ hành vi cũ, trung tâm chưa có chính sách chuyển sang buổi bù cả lớp. Chưa làm: thêm ngày nghỉ sau khi đã có lịch thì đề xuất dời buổi, FE (nút dời ngày, hiển thị buổi bù), bù cả lớp ngoài cuối khoá/online]** **[C6 phần 1 (A6-01, A6-05) đã code 2026-10-20, nhánh `audit/sprint1-p0`, V88: bảng `center_holidays` + API `/api/partner/holidays` (xem: chủ, lễ tân, học vụ; sửa: chủ và học vụ cấp gốc), gợi ý ngày nghỉ VN 2026 (`/suggestions`, `/apply-suggestions`; CẦN đối chiếu thông báo chính thức, mã không giữ danh sách đúng); `createWeeklySchedule` bỏ ngày nghỉ và, với `untilSessionsComplete=true`, kéo dài qua `toDate` tới khi lớp đủ `numberOfSessions` (tính cả buổi đã có chưa huỷ); test `ScheduleHolidayIT`. Chưa làm: thêm ngày nghỉ sau khi đã có lịch thì đề xuất dời buổi, cảnh báo số buổi lịch khác số buổi đã bán khi không dùng cờ, FE chọn ngày nghỉ/cờ, ngày lễ các nước khác ngoài VN]** | Q11, Q12, Q29 | M + M + M |
| Tuyển sinh | **[C1 / A1-06 đã code 2026-10-20, nhánh `audit/sprint1-p0`: `ClassOccupancyService` — chỗ cố định (đang học + đơn đã duyệt chờ tiền + lời mời hàng chờ + đề nghị tái tục) cho đăng ký/duyệt/hàng chờ qua `SeatWaitlistService.seatsTaken` và `RegistrationServiceImpl.assertSeatAvailable`; chỗ theo buổi (= chỗ cố định + học bù đã đặt + học thử đã đặt nếu `trialCountsCapacity`) cho `TrialService.seatsLeft` và `MakeupService.bookableSeats`; test `ClassOccupancyServiceTest`. Hệ quả: học bù nay thấy cả đơn giữ chỗ, lời mời và học thử; học thử nay thấy học bù. Chưa làm: trừ học viên có đơn nghỉ đã duyệt khỏi chỗ theo buổi (tuỳ chính sách)]** C1 → A1-06; **[A1-01 đã code 2026-10-20: `LeadServiceImpl.reuseExistingLead` — form website, webhook fanpage/Zalo, nhập tay và tư vấn từ hồ sơ tăng trưởng tìm lead cùng SĐT/email trong CẢ chuỗi; còn mở thì ghi hoạt động "Returned via <kênh>" vào lead cũ và báo người phụ trách (`StaffNotice.LEAD_RETURNED`) hoặc nhóm SALES nếu chưa gán; LOST thì mở lại về NEW, giữ người phụ trách nếu còn làm việc; WON bỏ qua (nhu cầu mới = lead mới); khác trung tâm không gộp; test `LeadDedupeIT`. Chưa làm: thao tác gộp hai lead đã trùng sẵn, chống trùng luồng AI chat theo cả chuỗi (vẫn cùng node, 7 ngày), đặt học thử công khai chưa kiểm]** A1-01 (chống trùng lead) | Q20 | M + M |
| Lương | **[A10-01 đã code 2026-10-20, nhánh `audit/sprint1-p0`, V89: lương giáo viên PER_SESSION qua `PayrollSessionService.paidSessions` — mặc định `payroll.sessionBasis=CHECK_IN` chỉ trả buổi ĐÃ KẾT THÚC (giờ trung tâm) mà giáo viên được xếp lịch đã check-in; `ATTENDANCE` = có điểm danh của buổi; `SCHEDULE` = như cũ. Ngoại lệ: học vụ/chủ xác nhận buổi kèm lý do (`POST /api/partner/payroll/sessions/{scheduleId}/confirm`, bảng `payroll_session_confirmations`) — quên check-in hoặc dạy thay (`paidTeacherId` khác giáo viên của lịch: người dạy thay được trả, người được xếp lịch không). Danh sách buổi chờ xác nhận: `GET /api/partner/payroll/sessions/pending?month=YYYY-MM` (kế toán xem được). Sửa kèm: truy vấn đếm buổi cũ coi `status IS NULL` là chưa huỷ. Test `PayrollSessionIT`; `PayrollGenerateSnapshotIT`, `P410BranchPayrollIT` dùng helper `taughtSession` (buổi đã dạy + check-in). Chưa làm: dòng ADJUSTMENT gợi ý cho kỳ sau khi buổi thay đổi sau lúc khoá kỳ, đơn giá theo khoá/thời lượng và trợ giảng (A10-02), bước dạy thay do giáo viên khai và chờ duyệt (A4-07), FE danh sách chờ]** A10-01 (trả theo buổi đã xác nhận) | C7, Q16 | M |
| Phụ huynh | **[C5 / A9-02 (BE) đã code 2026-10-20, nhánh `audit/sprint1-p0`, V91: bảng `student_guardians` — người giám hộ CHÍNH vẫn là `students.parent_id` (đủ quyền), người giám hộ PHỤ có tài khoản phụ huynh riêng cùng trung tâm với quyền xem, nhận thông báo (mặc định bật, Q25), đóng tiền, đón (mặc định tắt) và cờ `restricted` (hạn chế pháp lý, chỉ nhân viên đặt, người chính không gỡ được). `GuardianAccessService` là nơi duy nhất trả lời "phụ huynh này làm được việc X cho học viên này không"; đã nối vào: ngữ cảnh phụ huynh và `requireStudent` (xem con), `EnrollmentNotifier` (thông báo tới người chính + người giám hộ phụ), sửa danh sách người đón (cần quyền đón), khoản học phí (cần quyền đóng tiền), xuất dữ liệu và yêu cầu xoá (chỉ người chính). API: `/api/app/students/{id}/guardians` (người chính; thêm bằng SĐT hoặc email của tài khoản đã kích hoạt) và `/api/partner/enrollments/students/{id}/guardians` (nhân viên, kèm hạn chế); test `StudentGuardianIT`. Chưa làm: gửi lời mời cho người chưa có tài khoản, đơn nghỉ/đăng ký/học bù/học bạ của giám hộ phụ (các luồng còn so `student.getParentId()` trực tiếp: đơn nghỉ, đăng ký lớp, học bù, một số màn xem), cảnh báo tự động khi người đón trùng người bị hạn chế (A9-01), mã QR đón, báo cáo đón muộn, FE]** C5 → A9-02 (người giám hộ), nâng A9-01 lên bản đầy đủ | Q25 | L |
| Quyền dữ liệu | **[A13-03 / C9 đã code 2026-10-20, nhánh `audit/sprint1-p0`, V90: duyệt xoá nay xoá thêm ghi chú tự do ở điểm danh (giữ trạng thái), lý do + ảnh đính kèm đơn nghỉ (xoá cả file), danh sách người đón và tên/ghi chú trong sổ đón về, ghi chú hạn chế đón; ngày sinh chỉ còn năm; hạn xử lý `due_at` = ngày gửi + `app.privacy.request-sla-days` (30, CẦN đối chiếu thời hạn luật định) và `DataRequestSlaJob` 08:00 nhắc chủ trung tâm một lần khi còn ≤ 3 ngày hoặc quá hạn (`StaffNotice.DATA_REQUEST_DUE`); phụ huynh xuất dữ liệu của con: `GET /api/app/students/{id}/data-export` (hồ sơ, ghi danh, điểm danh kèm ghi chú, đơn nghỉ, người đón, đồng ý, yêu cầu quyền dữ liệu). GIỮ có chủ đích: chứng từ kế toán, sổ buổi học, điểm danh dạng trạng thái, sổ đồng ý. CHƯA xử lý: học bạ đã ký/phát hành (bản bất biến có mã băm, cần quyết định pháp lý về lưu hồ sơ học tập), tin nhắn và ảnh chat, bài nộp, xoá tài khoản phụ huynh, yêu cầu sửa/rút đồng ý ngoài `/api/app/consents`, FE; test `DataRightsIT`]** A13-03 (bản đồ xoá, xuất dữ liệu) trong C9 | Sprint 1 mục 2 | M |

**Backlog — P2/P3**

| Chủ đề | Việc | Phụ thuộc |
|---|---|---|
| Thu tiền | A2-03, A2-04, A2-06 (C4); A2-05; A2-08; A2-09; A2-07 (C2); A2-11; A13-05 | C4 trước A2-03/04/06; C2 trước A2-07; Q5, Q6, Q7, Q31 |
| Báo cáo | A2-10, A11-04 (C12); A14-02 (C11) | — |
| Tuyển sinh | A1-03, A1-04, A1-05, A1-07, A1-08, A1-09, A1-10, A1-11, A1-12 | Q20–Q23, Q30 |
| Sổ buổi | A3-03, A3-04, A3-05 | — |
| Ghi danh | A5-05, A5-06, A5-07 | Q15 |
| Lịch | A6-03, A6-04, A6-05 | C6 |
| Học vụ | A7-03 | — |
| Nhân sự | A8-01, A10-02, A4-06, A4-07 | Q16–Q18 |
| Phụ huynh | A9-03, A9-04 | Q28 |
| Chính sách | A11-01, A11-03 | C3 |
| Đa quốc gia | A14-01 (C10), A14-03; H15 (sửa encoding comment) | — |

Phụ thuộc chính: C2 (lô mua) là nền cho A5-01 bản đầy đủ, A5-04, A2-07; C3 (hợp đồng ghi danh) là nền cho A7-02, A11-02, A11-01; C5 (người giám hộ) là nền cho A9-01 bản đầy đủ và A9-02; C6 (lịch có ngày nghỉ) là nền cho A6-01, A6-02, A6-05, A4-05; C7 (vòng đời điểm danh) là nền cho A4-04, A10-01; C8 (sổ tín dụng) là nền cho A5-02, A12-02; C9 (quyền dữ liệu) nối tiếp Sprint 1 mục 1–2.


## Phụ lục A. Phân tích chi tiết theo mảng

Mỗi mảng trả lời bốn câu: (a) code đang làm gì, (b) trung tâm thực tế làm thế nào, (c) lệch ở đâu, (d) thiếu gì.

### A.1 Tuyển sinh

**(a) Code đang làm gì** [Đã xác minh]

- Lead (`BE/models/Lead.java`) đi qua các bước NEW → CONTACTED → CONSULTED → TRIAL → WON, hoặc LOST (`BE/models/enums/LeadStage.java:7-14`). Nguồn: form website, webhook fanpage, AI chat, hotline, walk-in, nhập tay (`BE/models/enums/LeadSource.java`).
- Phân lead: lead công khai vào pool của node, SALES tự nhận (`claim`, có chống đua bằng câu UPDATE có điều kiện, `LeadServiceImpl.java:519-550`); chủ trung tâm gán/gán hàng loạt; chủ HQ chuyển lead xuống chi nhánh (`route`). Không có chia lead tự động (round-robin).
- Bước tự động (`BE/services/LeadFunnelService.java`): đặt test → CONSULTED, đặt học thử → TRIAL, ghi một liên hệ thật → CONTACTED (`LeadServiceImpl.java:1092-1095`); đơn của lead hết hạn/bị huỷ/bị từ chối → lead WON quay về CONSULTED kèm việc gọi lại (`LeadFunnelService.java:73-85`). Mốc `enrolledAt` đặt khi đơn được thanh toán.
- Chốt lead (`convert`, `LeadServiceImpl.java:558-618`): SALES phải có ít nhất một hoạt động chăm sóc, phải chọn học viên và lớp; hệ thống tạo học viên trạng thái "Pending enrollment" và một đơn đăng ký PENDING. Phụ huynh được tìm theo SĐT (chuẩn E.164) rồi theo email.
- Test đầu vào (`BE/services/PlacementTestService.java`): đặt lịch, nhập kết quả (điểm, mức, theo khung đánh giá, hoặc chứng chỉ ngoài), hạn dùng kết quả 180 ngày (chỉnh được bằng chính sách), gợi ý khoá theo chuỗi `level` trùng khớp.
- Học thử (`BE/services/TrialService.java`): một chỗ trong một buổi thật của lớp bật `allowTrial`; mặc định 1 lượt mỗi lead, đặt trước tối đa 30 ngày; phát thẻ vào cổng 1 lượt; giáo viên điểm danh và nhận xét.
- Đăng ký (`BE/services/impl/RegistrationServiceImpl.java`): PENDING (chờ duyệt) → PAID (đã duyệt, giữ chỗ 72 giờ mặc định) → CONFIRMED (đã thu tiền, vào lớp, phát thẻ buổi học, ghi doanh thu). Lớp đầy lúc đăng ký → WAITLISTED; có chỗ thì mời người đầu hàng, giữ chỗ 48 giờ (`SeatWaitlistService.java:46-98`). Hết hạn giữ chỗ → EXPIRED (job hằng giờ `SeatHoldExpiryJob`). Duyệt vượt sĩ số cần lý do của chủ trung tâm.
- KPI phễu (`BE/services/impl/KpiServiceImpl.java:529-582`): cohort theo tháng tạo lead; tỉ lệ chuyển đổi = WON / tổng lead; có thêm doanh thu thật theo hoá đơn, số lead có test, có học thử, đã nhập học; SLA phản hồi mặc định 120 phút.
- Frontend: SALES dùng `moovpark-center-web` (pipeline, follow-ups, chi tiết lead); lễ tân/admin dùng `moovpark-web` (đơn đăng ký, học thử); giáo viên ghi học thử ở `moovpark-teacher-web` và app RN; phụ huynh nhận/từ chối chỗ được mời ở `moovpark-family-web/src/screens/class-browse.tsx:63` và RN.

**(b) Trung tâm thực tế làm thế nào**

- Lễ tân/sale tra SĐT trước khi tạo lead; một phụ huynh quay lại qua kênh khác vẫn là một lead, giữ người phụ trách cũ. Lead quảng cáo trả tiền được phân tự động theo vòng hoặc theo chi nhánh gần nhà, gọi trong 5–15 phút giờ hành chính.
- Mỗi lead mất phải có lý do (giá, lịch, khoảng cách, chọn trung tâm khác, bé chưa sẵn sàng) để marketing chỉnh thông điệp.
- Xếp lớp dựa trên test đầu vào và độ tuổi; học vụ là người chốt lớp, sale không tự chọn lớp lệch trình độ.
- Giữ chỗ thường bằng đặt cọc (một phần học phí) với lớp khai giảng sau 2–4 tuần; hàng chờ có ưu tiên cho học viên cũ và anh chị em.
- Học thử miễn phí giới hạn theo bé/gia đình, không theo số lần điền form. Giới thiệu (word of mouth) là kênh lớn nhất với trung tâm trẻ em ở VN, thường có thưởng cho người giới thiệu.

**(c) Lệch ở đâu**

- Chống trùng lead chỉ có ở luồng AI (A1-01); webhook fanpage bị chặn trái comment (A1-02).
- Lead mất không có lý do; chủ trường đổi WON trơn được (A1-03).
- KPI SLA thưởng cho việc bỏ mặc lead và không tính giờ làm việc (A1-04).
- Không kiểm tuổi/trình độ khi xếp lớp; kết quả test không gắn với đơn (A1-05).
- Đếm chỗ không nhất quán giữa đăng ký, học thử, học bù (A1-06, H1).
- Giới hạn học thử theo lead bị lách (A1-07).

**(d) Thiếu gì**

- Nguồn REFERRAL và người giới thiệu (A1-08); thông tin con có cấu trúc (A1-09); ưu tiên hàng chờ (A1-10).
- Chia lead tự động theo luật; lịch hẹn tham quan có nhắc; mẫu tin nhắn Zalo/SMS gửi từ CRM (hiện chỉ có nháp AI cho lead AI chat, `LeadServiceImpl.java:104-136`).
- Đặt cọc giữ chỗ (xem mảng 2, A2-03).
- Ghi nhận sự đồng ý xử lý dữ liệu khi phụ huynh điền form (xem mảng 13).

### A.2 Học phí và thu tiền

**(a) Code đang làm gì** [Đã xác minh]

- Bảng giá `TuitionPlan` (`BE/models/TuitionPlan.java`): ONE_TIME (trọn gói) hoặc PER_SESSION (giá/buổi × số buổi), có phiên bản (sửa giá = đóng bản cũ, tạo bản mới), giá ghi đè theo lớp (`ClassTuitionPlan.priceOverride`), cờ hiện trên website.
- Sau khi duyệt đơn, nhân viên chọn gói → sinh một `TuitionCharge` (DUE), có giảm giá tay trong trần % của nhân viên (mặc định 20, `FinanceSettings`), cộng ưu đãi tái tục sớm do hệ thống áp (`TuitionChargeServiceImpl.java:101-170`). Phụ huynh được báo số tiền.
- Thu tiền theo ba đường: (1) phụ huynh trả qua cổng (PayOS/VNPay/Stripe/PayPal) từ phiếu thu hoặc từ link của đơn; webhook có chống lặp, so số tiền, khoá theo thứ tự phiếu thu → đơn; (2) phụ huynh nộp ảnh chuyển khoản, nhân viên duyệt (`ManualPaymentProofServiceImpl`); (3) nhân viên xác nhận tay tại quầy (tiền mặt/chuyển khoản, bắt buộc chứng từ nếu chuyển khoản; nhân viên không được gõ số tiền khi đơn chưa có phiếu thu).
- Xác nhận thanh toán (`applyConfirmedPayment`, `RegistrationServiceImpl.java:1320-1366`): tạo hoá đơn CONFIRMED, đơn → CONFIRMED, vào lớp, ghi `REGISTRATION_FEE` vào `revenue_ledger`, phát một thẻ buổi học đủ số buổi, đánh dấu lead đã nhập học.
- Tiền vào cổng mà không áp được (đơn đã huỷ, sai số tiền) được ghi sổ `unapplied_payments` và báo kế toán (`UnappliedPaymentService`). Job đối soát mỗi 10 phút hỏi lại cổng cho các link treo 20 phút–24 giờ (`TuitionReconciliationJob`).
- Công nợ (`CollectionHubServiceImpl`): danh sách phiếu thu DUE/quá hạn/đã trả theo phạm vi, cờ "đang có ảnh chờ duyệt", "đang có link".
- Hoá đơn điện tử: chỉ lưu trạng thái, số hoá đơn, thuế suất do kế toán nhập tay (`PartnerInvoiceController.java:140-155`); phát hành ở phần mềm ngoài.

**(b) Trung tâm thực tế làm thế nào**

- Học phí theo khoá (ví dụ 24 buổi/3 tháng) hoặc theo tháng với lớp học liên tục. Vào giữa khoá thì thu theo buổi còn lại, hoặc thu đủ và cho học bù ở khoá sau.
- Khoá đắt (IELTS, lập trình) thường chia 2–3 đợt; lớp khai giảng xa thì nhận cọc giữ chỗ.
- Giảm giá có luật rõ: anh chị em, đăng ký 2 khoá, học viên cũ tái tục sớm, voucher sự kiện; ai được giảm và vì sao phải tra lại được.
- Nhắc học phí qua Zalo/SMS trước và sau hạn; quá hạn lâu thì tạm ngừng xếp lớp.
- Chuyển khoản là kênh chính; đối soát tự động theo nội dung chuyển khoản là tiêu chuẩn của phần mềm VN hiện nay.
- Kế toán ghi nhận doanh thu theo kỳ dạy (doanh thu chưa thực hiện cho phần chưa dạy); quản lý vẫn cần xem tiền thu trong tháng.

**(c) Lệch ở đâu**

- Hạn đóng và hạn giữ chỗ là hai đồng hồ riêng; đồng hồ ngắn hơn huỷ phiếu thu (A2-01).
- Vào giữa khoá vẫn thu đủ, phát đủ buổi (A2-02, H9).
- Ba định nghĩa doanh thu (A2-10, H11).
- Khoản tiền lạc chỉ đóng được bằng xử lý ngoài hệ thống (A2-08).

**(d) Thiếu gì**

- Trả góp/đặt cọc (A2-03), thu tháng cho lớp ROLLING (A2-04), luật giảm giá (A2-05), nhắc nợ (A2-06), doanh thu đã thực hiện (A2-07), đối soát ngân hàng tự động (A2-09), yêu cầu hoá đơn công ty trong app (A2-11).
- Phiếu thu/biên lai học phí có số thứ tự để in cho phụ huynh (biên lai hiện chỉ có ở ví điểm, `BE/services/points/PointReceiptPdfService.java`).
- Phí trễ hạn: hiếm gặp ở trung tâm trẻ em VN, xếp P3 nếu chủ trung tâm muốn.

### A.3 Sổ buổi học và MoovPass

**(a) Code đang làm gì** [Đã xác minh]

- `session_ledger` là nguồn sự thật số buổi (`BE/services/SessionLedgerService.java`): bút toán PURCHASE khi phát thẻ/nạp thêm, CONSUME/ABSENCE_CHARGED/CONSUME_REVERSAL khi điểm danh (idempotent theo học viên + buổi), FORFEIT khi rút lớp, TRANSFER_OUT/IN khi chuyển buổi dư. `moov_pass_keys.remaining_sessions` là bản sao cập nhật cùng transaction.
- Mọi nguồn điểm danh (giáo viên, quét cổng, học bù) đi qua `applyAttendance`. Có mặt/đi muộn luôn tiêu buổi; vắng không phép chỉ tiêu khi chính sách `attendance.absenceConsumesSession` bật; nghỉ có phép không tiêu.
- Mỗi đơn đăng ký phát một thẻ (loại 3, SESSION) với tổng buổi bằng số buổi của lớp; nạp thêm cộng vào chính thẻ đó (`MoovPassKey.addSessions`).
- Job 03:30 đối chiếu thẻ với sổ và báo chủ trung tâm (`SessionLedgerReconciliationJob`); job 09:00 nhắc phụ huynh lớp ROLLING khi còn ≤ 2 buổi (`LowBalanceReminderJob`).
- Quét cổng: chặn thẻ đã khoá, thẻ hết buổi, thẻ quét lần hai trong ngày; tự tạo điểm danh "có mặt" và báo phụ huynh.

**(b) Trung tâm thực tế làm thế nào**

- Số buổi còn lại là thứ phụ huynh hỏi nhiều nhất; mỗi thay đổi phải giải thích được (buổi nào, ai điểm danh, vì sao hoàn).
- Hết buổi mà phụ huynh chưa đóng: đa số trung tâm cho học "nợ" 1–2 buổi rồi nhắc, quá mức thì mời ra ngoài lớp; con số nợ phải hiện cho lễ tân.
- Giá nạp thêm buổi theo đúng lớp/khoá đang học.

**(c) Lệch ở đâu**

- Điểm danh giáo viên không có chặn hay cảnh báo khi hết buổi, còn cổng thì chặn (A3-01, H6).
- Giá nạp lấy một giá chung của trung tâm (A3-02).
- Bút toán không gắn thẻ lọt khỏi đối soát; bảo lưu không huỷ học bù đã đặt (A3-03, H5).
- Một lần quét tiêu mọi buổi trong ngày (A3-04).

**(d) Thiếu gì**

- Chính sách nợ buổi và báo cáo nợ buổi (A3-01).
- Đối soát theo cặp học viên–lớp; giải thích biến động số buổi cho phụ huynh trong app (lịch sử bút toán).
- Loại thẻ rõ ràng thay cho số ma (A3-05, H10).

### A.4 Điểm danh, nghỉ phép, học bù

**(a) Code đang làm gì** [Đã xác minh]

- Chỉ giáo viên được phân công của buổi mới điểm danh được (`AttendanceServiceImpl.recordAttendance`, `BE/controllers/AttendanceController.java:60-95`); có endpoint ghi hàng loạt. Học viên học bù đã đặt được điểm danh dù không ghi danh ở lớp đó; buổi học bù tiêu từ thẻ lớp gốc.
- Phụ huynh gửi đơn nghỉ (lý do, ảnh); giáo viên duyệt/từ chối. Đơn được duyệt mà gửi trước giờ học ≥ 24 giờ (chính sách `makeup.noticeHours`) thì sinh quyền học bù, tối đa 2 quyền mỗi ghi danh (`makeup.maxPerTerm`). Trung tâm huỷ buổi thì mọi học viên đang học nhận một quyền, không giới hạn.
- Quyền học bù: đặt vào buổi tương lai của lớp khác cùng khoá còn chỗ, trong hạn; huỷ đặt khi buổi chưa bắt đầu; nhắc phụ huynh một lần khi sắp hết hạn; hết hạn bởi job 02:15 UTC.
- Quét cổng tự đánh "có mặt", ghi đè cả "vắng" đã có.
- Check-in giáo viên có/không có ảnh, mỗi buổi một lần.

**(b) Trung tâm thực tế làm thế nào**

- Lễ tân hoặc trợ giảng thường điểm danh thay giáo viên (đặc biệt với lớp nhỏ tuổi); học vụ sửa điểm danh sai có lý do và có nhật ký.
- Đơn xin nghỉ do lễ tân/học vụ xử lý (giáo viên đang đứng lớp), nhiều nơi tự duyệt khi báo trước đủ giờ.
- Điểm danh khoá sau 24–48 giờ; sửa sau đó phải duyệt, vì ảnh hưởng tiền (số buổi), lương và học bạ.
- Học bù ưu tiên đúng bài đã nghỉ; nếu không có lớp phù hợp thì tổ chức buổi bù chung cuối tháng hoặc bù online; buổi nghỉ sát cuối khoá được bảo lưu sang khoá sau.

**(c) Lệch ở đâu**

- Duyệt/từ chối đơn không đồng bộ điểm danh và sổ buổi (A4-01, A4-02, H2).
- Luật gửi và duyệt đơn quá hẹp (A4-03, H3).
- Không có cửa sổ/khoá sửa (A4-04, H4).
- Hạn và phạm vi học bù không khớp thực tế (A4-05, H7); quyền học bù không bị thu hồi khi bé vẫn đi học (A4-06).

**(d) Thiếu gì**

- Đường điểm danh/sửa điểm danh cho lễ tân, học vụ, trợ giảng, có nhật ký.
- Báo cáo "buổi chưa điểm danh" để học vụ đuổi theo giáo viên.
- Buổi bù chung/online/1-1; ghép học bù theo bài học.
- Check-in giáo viên có kiểm giờ, vị trí và nối với lương (A4-07).

### A.5 Thay đổi ghi danh

**(a) Code đang làm gì** [Đã xác minh]

- Bảo lưu (`EnrollmentChangeService.freeze`): chỉ học viên ACTIVE; tối đa 90 ngày và 1 lần mỗi ghi danh (chính sách `freeze.maxDays/maxTimes`, chủ trung tâm vượt được kèm lý do); nhả chỗ, khoá thẻ (lý do FROZEN), mời người chờ, báo phụ huynh. Job nhắc 7 ngày trước hạn; hết hạn không tự huỷ. Quay lại phải còn chỗ.
- Chuyển lớp: chỉ học viên ACTIVE, lớp đích cùng chuỗi còn chỗ; chuyển thẻ cùng số buổi còn lại sang lớp mới (bút toán TRANSFER_OUT/IN), huỷ quyền học bù của lớp cũ; không tính chênh lệch giá (comment ghi rõ).
- Rút lớp (`EnrollmentExitService.exit`): ba kết quả — không hoàn, tín dụng vào ví điểm (lễ tân/học vụ tối đa bằng mức gợi ý), đã hoàn ngoài hệ thống (chỉ chủ trung tâm). Gợi ý theo `EnrollmentExitPolicy`: chưa học → 100% trừ phí; còn ≥ 50% buổi → giá trị buổi chưa dùng; còn ít hơn → 0. Buổi còn lại bị FORFEIT; doanh thu đảo đúng phần trả lại (`ENROLLMENT_REFUND`).
- Huỷ đơn đảo toàn bộ doanh thu chỉ còn cho đơn nhập nhầm chưa học buổi nào (`assertFullReversalAllowed`).
- Trung tâm huỷ lớp (`ClassCancellationService`): đóng lớp, huỷ buổi từ hôm nay, huỷ đơn chưa xong, rồi từng học viên rời lớp với tín dụng 100% phần chưa học vào ví; lỗi từng người được trả về danh sách `failures`.
- Kết thúc khoá (`ClassEndService`): job mở đợt rà soát cho lớp COHORT đã qua ngày kết thúc; học vụ xem chuyên cần, phiếu kỳ cuối, chốt hoàn thành/chưa hoàn thành; áp luật buổi dư FORFEIT nếu đặt; checklist chứng chỉ, đề nghị tái tục, họp phụ huynh.

**(b) Trung tâm thực tế làm thế nào**

- Bảo lưu: phổ biến khi bé ốm dài ngày, đi du lịch hè, ôn thi ở trường; giữ số buổi, quay lại vào lớp cùng trình độ đang mở (không nhất thiết lớp cũ).
- Chuyển lớp: do đổi lịch hoặc sai trình độ; chênh lệch học phí thu thêm hoặc trả lại theo buổi còn lại; chuyển giữa chi nhánh cần đối soát doanh thu nội bộ.
- Rút lớp: hầu hết trung tâm VN có chính sách "không hoàn tiền, cho bảo lưu/chuyển nhượng"; nếu hoàn thì theo tỉ lệ buổi còn lại, trừ phí; trung tâm huỷ lớp thì phải bù 100% phần chưa học hoặc chuyển lớp tương đương.
- Kết thúc khoá: tổng kết chuyên cần và kết quả, cấp chứng chỉ, họp phụ huynh, mời tái tục; buổi dư được bù hoặc chuyển khoá sau.

**(c) Lệch ở đâu**

- Định giá buổi khi rút/huỷ lớp sai khi có buổi nạp thêm hoặc chuyển sang (A5-01).
- Tín dụng phụ thuộc ví điểm (A5-02); huỷ lớp theo ngày máy chủ (A5-03).
- Chuyển lớp thiếu phần tiền và phần chi nhánh (A5-04).
- Buổi dư chỉ xử lý khi tái tục qua đề nghị (A5-05); chuyên cần cuối khoá không tính theo thời gian học viên ở lớp (A5-06).
- Trạng thái học viên sửa tay được và có thể mâu thuẫn (A5-07, H12).

**(d) Thiếu gì**

- Sổ tín dụng học phí độc lập với ví điểm; chuyển nhượng khoá học cho người khác (anh chị em) — nhiều trung tâm VN cho phép.
- Thời gian báo trước khi rút lớp (`withdrawal.noticeDays` có trong gói nhưng không có code đọc).
- Bảo lưu giữ chỗ (`freeze.keepsSeat` không có code đọc); bảo lưu kèm minh chứng.

### A.6 Lịch học và nguồn lực

**(a) Code đang làm gì** [Đã xác minh]

- Tạo buổi đơn lẻ hoặc theo tuần (`ScheduleServiceImpl.createSchedule`, `createWeeklySchedule`): giáo viên mặc định là chủ nhiệm lớp, có thể chỉ định giáo viên khác cho từng buổi/slot (dạy thay); chặn giáo viên không còn hoạt động; kiểm trùng giờ theo giáo viên hoặc lớp; gắn bài học (`ClassScheduleLesson`) cho buổi.
- Sửa buổi: đổi giáo viên, giờ, trạng thái; chuyển sang CANCELLED thì cấp quyền học bù cho học viên đang học. Không đổi được ngày.
- Xoá buổi: xoá cứng.
- `AcademicCalendarServiceImpl` quản lý năm học, loại kỳ, kỳ báo cáo (OPEN/GRADING/LOCKED), gắn lớp vào kỳ — phục vụ học bạ, không phải lịch nghỉ.
- Giáo viên check-in mỗi buổi một lần (có/không ảnh). Họp phụ huynh theo lớp có nhắc lịch (`ClassMeetingService`, `ClassMeetingReminderJob`).

**(b) Trung tâm thực tế làm thế nào**

- Lên lịch theo khoá: số buổi cố định, ngày khai giảng, các thứ trong tuần; tự né ngày lễ (Tết, 30/4–1/5, 2/9) và ngày trung tâm đóng cửa; ngày kết thúc tự lùi.
- Giáo viên nghỉ: học vụ tìm người dạy thay hoặc dời buổi cả lớp, báo phụ huynh ngay qua Zalo/app; lương buổi đó trả cho người dạy thật.
- Phòng học là nguồn lực hạn chế, xếp lịch phải tránh trùng phòng; học viên học nhiều môn cần tránh trùng giờ.

**(c) Lệch ở đâu**

- Không có ngày nghỉ (A6-01); huỷ buổi chỉ có quyền học bù cá nhân, không dời được ngày, không báo phụ huynh khi đổi giờ (A6-02).
- Xoá buổi kéo theo xoá quyền lợi (A6-04); số buổi lịch không gắn với số buổi đã bán (A6-05).

**(d) Thiếu gì**

- Phòng học, lịch bận giáo viên, cảnh báo trùng giờ học viên (A6-03).
- Quy trình dạy thay có ghi nhận người dạy thay và lý do (hiện chỉ là đổi `teacherId` của buổi, không lưu giáo viên gốc).

### A.7 Học vụ và đánh giá

**(a) Code đang làm gì** [Đã xác minh]

- Chương trình → khoá (có level, độ tuổi, thứ tự lộ trình) → bài học; buổi học gắn bài học qua `ClassScheduleLesson`.
- Bài tập (`AssignmentServiceImpl`): giao theo buổi, phụ huynh nộp thay con, đánh dấu nộp muộn so với hạn, giáo viên chấm điểm chữ tự do.
- Khung đánh giá (`assessment/*`, `AssessmentFrameworkService`): một tài liệu JSON có môn/kỹ năng, thang điểm, trọng số, công thức, xếp loại; có bộ mẫu (4 kỹ năng, IELTS, Cambridge…).
- Kỳ đánh giá (`AcademicPeriod`): OPEN → GRADING (chốt khung cho từng lớp, kế thừa giáo viên môn) → LOCKED (phải duyệt hết phiếu hoặc đánh dấu không phát hành; mở khoá chỉ chủ trung tâm, có lý do).
- Phiếu kỳ (`PeriodReportServiceImpl`): DRAFT → SUBMITTED → RETURNED/APPROVED theo số bước duyệt (học vụ bước 1, chủ trung tâm mọi bước), có revision, chữ ký tay/điện tử, mã xác minh + QR, chế độ phát hành (khi duyệt/hẹn ngày/thủ công), phụ huynh xác nhận đã xem có nhắc; nháp nhận xét AI (che tên bé và bạn cùng lớp).
- Cuối khoá: chứng chỉ (mã xác minh, cấp hàng loạt cho người hoàn thành), cam kết đầu ra (điều kiện đo được, hạn nộp kết quả, quyền học lại 0 đồng), hồ sơ phát triển (growth profile).

**(b) Trung tâm thực tế làm thế nào**

- Học bạ/phiếu nhận xét định kỳ là "sản phẩm" phụ huynh nhìn thấy; sau khi gửi thì không được tự đổi. Muốn sửa phải phát hành lại có ghi chú.
- Cam kết đầu ra là điều khoản hợp đồng; điều kiện phải theo đúng bản đã ký lúc đăng ký.
- Chứng chỉ thu hồi phải tra cứu được trạng thái "đã thu hồi".

**(c) Lệch ở đâu**

- Số liệu trên học bạ đã ký vẫn thay đổi theo dữ liệu sống (A7-01).
- Điều kiện cam kết đọc chính sách hiện hành (A7-02).

**(d) Thiếu gì**

- Theo dõi tiến độ giảng dạy theo giáo án (buổi nào đã dạy bài nào thực tế, so với kế hoạch) để học bù đúng bài (liên quan A4-05).
- Thu hồi chứng chỉ có trạng thái (A7-03).

### A.8 Tái tục và giữ chân

**(a) Code đang làm gì** [Đã xác minh]

- Đề nghị tái tục (`RenewalOfferService`): nhân viên (hoặc tự động) mời học viên đang học sang lớp kế; đề nghị giữ một chỗ của lớp đích tới hết `renewal.priorityHoldDays` (mặc định 14 ngày); phụ huynh nhận trong app thì tạo đơn có đồng ý điều khoản và duyệt luôn, ưu đãi đăng ký sớm được chụp lúc nhận; từ chối/quá hạn thì nhả chỗ.
- Bảng tái tục (`RenewalPlanningService`), KPI tái tục (`RenewalKpiService`), luật buổi dư (A5-05).
- Hoa hồng tái tục cho giáo viên lớp cũ, tính lúc tạo kỳ lương, chống trả hai lần bằng khoá nguồn (`RenewalCommissionService`).
- Rủi ro rời bỏ (`ChurnRiskServiceImpl`): điểm theo chuyên cần 28 ngày, nợ phí, đánh giá, đơn nghỉ, quét thẻ; quy trình xử lý (`ChurnRiskWorkflowServiceImpl`); khảo sát cuối khoá → báo SALES / tự đánh "không tiếp tục"; chiến dịch mời quay lại (`WinbackService`) chỉ gửi cho phụ huynh đồng ý nhận ưu đãi.

**(b) Trung tâm thực tế làm thế nào**

- Tái tục bắt đầu 3–4 tuần trước bế giảng: họp phụ huynh, gửi kết quả, mời lớp kế với ưu đãi đóng sớm; giữ chỗ cho học viên cũ trước khi mở bán ngoài.
- Hoa hồng tái tục/tuyển sinh gắn với tiền thực thu và bị thu hồi nếu học viên rời sớm.

**(c) Lệch ở đâu**

- Hoa hồng không thu hồi, không có hoa hồng tuyển sinh (A8-01).
- Danh sách rủi ro rời bỏ dựa vào trạng thái "đang học" vốn có thể sai (A5-07).

**(d) Thiếu gì**

- Khoá `renewal.windowDaysBeforeEnd` có trong gói nhưng chưa có code dùng để tự mở mùa tái tục (H13).
- Chương trình giới thiệu bạn bè (xem A1-08).

### A.9 Phụ huynh và liên lạc

**(a) Code đang làm gì** [Đã xác minh]

- Một tài khoản phụ huynh có nhiều con; mỗi con một phụ huynh. App phụ huynh (family-web PWA + RN): lịch, điểm danh, đơn nghỉ, học bù, học phí, học bạ, xác nhận đã xem học bạ, đề nghị tái tục, ví điểm, chat với trường.
- Thông báo: in-app + push (OneSignal) qua `NotificationServiceImpl.notifyParentUser`, ngôn ngữ = ngôn ngữ của trung tâm; quét cổng báo "đã đến lớp".
- Quyền riêng tư: phụ huynh chỉ xem con mình; đồng ý nhận ưu đãi (`marketingConsent`) tách khỏi thông báo vận hành; SĐT/email phụ huynh mã hoá khi lưu.

**(b) Trung tâm thực tế làm thế nào**

- Gia đình VN thường có bố, mẹ, ông bà cùng theo dõi; người đưa đón thay đổi theo ngày; trung tâm trẻ em giữ danh sách người được đón và gọi xác nhận khi có người lạ.
- Kênh liên lạc chính là Zalo (nhóm lớp, Zalo OA/ZNS); app chỉ là kênh phụ với nhiều phụ huynh.
- Trung tâm có học viên nước ngoài gửi thông báo song ngữ hoặc theo ngôn ngữ phụ huynh chọn.

**(c) Lệch ở đâu**

- Không có người giám hộ thứ hai, không có danh sách người đón (A9-01, A9-02, H14).
- Thông báo theo ngôn ngữ trung tâm (A9-03); phụ huynh không có app thì không nhận gì (A9-04).

**(d) Thiếu gì**

- Ghi nhận đón về và báo phụ huynh; đón muộn.
- Kênh Zalo ZNS/SMS/email dự phòng có nhật ký gửi.
- Phân quyền theo người giám hộ (xem/đóng tiền/đón/nhận tin).

### A.10 Nhân sự và lương

**(a) Code đang làm gì** [Đã xác minh]

- Hợp đồng lương theo người (`StaffCompensation`): MONTHLY, PER_SESSION (giáo viên), HOURLY/DAILY/WEEKLY (nhập số công tay); phụ cấp cố định; quy tắc khấu trừ % lương cứng theo đơn vị.
- Kỳ lương theo tháng và theo đơn vị vận hành (P4.10): DRAFT (tạo lại được, bám hợp đồng hiện hành) → LOCKED (chỉ thêm dòng ADJUSTMENT) → duyệt → đã chi. Hoa hồng tái tục sinh lúc tạo kỳ (A8-01).
- KPI SALES theo cohort lead (A1-04).

**(b) Trung tâm thực tế làm thế nào**

- Lương giáo viên part-time tính theo buổi/giờ thực dạy, đối chiếu chấm công (check-in) và điểm danh; buổi dạy thay trả cho người dạy thay.
- Đơn giá khác nhau theo khoá, thời lượng, sĩ số; trợ giảng được trả riêng.
- Sau khi chốt lương, sai sót được điều chỉnh ở kỳ sau.

**(c) Lệch ở đâu**

- Căn cứ trả lương là lịch, không phải buổi dạy thật (A10-01).
- Một đơn giá cho mọi loại buổi (A10-02).

**(d) Thiếu gì**

- Hoa hồng tuyển sinh, thu hồi hoa hồng (A8-01).
- Chấm công giáo viên dựa vào check-in có kiểm (A4-07).
- Điều chỉnh tự động khi dữ liệu buổi dạy thay đổi sau khoá kỳ.

### A.11 Chuỗi và nhượng quyền

**(a) Code đang làm gì** [Đã xác minh]

- Cây tenant: CENTER (trụ sở chỉ quản lý) → PARTNER (chi nhánh); COMPLEX (tổ hợp vừa là trụ sở vừa là địa điểm) → PARTNER (khu). Trục `operated_by` ROOT/THIRD_PARTY cho chi nhánh nhượng quyền/khu cho thuê (`OperatingUnitService`); trụ sở chỉ xem dữ liệu vận hành của đơn vị do bên thứ ba vận hành.
- Uỷ quyền theo công tắc (`DelegationGuard`, `DelegatedCapability`): quản lý nhân sự, tuyển dụng, giáo viên, lương, MoovPass…
- Chính sách học vụ kế thừa ROOT → BRANCH → COURSE (`AcademicPolicyService.resolve`), chỉ cấp trụ sở được viết (gồm role ACADEMIC); áp gói quốc gia tạo chính sách ROOT.
- Doanh thu: mỗi dòng sổ chia `zone_net`/`complex_net` theo tỉ lệ hoa hồng chi nhánh chụp lúc ghi; đối soát chi nhánh theo kỳ (`SettlementServiceImpl`): hoa hồng tính cả dòng đảo, tiền đang giữ loại dòng đảo. Phí nền tảng MoovPark (`RoyaltyService`) tính trên tổng tiền của cây COMPLEX/CENTER Hyper.
- Dashboard điều hành (`executive/*`): ma trận chi nhánh × chỉ số (doanh thu, ghi danh, nghỉ học, công nợ, sức chứa, hài lòng, tỉ lệ chi phí nhân sự).

**(b) Trung tâm thực tế làm thế nào**

- Chuỗi đặt khung chính sách chung (học phí sàn, hoàn tiền, bảo lưu) và cho chi nhánh chỉnh trong biên; chi nhánh nhượng quyền nộp phí nhượng quyền theo doanh thu đã thực thu, có đối soát tiền thu hộ/chi hộ.
- Học viên chuyển chi nhánh thì doanh thu chưa thực hiện đi theo học viên.

**(c) Lệch ở đâu**

- Khoá chính sách không có hiệu lực (A11-01); bản chụp điều khoản không dùng (A11-02); ACADEMIC đổi được luật tiền (A11-03).
- Đối soát tiền đang giữ không phân biệt hoàn tiền thật với tín dụng (A11-04); chuyển lớp khác chi nhánh không chuyển doanh thu (A5-04); dashboard doanh thu khác trang doanh thu (A2-10).

**(d) Thiếu gì**

- Biên cho chính sách chi nhánh (trụ sở khoá khoá nào chi nhánh không được nới).
- Đối soát doanh thu chưa thực hiện giữa chi nhánh khi học viên học chéo/chuyển.

### A.12 Ví điểm

**(a) Code đang làm gì** [Đã xác minh]

- Một chương trình điểm mỗi root (COMPLEX, hoặc CENTER gói Hyper; chi nhánh nhượng quyền bị loại), cần cờ gói `allow_points` (`PointsAccessGuard`). Điểm nạp (có giá trị tiền, không hết hạn) và điểm thưởng (giá trị 0, có hạn, không dùng ở khu cho thuê).
- Nạp: online, chuyển khoản có ảnh, tại quầy; chiến dịch nạp; trần số dư mặc định 50 triệu. Từ 2026-10-08: nạp là bán — ghi doanh thu `POINT_TOPUP`, hoá đơn có thuế suất do chủ cấu hình, biên nhận số T…; khi tiêu thì ghi dòng bán của người bán và dòng bù âm ở root để tổng không đếm hai lần.
- Không hoàn tiền cho khách; chỉ có "huỷ lần nạp nhầm" (chưa tiêu) và "đóng ví" khi đóng chương trình (hoàn điểm nạp chưa tiêu, `POINT_REFUND`).
- Tín dụng rút lớp/huỷ lớp đi vào ví dưới dạng lần nạp kênh CREDIT (A12-02). POS thu ngân, kho, phiếu quà tặng cho điểm thưởng (W10, đang làm theo `WALLET_RECEIPTS_VAT_PLAN.md`). Thẻ MoovPass của bé trả bằng điểm với hạn mức ngày do phụ huynh đặt.

**(b) Thực tế**

- Khu vui chơi/food court dùng thẻ trả trước khép kín là phổ biến; trung tâm giáo dục thì hiếm dùng ví, thường dùng "tín dụng học phí" chỉ để đóng khoá sau.
- Tiền trả trước của người tiêu dùng là khoản nhạy cảm: cần điều khoản rõ, có đường hoàn khi trung tâm ngừng dịch vụ.

**(c) Lệch / rủi ro**

- Chưa có xác nhận pháp lý cho mô hình (A12-01); tín dụng học phí trộn vào ví hàng hoá (A12-02); tín dụng rút lớp phụ thuộc ví (A5-02).
- Job điểm chạy theo múi giờ cứng `Asia/Ho_Chi_Minh` (`BE/services/points/PointBonusExpiryJob.java:26`, `PointStaffAllowanceService.java:76`, `PointRewardJob.java:61`) — xem H8.

**(d) Thiếu gì**

- Sổ tín dụng học phí riêng; điều khoản ví được chấp nhận và lưu phiên bản khi nạp.

### A.13 Pháp lý và tuân thủ

Ghi chú: đây không phải ý kiến pháp lý. Bảng dưới ghi tình trạng văn bản theo nguồn đã tra ngày 2026-10-19; chỗ "cần xác minh" phải hỏi luật sư hoặc cơ quan quản lý trước khi kết luận.

| Văn bản | Tình trạng | Liên quan tới MoovPark |
|---|---|---|
| Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 | Hiệu lực từ 01/01/2026 (đã đối chiếu nguồn: Công báo, Bộ Công an) | Điều 9: đồng ý tự nguyện, theo từng mục đích, im lặng không phải đồng ý. Điều 24: trẻ em — người đại diện thực hiện quyền; công bố thông tin đời tư của trẻ từ đủ 7 tuổi cần đồng ý của cả trẻ và người đại diện. Điều 20: chuyển dữ liệu ra nước ngoài phải lập hồ sơ đánh giá tác động, gửi trong 60 ngày từ lần chuyển đầu. Điều 26: dữ liệu sức khoẻ cần đồng ý. Điều 8: phạt tới 5% doanh thu năm trước (chuyển xuyên biên giới), tối đa 3 tỷ đồng với vi phạm khác. (Số điều theo bản tóm tắt nguồn thứ cấp — đối chiếu văn bản gốc.) |
| Nghị định 356/2025/NĐ-CP hướng dẫn Luật BVDLCN | Hiệu lực 01/01/2026, thay Nghị định 13/2023/NĐ-CP (đã đối chiếu nguồn) | Thủ tục đáp ứng yêu cầu của chủ thể dữ liệu, hồ sơ đánh giá tác động, nhân sự bảo vệ dữ liệu. Đồng ý đã thu hợp lệ theo NĐ 13 trước 01/01/2026 vẫn còn giá trị. |
| Nghị định 254/2026/NĐ-CP về hoá đơn, chứng từ điện tử | Hiệu lực 01/07/2026, thay NĐ 123/2020 và NĐ 70/2025 theo các nguồn bình luận (cần xác minh văn bản gốc, điều khoản chuyển tiếp) | Lập hoá đơn khi thu tiền dịch vụ; "Bán cho người tiêu dùng" khi người mua không cung cấp thông tin; hoá đơn từ máy tính tiền cho bán lẻ/ăn uống (liên quan POS ví điểm, `WALLET_RECEIPTS_VAT_PLAN.md`). |
| Luật Thuế GTGT số 48/2024/QH15 | Hiệu lực 01/07/2025; Điều 5 khoản 13: dạy học, dạy nghề theo pháp luật giáo dục thuộc diện không chịu thuế (đã đối chiếu nguồn: thư viện pháp luật, Bộ Tài chính) | Học phí không chịu thuế nếu trung tâm hoạt động đúng giấy phép giáo dục (cần xác minh theo loại giấy phép của từng trung tâm); hàng hoá bán ở quầy, nạp điểm dùng cho hàng hoá thì chịu thuế → không được trộn tín dụng học phí vào ví hàng hoá (A12-02). |
| Thông tư 29/2024/TT-BGDĐT về dạy thêm, học thêm | Hiệu lực 14/02/2025, thay TT 17/2012 (đã đối chiếu nguồn) | Không dạy thêm cho học sinh tiểu học trừ nghệ thuật, thể thao, kỹ năng sống; cơ sở dạy thêm có thu tiền phải đăng ký kinh doanh và công khai môn, thời lượng, học phí; giáo viên trường công không dạy thêm có thu tiền cho học sinh mình đang dạy. Phạm vi áp dụng với trung tâm ngoại ngữ/kỹ năng: **cần xác minh**. |
| Thông tư 21/2018/TT-BGDĐT (trung tâm ngoại ngữ, tin học); Thông tư 09/2024/TT-BGDĐT (công khai) | TT 21/2018 hiệu lực từ 10/10/2018, tình trạng 2026 **cần xác minh**; TT 09/2024 hiệu lực 19/07/2024 cho cơ sở thuộc hệ thống giáo dục quốc dân, áp dụng cho trung tâm tư nhân **cần xác minh** | Công khai học phí, điều kiện hoạt động — liên quan trang website công khai học phí (`tuition_plans.is_public`). |
| Nghị định 52/2024/NĐ-CP về thanh toán không dùng tiền mặt | Ban hành 15/05/2024; ví điện tử chỉ do ngân hàng/tổ chức trung gian thanh toán được cấp phép cung ứng | Ví điểm nhiều người bán: ranh giới "thẻ trả trước khép kín" và "trung gian thanh toán" **cần luật sư** (A12-01). |
| Luật Bảo vệ quyền lợi người tiêu dùng 2023 + Nghị định 55/2024/NĐ-CP | Hiệu lực 01/07/2024 (đã đối chiếu nguồn: Bộ Công Thương) | Hợp đồng theo mẫu/điều kiện giao dịch chung; với dịch vụ trong danh mục phải đăng ký thì phải đăng ký và công khai trước khi nhận tiền trả trước. Giáo dục/ví điểm có thuộc danh mục không, điều khoản "không hoàn tiền" có hiệu lực không: **cần xác minh**. |
| Thái Lan: PDPA B.E. 2562 (2019) | Hiệu lực đầy đủ từ 01/06/2022 | Trẻ dưới 10 tuổi cần đồng ý của người có quyền cha mẹ; 10–20 tuổi tuỳ trường hợp (hướng dẫn PDPC 07/09/2022). |
| Malaysia: PDPA 2010 sửa đổi 2024 | Hiệu lực theo ba đợt 01/01/2025, 01/04/2025, 01/06/2025 (DPO, báo vi phạm dữ liệu) | Cần quy trình báo sự cố; hoá đơn điện tử MyInvois theo lộ trình doanh thu (mốc 2026–2027 **cần xác minh** vì đã đổi nhiều lần). |
| Indonesia: Luật PDP số 27/2022 | **Cần xác minh** điều khoản về trẻ em và ngày hết chuyển tiếp | Nguồn tổng quan cho biết cần đồng ý của cha mẹ với người dưới 18 tuổi. |

**(a) Code đang làm gì** [Đã xác minh]

- Mã hoá khi lưu SĐT/email phụ huynh, SĐT/email lead, CCCD học viên; tra cứu qua blind index.
- Đồng ý nhận ưu đãi (`marketingConsent`, nguồn APP/STAFF); đồng ý điều khoản học vụ khi đăng ký (bản chụp + phiên bản, nhưng không ai đọc lại — A11-02).
- Yêu cầu xoá dữ liệu do phụ huynh gửi từ app, trung tâm duyệt → ẩn danh một phần + xoá dữ liệu AI (A13-03). Dọn đính kèm chat theo gói.
- AI: che tên bé và bạn cùng lớp trước khi gửi; dịch vụ AI có lớp chặn PII cho chat tư vấn (`maskPii`).

**(b) Thực tế cần có**

- Thông báo xử lý dữ liệu và đồng ý theo mục đích, tách cho trẻ em; quy trình đáp ứng yêu cầu (xem, sửa, xoá, rút đồng ý) có hạn xử lý; hồ sơ đánh giá tác động xử lý và chuyển dữ liệu ra nước ngoài; quy trình báo sự cố.
- Hoá đơn cho mọi khoản thu; hợp đồng/điều khoản đăng ký học được lưu và xem lại được.

**(c) Lệch / (d) Thiếu**

- A13-01 đến A13-05; A12-01 (ví điểm); A11-02 (điều khoản đã chấp nhận không được dùng/hiển thị); A9-01 (an toàn đón trẻ).
- Không có nhật ký truy cập dữ liệu học viên theo người xem (ai đã xem hồ sơ bé nào) để phục vụ điều tra sự cố [Suy luận — chưa tìm thấy bảng nhật ký truy cập dữ liệu học viên; có `AuditLogService` cho thao tác quản trị].

Nguồn đã tra (2026-10-19):

- Luật 91/2025/QH15: [Công báo](https://congbao.chinhphu.vn/van-ban/luat-so-91-2025-qh15-45578.htm), [Bộ Công an](https://bocongan.gov.vn/chinh-sach-phap-luat/bai-viet/luat-bao-ve-du-lieu-ca-nhan-chinh-thuc-co-hieu-luc-thi-hanh-tu-ngay-01-01-2026-1767186124), [luattri.com](https://luattri.com/library/luat/91-2025-qh15-bao-ve-du-lieu-ca-nhan)
- NĐ 356/2025/NĐ-CP: [Thư viện pháp luật](https://thuvienphapluat.vn/van-ban/Quyen-dan-su/Nghi-dinh-356-2025-ND-CP-huong-dan-Luat-Bao-ve-du-lieu-ca-nhan-687428.aspx), [LuatVietnam](https://luatvietnam.vn/dan-su/diem-moi-cua-nghi-dinh-356-2025-so-voi-nghi-dinh-13-2023-ve-bao-ve-du-lieu-ca-nhan-568-106269-article.html)
- NĐ 254/2026/NĐ-CP: [Thư viện pháp luật](https://thuvienphapluat.vn/phap-luat-doanh-nghiep/bai-viet/chinh-thuc-da-co-nghi-dinh-thay-the-nghi-dinh-123-va-nghi-dinh-70-ve-hoa-don-dien-tu-nghi-dinh-254-2026-nd-cp-22136.html), [MISA AMIS](https://amis.misa.vn/279369/nghi-dinh-254-2026/)
- Luật Thuế GTGT 48/2024/QH15: [Bộ Tài chính hỏi đáp](https://portal.mof.gov.vn/hoidapcstc/home/cthoidap/160447), [MISA](https://sme.misa.vn/345865/dich-vu-dao-tao-co-chiu-thue-gtgt-khong/)
- TT 29/2024/TT-BGDĐT: [Tuổi Trẻ](https://tuoitre.vn/plo/bo-gddt-cong-bo-quy-dinh-moi-ve-day-them-hoc-them-109828359.htm), [Thư viện pháp luật](https://thuvienphapluat.vn/van-ban/Giao-duc/Thong-tu-29-2024-TT-BGDDT-quy-dinh-day-them-hoc-them-622469.aspx)
- TT 09/2024, TT 21/2018: [Bộ GD&ĐT](https://vqa.moet.gov.vn/vi/thong-bao-quan-ly-bao-dam/thong-bao/thong-tu-so-09-2024-tt-bgddt-ngay-03-thang-6-nam-2024-quy-dinh-ve-cong-khai-trong-hoat-dong-cua-cac-co-so-giao-duc-thuoc-he-thong-giao-duc-quoc-dan-thay-the-thong-tu-so-36-2017-tt-bgddt-47.html), [Tư liệu văn kiện](https://tulieuvankien.dangcongsan.vn/he-thong-van-ban/van-ban-quy-pham-phap-luat/thong-tu-so-212018tt-bgddt-ngay-2482018-cua-bo-giao-duc-va-dao-tao-ban-hanh-quy-che-to-chuc-va-hoat-dong-cua-trung-tam-4659)
- NĐ 52/2024/NĐ-CP: [Luật Minh Khuê](https://luatminhkhue.vn/quy-dinh-ve-vi-dien-tu-va-the-tra-truoc-theo-nghi-dinh-52-2024-nd-cp.aspx)
- Luật BVQLNTD 2023, NĐ 55/2024: [Bộ Công Thương](https://moit.gov.vn/tin-tuc/bao-chi-voi-nguoi-dan/nhung-diem-moi-cua-nghi-dinh-so-55-2024-nd-cp-quy-dinh-chi-tiet-mot-so-dieu-cua-luat-bao-ve-quyen-loi-nguoi-tieu-dung-20.html)
- Malaysia PDPA 2024: [Baker McKenzie](https://insightplus.bakermckenzie.com/bm/data-technology/malaysia-personal-data-protection-amendment-act-2024-to-come-into-force); MyInvois: [NST](https://www.nst.com.my/amp/news/nation/2025/06/1226501/lhdn-e-invoice-implementation-revenue-below-rm5mil-deferred-jan-1-2026)
- Thái Lan PDPA: [Securiti](https://securiti.ai/pt-br/blog/consent-requirements-under-thailands-data-protection-framework); trẻ em APAC: [A&O Shearman](https://www.aoshearman.com/en/insights/ao-shearman-on-data/navigating-consent-emerging-trends-in-childrens-data-privacy-across-apac)

### A.14 Đa quốc gia

**(a) Code đang làm gì** [Đã xác minh]

- `TenantClock` (`BE/services/TenantClock.java`) suy múi giờ từ quốc gia của node (chi nhánh chưa khai thì lấy của trung tâm mẹ) qua `TimeZoneResolver`; một số luồng mới dùng nó (học thử, học bù, rà soát cuối khoá, cam kết).
- Tiền tệ: `TuitionPlan`, `TuitionCharge`, ví điểm, lương có cột tiền tệ. V104 thêm bản chụp từ nguồn cho hoá đơn và sổ doanh thu; chưa backfill lịch sử và chưa sửa toàn bộ báo cáo đang suy từ quốc gia/cộng lẫn tiền tệ. Xem [CURRENCY_C11.md](CURRENCY_C11.md). Làm tròn theo đơn vị nhỏ nhất ở một số chỗ (ưu đãi sớm), chỗ khác cố định 2 chữ số.
- Ngôn ngữ: app có 6 locale (vi, en, th, id, ms, zh); thông báo cho phụ huynh dựng theo ngôn ngữ trung tâm (A9-03); nội dung do trung tâm nhập có dịch tự động (`TranslationListener`).

**(b) Thực tế**

- Chuỗi ở SEA cần đúng "hôm nay" theo từng địa điểm (Indonesia có 3 múi giờ), báo cáo tách theo tiền tệ, thông báo theo ngôn ngữ phụ huynh chọn.

**(c) Lệch / (d) Thiếu**

- A14-01 (H8), A14-02, A14-03, A9-03.
- Múi giờ khai riêng cho từng chi nhánh; tỉ giá chụp khi cần gộp báo cáo nhiều nước.

