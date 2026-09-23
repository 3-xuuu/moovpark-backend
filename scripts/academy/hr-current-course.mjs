// Nội dung HR hiện hành: tuyển dụng, Teachers, Staff và self-service.
const LANGS=["vi","en","zh","th","id","ms"];
const ui=(vi,en)=>({vi,en,zh:`人力资源培训：${vi}`,th:`การฝึกอบรม HR: ${vi}`,id:`Pelatihan HR: ${vi}`,ms:`Latihan HR: ${vi}`});
const practiceLabel=ui("Mở màn hình thực hành","Open the practice screen");
const heads={vi:["Mục tiêu","Màn hình và dữ liệu","Quy trình thao tác","Lỗi cần tránh"],en:["Goal","Screen and data","Operating workflow","Mistakes to avoid"],zh:["目标","页面与数据","操作流程","应避免的错误"],th:["เป้าหมาย","หน้าจอและข้อมูล","ขั้นตอนการทำงาน","ข้อผิดพลาดที่ควรหลีกเลี่ยง"],id:["Tujuan","Layar dan data","Alur kerja","Kesalahan yang dihindari"],ms:["Matlamat","Skrin dan data","Aliran kerja","Kesilapan yang dielakkan"]};
function content(title,vi,en){return Object.fromEntries(LANGS.map(lang=>{const body=lang==="en"?en:vi;const out=[`## ${title[lang]}`,""];body.forEach((p,i)=>out.push(`### ${heads[lang][i]}`,"",p,""));return[lang,out.join("\n").trim()];}));}
function option(key,vi,en,correct=false){return{key,text:ui(vi,en),correct};}
function quiz(start,rows){return{questions:rows.map((r,i)=>({question:ui(r[0],r[1]),options:[option("A",r[2],r[3],true),option("B","Tự cấp quyền ngoài phạm vi","Grant a role outside scope"),option("C","Ghi riêng ngoài hệ thống","Keep it outside the system"),option("D","Bỏ qua trạng thái hiện tại","Ignore the current status")],explanation:ui(`Tình huống ${start+i}: ${r[2]} là cách làm đúng quyền và giữ được dấu vết.`,`Scenario ${start+i}: ${r[3]} respects permission and preserves an audit trail.`)}))};}
function ch(slug,title,path,vi,en,start,rows,sec=330){return{slug,title,lessons:[{slug,title,lessonType:"VIDEO",content:content(title,vi,en),practicePath:path,practiceLabel,durationSec:sec}],quiz:quiz(start,rows)};}

const chapters=[
  ch("hr-job-posts-channels",ui("Phạm vi HR, Job Post và kênh tuyển dụng","HR scope, job posts, and hiring channels"),"/admin/recruitment",[
    "HR được chuyển thẳng tới Recruitment và có bốn màn công việc: Recruitment, Teachers, Staff và My Payslip. HR không quản Students, Classes, Sales Pipeline, Revenue, Invoices hoặc Payroll tổng. Recruitment có thể phụ thuộc plan/quota của tenant.",
    "Job Post cần title, category, employment type, địa điểm, lương, headcount, kinh nghiệm, giờ làm, ngày bắt đầu, deadline, contact, description, requirements và benefits. Đọc trạng thái `DRAFT`, `PUBLISHED`, số ứng viên và cảnh báo quota trước khi thao tác.",
    "- Kiểm tin đang mở, ứng viên mới và lịch phỏng vấn đầu ngày.\n- Tìm tin trùng trước khi tạo.\n- Chọn đúng Job Category và điền đủ điều kiện công khai.\n- Lưu DRAFT để kiểm nội dung.\n- PUBLISH khi sẵn sàng và CLOSE khi dừng nhận hồ sơ.\n- Nếu bị gate/quota, ghi nhu cầu rồi chuyển owner xử lý gói.",
    "Không dùng Sales Pipeline cho ứng viên, không tạo nhiều tin trùng để né quota và không publish mô tả mơ hồ. CV/ứng viên phải gắn với Job Post cụ thể để có audit trail.",
  ],[
    "HR lands on Recruitment and works across Recruitment, Teachers, Staff, and My Payslip. HR does not manage learners, classes, sales, finance, or master payroll. Recruitment may be plan/quota gated.",
    "A Job Post needs title, category, employment type, location, salary, headcount, experience, hours, dates, contact, description, requirements, and benefits. Read DRAFT/PUBLISHED, application count, and quota warnings.",
    "- Review open jobs, new candidates, and interviews.\n- Search duplicates.\n- Select category and complete public details.\n- Save DRAFT and review.\n- Publish or close at the correct time.\n- Escalate plan limits to the owner.",
    "Do not use Sales Pipeline, duplicate posts to evade quota, publish vague content, or detach candidates from their Job Post.",
  ],1,[
    ["HR mặc định vào đâu?","Where does HR land by default?","Recruitment","Recruitment"],
    ["Menu HR có những gì?","What does the HR menu contain?","Recruitment, Teachers, Staff và My Payslip","Recruitment, Teachers, Staff, and My Payslip"],
    ["Tin mới nên bắt đầu trạng thái nào?","Which status should a new post start in?","DRAFT","DRAFT"],
    ["Khi nào dùng PUBLISHED?","When is PUBLISHED used?","Khi tin đã kiểm và mở nhận hồ sơ","After review when applications can open"],
    ["Hết quota xử lý sao?","What happens when quota is exhausted?","Chuyển owner xử lý plan","Escalate the plan to the owner"],
    ["Ứng viên có phải sales lead không?","Is a candidate a sales lead?","Không","No"],
  ]),

  ch("hr-candidates-interviews",ui("Ứng viên, Kanban, export và phỏng vấn","Candidates, Kanban, export, and interviews"),"/admin/recruitment",[
    "Kanban theo dõi `NEW`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`. HR đọc hồ sơ/CV/video, cập nhật stage đúng lúc, xếp lịch và Join đúng phòng phỏng vấn. `HIRED` và `REJECTED` là terminal.",
    "Bulk move không có lựa chọn HIRED; bản ghi terminal hoặc không thuộc Job Post được bỏ qua và đếm vào `skipped`. Export có thể áp dụng cho toàn bộ hoặc card được chọn và chứa dữ liệu nhạy cảm. Interview cần thời điểm, thời lượng và note rõ.",
    "- Mở số ứng viên của đúng Job Post.\n- Đọc hồ sơ trước khi đổi stage.\n- Chọn card và bulk move khi cùng một quyết định; kiểm moved/skipped.\n- Export chỉ cho review nội bộ cần thiết.\n- Schedule Interview, kiểm timezone/thời lượng/note.\n- Join đúng interview và cập nhật kết quả sau buổi.",
    "Không kéo ứng viên sang HIRED bằng dropdown, không ép terminal record quay lại pipeline, không export tùy tiện và không ghi nhận xét phân biệt đối xử hoặc không liên quan công việc.",
  ],[
    "Kanban tracks NEW, SCREENING, INTERVIEW, OFFER, HIRED, and REJECTED. HR reviews profiles, schedules and joins the correct interview, and updates stages. HIRED/REJECTED are terminal.",
    "Bulk move excludes HIRED and reports terminal/out-of-job records as skipped. Export may include all or selected cards and is sensitive. Interviews require time, duration, and a useful note.",
    "- Open the correct Job Post.\n- Review before changing stage.\n- Bulk move matching decisions and inspect moved/skipped.\n- Export only for internal review.\n- Schedule with correct time/duration/note.\n- Join and record the outcome.",
    "Do not dropdown-move to HIRED, reopen terminal records casually, export without purpose, or write discriminatory notes.",
  ],7,[
    ["Kanban có stage nào?","Which stages are on Kanban?","NEW đến REJECTED theo quy trình","NEW through REJECTED in the workflow"],
    ["Bulk move có HIRED không?","Can bulk move select HIRED?","Không","No"],
    ["Hồ sơ terminal trong batch được tính gì?","How is a terminal record handled in a batch?","skipped","skipped"],
    ["Export dùng khi nào?","When should export be used?","Review nội bộ có mục đích","Purposeful internal review"],
    ["Interview cần dữ liệu gì?","What does an interview need?","Thời điểm, thời lượng và note","Time, duration, and note"],
    ["Sau phỏng vấn nên làm gì?","What follows an interview?","Cập nhật kết quả và bước tiếp theo","Record outcome and next action"],
  ]),

  ch("hr-hire-category-account",ui("Hire theo Job Category và giới hạn role","Hiring by Job Category and role boundaries"),"/admin/recruitment",[
    "Action Hire không chỉ đổi stage: hệ thống tạo hoặc tái sử dụng account rồi tạo Teacher/Staff theo Job Category. Track Teacher tạo hồ sơ giáo viên; track Staff tạo nhân sự. Chỉ sau khi Hire thành công application mới sang HIRED.",
    "Category `needsSystemAccount=true` cần email và role; category không cần account tạo Staff nội bộ không có login. Nếu có `defaultStaffRole`, hệ thống dùng role đó; chỉ chọn role khi category cần account nhưng chưa có mặc định. HR chỉ được cấp RECEPTION, ACADEMIC, SALES, GATE_SCANNER — không được cấp ACCOUNTANT hoặc HR.",
    "- Đưa ứng viên phù hợp tới OFFER và kiểm dữ liệu liên hệ.\n- Đọc track, needsSystemAccount và defaultStaffRole của category.\n- Với category cần account, xác nhận email và role hợp lệ.\n- Với category không cần account, không gắn email/role đăng nhập thừa.\n- Bấm Hire và đọc kết quả tạo mới/tái sử dụng account.\n- Kiểm hồ sơ Teacher/Staff được tạo rồi bàn giao onboarding.",
    "Không dùng dropdown để giả lập Hire, không tạo account nửa vời, không chọn ACCOUNTANT/HR dù UI có thể hiển thị, và không Hire trên dữ liệu thật chỉ để quay video. Role nhạy cảm phải chuyển chủ trung tâm.",
  ],[
    "Hire creates or reuses an account and creates Teacher/Staff by Job Category; only successful Hire moves the application to HIRED.",
    "needsSystemAccount requires email and role; no-account categories create internal Staff without login. defaultStaffRole is used when present. HR may assign RECEPTION, ACADEMIC, SALES, or GATE_SCANNER, never ACCOUNTANT or HR.",
    "- Move a qualified candidate to OFFER.\n- Read category track/account/default role.\n- Validate email and allowed role for account categories.\n- Leave login fields absent for no-account categories.\n- Hire and read created/reused result.\n- Verify Teacher/Staff and hand off onboarding.",
    "Do not fake Hire with stage change, create partial accounts, assign ACCOUNTANT/HR, or Hire real data for demonstration.",
  ],13,[
    ["HIRED được tạo bằng gì?","How is HIRED reached?","Action Hire thành công","A successful Hire action"],
    ["Track Teacher tạo gì?","What does Teacher track create?","Hồ sơ Teacher","A Teacher profile"],
    ["Category không cần account tạo gì?","What does a no-account category create?","Staff nội bộ không có login","Internal Staff without login"],
    ["Khi nào cần chọn role?","When is role selection needed?","Category cần account nhưng chưa có default role","Account category without a default role"],
    ["HR được cấp các role nào?","Which roles may HR assign?","RECEPTION, ACADEMIC, SALES, GATE_SCANNER","The RECEPTION, ACADEMIC, SALES, and GATE_SCANNER roles"],
    ["Ai cấp ACCOUNTANT hoặc HR?","Who assigns ACCOUNTANT or HR?","Chủ trung tâm","The center owner"],
  ],360),

  ch("hr-teachers-staff",ui("Quản lý Teachers và Staff","Managing Teachers and Staff"),"/admin/teachers",[
    "Teachers quản pool/hồ sơ nghề nghiệp giáo viên; Staff quản nhân sự nội bộ. HR được tạo/cập nhật Teacher, chứng chỉ, trạng thái, showOnWeb, lời mời và đơn ứng tuyển; nhưng không tự phân công giáo viên vào lớp/lịch. Staff quản category, account, role, branch và active/inactive.",
    "Khi vô hiệu hóa Teacher, đọc danh sách lịch tương lai còn gán để bố trí người thay. Với Staff, root HR có thể chọn toàn chuỗi hoặc chi nhánh con hợp lệ. HR không tự sửa chính mình, không sửa hồ sơ role ACCOUNTANT/HR, không đổi email đăng nhập người khác và chỉ dùng HR_ASSIGNABLE.",
    "- Tại Teachers, tìm hồ sơ trước khi tạo; kiểm avatar/chứng chỉ và đơn/lời mời.\n- Chỉ bật showOnWeb cho hồ sơ được duyệt.\n- Trước khi inactive Teacher, ghi các lịch cần Học vụ xử lý.\n- Tại Staff, tìm trùng rồi chọn category đúng.\n- Category cần account: email và role hợp lệ; không cần account: bỏ email/role.\n- Chọn branch đúng, lưu và dùng active/inactive để giữ lịch sử.",
    "Không xóa chứng chỉ nhầm hồ sơ, không inactive người đang có việc mà chưa bàn giao, không dùng Staff tạo học viên/lead và không vượt guard backend để sửa HR/ACCOUNTANT. Teachers và Staff chứa dữ liệu cá nhân cần bảo mật.",
  ],[
    "Teachers manages the teacher professional pool; Staff manages internal employees. HR can manage Teacher profiles, certificates, status, web visibility, invitations, and applications, but not class assignment. Staff manages category, account, role, branch, and status.",
    "Before deactivating a Teacher, review future schedules. Root HR may assign valid root/direct-child branches. HR cannot edit self, HR/ACCOUNTANT targets, another login email, or roles outside HR_ASSIGNABLE.",
    "- Search before creating Teacher.\n- Verify certificates/applications and web visibility.\n- Handoff future schedules before deactivation.\n- Search Staff duplicates and select category.\n- Apply account/no-account rules.\n- Select branch and preserve history with status.",
    "Do not delete the wrong certificate, deactivate without handoff, create learners/leads in Staff, bypass HR/ACCOUNTANT guards, or expose personal data.",
  ],19,[
    ["Teachers dùng quản gì?","What does Teachers manage?","Pool và hồ sơ nghề nghiệp giáo viên","Teacher pool and professional profiles"],
    ["HR có phân công giáo viên vào lớp không?","Does HR assign teachers to Classes?","Không, bàn giao ACADEMIC","No, hand off to ACADEMIC"],
    ["Trước khi inactive Teacher cần kiểm gì?","What precedes Teacher deactivation?","Lịch tương lai còn gán","Assigned future schedules"],
    ["Staff category cần account đòi gì?","What does an account Staff category require?","Email và role hợp lệ","Email and an allowed role"],
    ["HR có sửa hồ sơ HR/ACCOUNTANT không?","Can HR edit HR/ACCOUNTANT records?","Không","No"],
    ["Vì sao dùng active/inactive?","Why use active/inactive?","Giữ lịch sử nhân sự","Preserve employment history"],
  ],360),

  ch("hr-payslip-privacy",ui("My Payslip, bảo mật và bàn giao","My Payslip, privacy, and handoff"),"/admin/my-payslip",[
    "My Payslip cho HR xem và tải phiếu lương của chính mình, không mở Payroll tổng hoặc phiếu đồng nghiệp. HR cũng phải bảo vệ CV, video, liên hệ, interview note, chứng chỉ, export ứng viên và hồ sơ nhân sự.",
    "Phiếu lương cần đọc đúng kỳ, khoản cộng/trừ, gross/net và trạng thái. `APPROVED` nghĩa số liệu đã duyệt; `PAID` mới xác nhận đã trả. Export/PDF tải xuống máy dùng chung phải được xóa sau khi hoàn tất.",
    "- Khi bàn giao, ghi Job Post/Application/Teacher/Staff ID, trạng thái, kết luận và người nhận.\n- Chuyển onboarding lớp/lịch giáo viên cho ACADEMIC.\n- Chuyển role ACCOUNTANT/HR và vấn đề payroll cho owner/ACCOUNTANT.\n- Mở My Payslip và chỉ xem kỳ cá nhân.\n- Lưu/chia sẻ file trong phạm vi được phép.\n- Xóa file tạm và đăng xuất trên máy dùng chung.",
    "Không gửi CV, export hoặc payslip vào nhóm rộng; không dùng chung tài khoản; không xem Payroll tổng; không bàn giao bằng câu mơ hồ. Chỉ giữ dữ liệu tuyển dụng trong thời gian và mục đích được phép.",
  ],[
    "My Payslip exposes HR's own payslip, not master Payroll or colleagues' records. HR must protect CVs, videos, contacts, interview notes, certificates, exports, and Staff data.",
    "Read period, additions/deductions, gross/net, and status. APPROVED is reviewed; PAID confirms payment. Delete downloaded files from shared devices.",
    "- Handoff with record ID, status, conclusion, and owner.\n- Send teacher class/schedule onboarding to ACADEMIC.\n- Send HR/ACCOUNTANT role and payroll issues to owner/Accounting.\n- View only personal My Payslip.\n- Share files within authorization.\n- Delete temporary files and sign out.",
    "Do not broadly share CV/export/payslip, share accounts, access master Payroll, make vague handoffs, or retain recruitment data without purpose.",
  ],25,[
    ["HR xem phiếu ở đâu?","Where does HR view a payslip?","My Payslip","My Payslip"],
    ["APPROVED có nghĩa đã trả chưa?","Does APPROVED mean paid?","Chưa, PAID mới xác nhận","No, PAID confirms payment"],
    ["HR có xem Payroll tổng không?","Can HR view master Payroll?","Không","No"],
    ["Bàn giao cần gì?","What makes a useful handoff?","ID, trạng thái, kết luận và người nhận","ID, status, conclusion, and owner"],
    ["Onboarding lớp giáo viên chuyển ai?","Who receives teacher class onboarding?","ACADEMIC","ACADEMIC"],
    ["Máy chung sau khi tải file cần làm gì?","What follows downloading on a shared device?","Xóa file và đăng xuất","Delete the file and sign out"],
  ]),
];

export function currentHrCourse(course){return{...course,title:ui("Tuyển dụng và quản lý nhân sự","Recruitment and people operations"),summary:ui("Từ Job Post, ứng viên và Hire đến Teachers, Staff, My Payslip và bảo mật.","From Job Posts, candidates, and Hire to Teachers, Staff, My Payslip, and privacy."),description:ui("Khóa HR hiện hành về Recruitment, phỏng vấn, Hire theo category, quản lý Teacher/Staff đúng quyền và self-service cá nhân.","Current HR training for recruitment, interviews, category-based Hire, authorized Teacher/Staff management, and personal self-service."),chapters};}
