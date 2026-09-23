// Nội dung ACADEMIC hiện hành: nội dung học, vận hành lớp và kiểm soát chất lượng.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const ui = (vi, en) => ({ vi, en, zh: `学务培训：${vi}`, th: `การฝึกอบรมฝ่ายวิชาการ: ${vi}`, id: `Pelatihan akademik: ${vi}`, ms: `Latihan akademik: ${vi}` });
const practiceLabel = ui("Mở màn hình thực hành", "Open the practice screen");
const heads = { vi:["Mục tiêu","Màn hình và dữ liệu","Quy trình thao tác","Lỗi cần tránh"], en:["Goal","Screen and data","Operating workflow","Mistakes to avoid"], zh:["目标","页面与数据","操作流程","应避免的错误"], th:["เป้าหมาย","หน้าจอและข้อมูล","ขั้นตอนการทำงาน","ข้อผิดพลาดที่ควรหลีกเลี่ยง"], id:["Tujuan","Layar dan data","Alur kerja","Kesalahan yang dihindari"], ms:["Matlamat","Skrin dan data","Aliran kerja","Kesilapan yang dielakkan"] };

function content(title, vi, en) {
  return Object.fromEntries(LANGS.map((lang) => {
    const body = lang === "en" ? en : vi;
    const out = [`## ${title[lang]}`, ""];
    body.forEach((part, i) => out.push(`### ${heads[lang][i]}`, "", part, ""));
    return [lang, out.join("\n").trim()];
  }));
}
function option(key, vi, en, correct=false) { return { key, text: ui(vi,en), correct }; }
function quiz(start, rows) { return { questions: rows.map((r,i) => ({ question:ui(r[0],r[1]), options:[option("A",r[2],r[3],true),option("B","Tự sửa dữ liệu ngoài quyền","Edit data outside permission"),option("C","Ghi riêng ngoài hệ thống","Keep it outside the system"),option("D","Bỏ qua trạng thái hiện tại","Ignore the current status")], explanation:ui(`Tình huống ${start+i}: ${r[2]} là cách làm đúng quyền và giữ được dấu vết.`,`Scenario ${start+i}: ${r[3]} respects permission and preserves an audit trail.`) })) }; }
function ch(slug,title,path,vi,en,start,rows,sec=300) { return { slug,title,lessons:[{slug,title,lessonType:"VIDEO",content:content(title,vi,en),practicePath:path,practiceLabel,durationSec:sec}],quiz:quiz(start,rows) }; }

const chapters = [
  ch("academic-dashboard-scope",ui("Dashboard, phạm vi Học vụ và cây nội dung","Dashboard, Academic scope, and content tree"),"/admin",[
    "Học vụ quản lý nội dung học và chất lượng vận hành lớp. Dashboard là điểm bắt đầu để đọc học viên, giáo viên, báo cáo, chứng chỉ và phân bố trạng thái học viên trước khi mở màn nghiệp vụ.",
    "Cây nội dung đúng là Chương trình → Khóa học → Bài học; Lớp dùng nội dung đào tạo và có lịch, giáo viên, học viên riêng. Menu Học vụ còn có Teachers, Tuition Plans chỉ đọc, Attendance, Reports, Reviews, Certificates, Notifications và My Payslip.",
    "- Kiểm các chỉ số và trạng thái học viên trên Dashboard.\n- Mở cảnh báo hoặc lối tắt liên quan.\n- Xác định vấn đề thuộc nội dung, lớp, giáo viên hay chất lượng.\n- Đối chiếu bản ghi gốc trước khi xử lý.\n- Bàn giao tiền, VAT và payroll tổng cho đúng role.",
    "Không dùng số tổng hợp để kết luận một hồ sơ cụ thể. Không vào nghiệp vụ doanh thu, hóa đơn thuê bao hoặc payroll tổng; My Payslip chỉ là phiếu lương cá nhân.",
  ],[
    "Academic manages learning content and class quality. Start at Dashboard to inspect learners, teachers, reports, certificates, and learner-status distribution.",
    "The content tree is Program → Course → Lesson; Classes use that content and carry schedules, teachers, and learners. The menu also includes read-only Tuition Plans, Attendance, Reports, Reviews, Certificates, Notifications, and My Payslip.",
    "- Read Dashboard indicators.\n- Open the relevant shortcut.\n- Classify the issue.\n- Verify its source record.\n- Handoff finance, VAT, and master payroll.",
    "Do not infer an individual case from aggregates or enter restricted finance/payroll operations.",
  ],1,[
    ["Học vụ bắt đầu ngày làm việc ở đâu?","Where does Academic start the day?","Dashboard","Dashboard"],
    ["Cây nội dung cơ bản là gì?","What is the basic content tree?","Chương trình → Khóa học → Bài học","Program → Course → Lesson"],
    ["Lớp bổ sung thông tin gì?","What does a Class add?","Lịch, giáo viên và học viên thực tế","Actual schedule, teacher, and learners"],
    ["Số Dashboard có đủ kết luận hồ sơ không?","Can a dashboard number decide a case?","Không, phải mở bản ghi gốc","No, inspect the source record"],
    ["Tuition Plans dùng thế nào?","How are Tuition Plans used?","Tra cứu theo quyền chỉ đọc","Read-only reference"],
    ["Payroll tổng thuộc ai?","Who owns master payroll?","ACCOUNTANT hoặc chủ trung tâm","ACCOUNTANT or the center owner"],
  ]),

  ch("academic-content-management",ui("Chương trình, Khóa học, Bài học và tài liệu","Programs, courses, lessons, and materials"),"/admin/programs",[
    "Chương trình nhóm một lộ trình đào tạo; Khóa học mô tả cấp độ hoặc giai đoạn; Bài học chứa nội dung giáo viên dùng để dạy. Học vụ duy trì cấu trúc rõ ràng để lớp và báo cáo dùng đúng nguồn.",
    "Kiểm tên, mô tả, trạng thái, thứ tự, chương trình cha và tài liệu. Tài liệu phải đúng phiên bản, tên dễ nhận biết và không chứa dữ liệu cá nhân không cần thiết.",
    "- Tạo hoặc chọn đúng Chương trình.\n- Tạo Khóa học trong chương trình.\n- Mở Nội dung bài học và thêm/sắp xếp bài.\n- Gắn tài liệu đã duyệt.\n- Mở lại màn danh sách để xác nhận kết quả.",
    "Không tạo khóa học rời chương trình, không tải tài liệu sai bản quyền hoặc thay nội dung đang dùng mà không kiểm tác động tới lớp hiện hành.",
  ],[
    "Programs group a pathway, Courses represent levels or stages, and Lessons contain teaching content. Academic keeps this structure reliable for classes and reports.",
    "Check names, descriptions, status, order, parent Program, and approved material versions without unnecessary personal data.",
    "- Select the Program.\n- Create its Course.\n- Add and order Lessons.\n- Attach approved materials.\n- Reopen the list and verify.",
    "Never orphan a Course, upload unauthorized material, or replace live content without impact review.",
  ],7,[
    ["Khóa học phải nằm trong đâu?","Where must a Course belong?","Một Chương trình","A Program"],
    ["Bài học phục vụ ai?","Who uses Lessons?","Giáo viên và lớp học","Teachers and classes"],
    ["Tài liệu cần kiểm gì?","What must materials be checked for?","Phiên bản, quyền sử dụng và dữ liệu nhạy cảm","Version, usage rights, and sensitive data"],
    ["Sau khi lưu nên làm gì?","What follows saving?","Mở lại và xác nhận","Reopen and verify"],
    ["Có thay nội dung live tùy ý không?","Can live content be replaced casually?","Không, phải kiểm tác động","No, review impact"],
    ["Thứ tự bài học có quan trọng không?","Does lesson order matter?","Có","Yes"],
  ]),

  ch("academic-classes-schedules",ui("Lớp, Lịch và Tuition Plans chỉ đọc","Classes, schedules, and read-only Tuition Plans"),"/admin/classes",[
    "Lớp là đơn vị vận hành thực tế, còn Lịch tạo từng khung học. ACADEMIC được ghi Lớp/Lịch trong phạm vi; Tuition Plans giúp đối chiếu gói đang áp dụng nhưng không trao quyền thay đổi chính sách giá.",
    "Kiểm chi nhánh, nội dung, ngày học, sĩ số, giáo viên, phòng/địa điểm và xung đột lịch. Ở Tuition Plans chỉ đọc tên gói, số buổi, thời hạn và giá hiện hành.",
    "- Chọn đúng chi nhánh nếu tài khoản toàn chuỗi.\n- Mở lớp với dữ liệu bắt buộc.\n- Chọn giáo viên khả dụng.\n- Tạo lịch và kiểm xung đột.\n- Đối chiếu Tuition Plan rồi kiểm lại lịch.",
    "Không hứa giá, tự sửa pricing hoặc tạo lịch trùng giáo viên/phòng. Thiếu gói phù hợp phải chuyển người có quyền thay vì sửa vòng qua lớp.",
  ],[
    "Classes are operating units and Schedules create teaching slots. ACADEMIC can write Classes and Schedules in scope; Tuition Plans is pricing reference, not pricing authority.",
    "Check branch, content, dates, capacity, teacher, room, and conflicts. Read plan name, sessions, validity, and current price.",
    "- Select the branch.\n- Open the Class.\n- Select an eligible teacher.\n- Create and conflict-check schedules.\n- Reference the plan and verify.",
    "Do not promise or edit prices, or create teacher/room conflicts. Escalate missing plans.",
  ],13,[
    ["Lớp khác Khóa học thế nào?","How does a Class differ from a Course?","Lớp là đơn vị vận hành thực tế","A Class is an operating instance"],
    ["Ai được ghi Lớp/Lịch?","Can Academic write Classes and Schedules?","ACADEMIC trong phạm vi được cấp","ACADEMIC within scope"],
    ["Tuition Plans cấp quyền gì?","What permission does Tuition Plans provide?","Tra cứu chỉ đọc","Read-only reference"],
    ["Trước khi lưu lịch cần kiểm gì?","What precedes saving a schedule?","Xung đột giáo viên và phòng","Teacher and room conflicts"],
    ["Thiếu gói phù hợp xử lý sao?","What if no plan fits?","Chuyển người có quyền pricing","Escalate to pricing authority"],
    ["Tài khoản toàn chuỗi cần làm gì?","What must a chain-level account do?","Chọn đúng chi nhánh","Select the correct branch"],
  ]),

  ch("academic-teacher-pool",ui("Pool giáo viên, ứng tuyển và gán theo chi nhánh","Teacher pool, applications, and branch assignment"),"/admin/teachers",[
    "Teachers là pool giáo viên của tổ chức; Teacher Assignments xác định giáo viên khả dụng tại một chi nhánh. ACADEMIC root có thể quản lý hồ sơ/đơn ứng tuyển và phải chọn zone cụ thể trước khi gán cho chi nhánh.",
    "Đọc hồ sơ, trạng thái ứng tuyển, chuyên môn và tình trạng đã gán. Gán vào zone không tự biến giáo viên thành giáo viên chủ nhiệm; bước đó nằm ở Lớp/Lịch.",
    "- Kiểm hồ sơ hoặc đơn ứng tuyển tại Teachers.\n- Duyệt theo tiêu chí đã thống nhất.\n- Mở Teacher Assignments và chọn chi nhánh.\n- Gán giáo viên vào pool chi nhánh.\n- Quay lại Lớp/Lịch để phân công thực tế.",
    "Không gán khi chưa chọn zone, không nhầm gán chi nhánh với phân công lớp và không gỡ giáo viên trước khi kiểm các lớp/lịch đang phụ trách.",
  ],[
    "Teachers is the organization pool; Teacher Assignments controls branch availability. Root ACADEMIC can manage profiles/applications and selects a zone before assigning.",
    "Read profile, application status, expertise, and assignment. Branch assignment does not make someone a class teacher; that happens in Class/Schedule.",
    "- Review profile/application.\n- Approve by policy.\n- Select branch in Teacher Assignments.\n- Assign to the branch pool.\n- Assign actual Class/Schedule duties.",
    "Never assign without a zone, confuse branch and class assignment, or unassign before checking active duties.",
  ],19,[
    ["Teachers chứa gì?","What does Teachers contain?","Pool và hồ sơ giáo viên","Teacher pool and profiles"],
    ["Teacher Assignments làm gì?","What does Teacher Assignments do?","Gán giáo viên theo chi nhánh","Assign teachers to a branch"],
    ["ACADEMIC toàn chuỗi phải chọn gì?","What must chain-level Academic select?","Chi nhánh/zone cụ thể","A specific branch/zone"],
    ["Gán zone có tự gán lớp không?","Does zone assignment assign a Class?","Không","No"],
    ["Giáo viên chủ nhiệm chọn ở đâu?","Where is a class teacher selected?","Lớp hoặc Lịch","Class or Schedule"],
    ["Trước khi gỡ giáo viên cần kiểm gì?","What precedes unassignment?","Lớp và lịch đang phụ trách","Active classes and schedules"],
  ],330),

  ch("academic-students-import",ui("Học viên, trạng thái học tập và import Excel","Learners, academic status, and Excel import"),"/admin/students",[
    "Học vụ theo dõi hồ sơ và trạng thái học tập để lớp, điểm danh, báo cáo và chứng chỉ dùng đúng người. Import giúp tạo dữ liệu hàng loạt nhưng phải preview và sửa lỗi trước khi commit.",
    "Kiểm mã học viên, người giám hộ, lớp, trạng thái đang học/bảo lưu/đã nghỉ/tốt nghiệp và dữ liệu trùng. Import cây nội dung và import lớp dùng template riêng; email giáo viên phải khớp hồ sơ có sẵn.",
    "- Tìm hồ sơ trùng trước khi tạo/sửa.\n- Cập nhật trạng thái có lý do.\n- Tải đúng file mẫu.\n- Chạy preview/dry-run và đọc từng lỗi.\n- Chỉ commit khi dữ liệu hợp lệ rồi kiểm mẫu sau import.",
    "Không đổi trạng thái để làm đẹp dashboard, không bỏ qua hàng lỗi và không import file tự chế sai cột. Dữ liệu sai phải sửa ở nguồn rồi chạy lại.",
  ],[
    "Academic maintains learner records and academic status so classes, attendance, reports, and certificates reference the correct person. Bulk import requires preview before commit.",
    "Check learner ID, guardian, class, studying/reserved/leaved/graduated status, and duplicates. Academic-tree and Class imports use separate templates; teacher email must match a profile.",
    "- Search duplicates.\n- Update status with reason.\n- Download the correct template.\n- Preview and resolve errors.\n- Commit valid data and sample-check results.",
    "Do not manipulate status metrics, ignore rejected rows, or use ad-hoc columns.",
  ],25,[
    ["Trước khi tạo học viên cần làm gì?","What precedes learner creation?","Tìm hồ sơ trùng","Search for duplicates"],
    ["Trạng thái học tập cần gì?","What should support an academic status change?","Lý do và dữ liệu đúng","A reason and correct data"],
    ["Import trước commit cần bước nào?","What precedes import commit?","Preview/dry-run","Run a preview/dry-run"],
    ["File cây nội dung và lớp có dùng chung không?","Do content-tree and Class imports share a template?","Không","No"],
    ["Email giáo viên import phải thế nào?","What must an imported teacher email do?","Khớp hồ sơ giáo viên","Match a teacher profile"],
    ["Sau import nên làm gì?","What follows import?","Kiểm mẫu dữ liệu đã ghi","Sample-check committed data"],
  ]),

  ch("academic-attendance-quality",ui("Giám sát điểm danh và xuất báo cáo","Attendance monitoring and export"),"/admin/attendance",[
    "Attendance là màn giám sát chất lượng, không phải nơi sửa tùy ý dữ liệu điểm danh gốc. Bốn tab Tổng quan, Học viên, Lớp và Giáo viên giúp tìm tỷ lệ bất thường hoặc buổi thiếu check-in.",
    "Chọn đúng kỳ và phạm vi trước khi đọc số liệu. Đối chiếu buổi học, lớp, giáo viên và học viên; Excel/PDF phục vụ kiểm tra và bàn giao nhưng vẫn là dữ liệu cần bảo mật.",
    "- Chọn thời gian và chi nhánh.\n- Đọc Tổng quan rồi lọc Học viên/Lớp/Giáo viên.\n- Mở trường hợp thiếu check-in hoặc tỷ lệ bất thường.\n- Đối chiếu lịch/buổi học gốc.\n- Xuất Excel/PDF khi cần và lưu an toàn.",
    "Không sửa số liệu để khớp kỳ vọng, không kết luận giáo viên vắng chỉ từ một ô tổng hợp và không gửi file điểm danh vào nhóm công khai.",
  ],[
    "Attendance is a quality-monitoring screen, not an arbitrary editor. Summary, Learners, Classes, and Teachers expose abnormal rates and missing check-ins.",
    "Select period and scope, then reconcile session, Class, teacher, and learner. Excel/PDF exports remain sensitive data.",
    "- Select period and branch.\n- Read Summary and detailed tabs.\n- Open anomalies.\n- Verify the source session.\n- Export and store securely when needed.",
    "Do not alter figures to fit expectations, decide absence from an aggregate, or share exports publicly.",
  ],31,[
    ["Attendance có mấy nhóm chính?","How many main Attendance tabs exist?","Bốn","Four"],
    ["Các nhóm là gì?","What are the tabs?","Tổng quan, Học viên, Lớp, Giáo viên","Summary, Learners, Classes, Teachers"],
    ["Thiếu check-in cần kiểm gì?","What must a missing check-in be checked against?","Buổi học và lịch gốc","The source session and schedule"],
    ["Có sửa số để khớp kỳ vọng không?","Should figures be changed to fit expectations?","Không","No"],
    ["Có thể xuất định dạng nào?","Which exports are available?","Excel và PDF","Excel and PDF"],
    ["File export cần xử lý sao?","How are exports handled?","Lưu và chia sẻ an toàn","Store and share securely"],
  ]),

  ch("academic-reports-approval",ui("Biểu mẫu, báo cáo và quy trình duyệt","Templates, reports, and approval workflow"),"/admin/reports",[
    "Reports có hai tab: Biểu mẫu và Báo cáo. Mẫu đi từ DRAFT sang PUBLISHED; chỉ mẫu PUBLISHED dùng để tạo báo cáo. Báo cáo đi từ PENDING sang APPROVED sau khi Học vụ kiểm nội dung cho phụ huynh.",
    "Mẫu có nhóm/tiêu chí, kỳ, cấp độ và nhận diện PDF. Báo cáo có học viên, lớp, chương trình, giáo viên, ngày, nội dung và trạng thái; dashboard còn cho biết hàng chờ và dấu hiệu AI draft.",
    "- Tạo mẫu ở DRAFT và cấu hình tiêu chí.\n- Xem PDF rồi PUBLISH.\n- Mở báo cáo PENDING và kiểm chi tiết/PDF.\n- APPROVE khi nội dung chính xác.\n- Thu hồi về PENDING nếu phát hiện sai và sửa nguồn.",
    "Không phát hành mẫu chưa kiểm, không duyệt hàng loạt khi chưa đọc và không coi AI draft là kết luận chuyên môn. APPROVED có thể thu hồi nhưng cần lý do rõ ràng.",
  ],[
    "Reports has Templates and Reports. Templates move DRAFT → PUBLISHED; only PUBLISHED templates create reports. Reports move PENDING → APPROVED after Academic review for parents.",
    "Templates contain groups, criteria, period, level, and PDF branding. Reports contain learner, Class, Program, teacher, date, content, status, and AI-draft indicators.",
    "- Draft the template.\n- Preview PDF and publish.\n- Review a PENDING report and PDF.\n- Approve accurate content.\n- Return incorrect content to PENDING and correct it.",
    "Do not publish unchecked templates, bulk-approve unread reports, or treat an AI draft as expert judgment.",
  ],37,[
    ["Mẫu mới nên bắt đầu ở đâu?","Which status should a new template use?","DRAFT","DRAFT"],
    ["Mẫu nào dùng tạo báo cáo?","Which templates create reports?","PUBLISHED","PUBLISHED"],
    ["Báo cáo chờ duyệt có trạng thái gì?","Which status awaits review?","PENDING","PENDING"],
    ["Báo cáo cho phụ huynh sau duyệt là gì?","Which status follows approval?","APPROVED","APPROVED"],
    ["Phát hiện sai sau duyệt làm gì?","What happens when an approved report is wrong?","Thu hồi về PENDING và sửa nguồn","Return to PENDING and correct the source"],
    ["AI draft có thay người duyệt không?","Does an AI draft replace the reviewer?","Không","No"],
  ],330),

  ch("academic-reviews-certificates-notifications",ui("Đánh giá, chứng chỉ và thông báo","Reviews, certificates, and notifications"),"/admin/reviews",[
    "Reviews dùng đọc phản hồi theo Teacher, Class và Session. Certificates có mẫu DRAFT/PUBLISHED và danh sách chứng chỉ đã cấp. Notifications gửi đúng audience phụ huynh, giáo viên hoặc nhân viên.",
    "Review hiển thị sao, đối tượng, người gửi, nhận xét và ngày. Chứng chỉ sinh từ mẫu PUBLISHED hoặc upload theo luồng cho phép, cần đúng học viên/khóa/ngày. Thông báo phụ huynh/giáo viên có thể theo lớp; audience nhân viên không theo lớp.",
    "- Lọc Reviews và xác minh phản hồi nhạy cảm.\n- Tạo mẫu chứng chỉ DRAFT, xem thử rồi PUBLISH.\n- Chọn đúng lớp/học viên để cấp và kiểm bản đã cấp.\n- Chọn audience/lớp cho thông báo.\n- Xem trước nội dung rồi mới gửi.",
    "Không bịa quyền xóa/duyệt Reviews, không dùng mẫu chứng chỉ DRAFT, không cấp trùng và không broadcast dữ liệu của một học viên. File chứng chỉ phải được bảo mật.",
  ],[
    "Reviews reads feedback by Teacher, Class, and Session. Certificates uses DRAFT/PUBLISHED templates and issued records. Notifications targets parents, teachers, or staff.",
    "Review shows stars, target, author, comment, and date. Certificates require the correct learner/course/date and a PUBLISHED template for generation. Parent/teacher messages may target a Class; staff messages do not.",
    "- Filter and verify Reviews.\n- Draft, preview, and publish a certificate template.\n- Issue to the correct learner and verify.\n- Select notification audience/Class.\n- Preview before sending.",
    "Do not invent Review moderation, use DRAFT templates, duplicate certificates, or broadcast individual learner data.",
  ],43,[
    ["Reviews lọc theo gì?","How can Reviews be filtered?","Teacher, Class và Session","Teacher, Class, and Session"],
    ["ACADEMIC có nút moderation Review không?","Does Academic have Review moderation actions?","Không có trong màn hiện tại","Not in the current screen"],
    ["Mẫu nào dùng sinh chứng chỉ?","Which template generates a certificate?","PUBLISHED","PUBLISHED"],
    ["Trước khi cấp cần kiểm gì?","What precedes certificate issue?","Học viên, khóa học và ngày cấp","Learner, course, and award date"],
    ["Notification có audience nào?","Which notification audiences exist?","Phụ huynh, giáo viên, nhân viên","Parents, teachers, and staff"],
    ["Có broadcast dữ liệu cá nhân không?","Should personal learner data be broadcast?","Không","No"],
  ],330),

  ch("academic-handoff-payslip",ui("Bàn giao, My Payslip và bảo mật","Handoff, My Payslip, and privacy"),"/admin/my-payslip",[
    "Học vụ kết thúc một vấn đề bằng bản ghi có mã, phạm vi, trạng thái và việc tiếp theo. My Payslip cho ACADEMIC xem/tải phiếu của chính mình; nó không mở Payroll tổng hay phiếu của đồng nghiệp.",
    "Đọc đúng kỳ, khoản cộng/trừ, gross/net và trạng thái. APPROVED nghĩa số liệu đã duyệt; PAID mới xác nhận đã trả. Dữ liệu học viên, báo cáo, điểm danh, chứng chỉ và phiếu lương đều cần bảo mật.",
    "- Ghi mã bản ghi, chi nhánh, trạng thái và lỗi.\n- Chuyển tiền/VAT cho Accounting, thu quầy cho Reception, lead cho SALES.\n- Theo dõi kết quả ngay trên bản ghi.\n- Mở My Payslip để xem kỳ cá nhân.\n- Xóa PDF và đăng xuất trên máy dùng chung.",
    "Không gửi file nhạy cảm vào nhóm rộng, không dùng chung tài khoản và không bàn giao bằng câu mơ hồ. Không tìm đường vòng để xem Payroll hoặc phiếu người khác.",
  ],[
    "Academic closes an issue with record ID, scope, status, and next action. My Payslip exposes only the signed-in employee's payslip, not master Payroll or colleagues' data.",
    "Read period, additions/deductions, gross/net, and status. APPROVED is reviewed; PAID confirms payment. Learner, report, attendance, certificate, and payroll data is sensitive.",
    "- Record ID, branch, status, and issue.\n- Route finance/VAT, desk collection, and leads correctly.\n- Track the source record.\n- View personal My Payslip.\n- Delete PDFs and sign out on shared devices.",
    "Do not share sensitive files broadly, share accounts, use vague handoffs, or bypass Payroll restrictions.",
  ],49,[
    ["Bàn giao cần ghi gì?","What should a handoff record?","Mã, phạm vi, trạng thái và việc tiếp theo","ID, scope, status, and next action"],
    ["Tiền và VAT chuyển ai?","Who receives finance and VAT issues?","ACCOUNTANT hoặc chủ trung tâm","ACCOUNTANT or the center owner"],
    ["ACADEMIC xem phiếu ở đâu?","Where does Academic view a payslip?","/admin/my-payslip","Admin Web My Payslip"],
    ["APPROVED có nghĩa đã trả chưa?","Does APPROVED mean paid?","Chưa, PAID mới xác nhận","No, PAID confirms payment"],
    ["Có xem phiếu đồng nghiệp không?","Can Academic view a colleague's payslip?","Không","No"],
    ["Máy dùng chung cần làm gì?","What is required on a shared device?","Xóa PDF và đăng xuất","Delete the PDF and sign out"],
  ]),
];

export function currentAcademicCourse(course) {
  return { ...course, title:ui("Học vụ vận hành chương trình và chất lượng đào tạo","Academic program and learning-quality operations"), summary:ui("Từ nội dung, lớp và giáo viên đến điểm danh, báo cáo, chứng chỉ và bàn giao.","From content, classes, and teachers to attendance, reports, certificates, and handoff."), description:ui("Khóa ACADEMIC hiện hành về dashboard, cây nội dung, vận hành lớp, phân công giáo viên theo chi nhánh, giám sát chất lượng và phiếu lương cá nhân.","Current ACADEMIC training for dashboard, content tree, class operations, branch teacher assignment, quality control, and personal payslips."), chapters };
}
