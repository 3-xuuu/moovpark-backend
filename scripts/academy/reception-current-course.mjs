// Nội dung RECEPTION hiện hành: quầy, thu tiền, MoovPass và nguồn website có điều kiện.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const ui = (vi, en) => ({ vi, en, zh: `前台培训：${vi}`, th: `บทเรียนต้อนรับ: ${vi}`, id: `Pelatihan resepsionis: ${vi}`, ms: `Latihan penyambut tetamu: ${vi}` });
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
function ch(slug,title,path,vi,en,start,rows,sec=240) { return { slug,title,lessons:[{slug,title,lessonType:"VIDEO",content:content(title,vi,en),practicePath:path,practiceLabel,durationSec:sec}],quiz:quiz(start,rows) }; }

const chapters = [
  ch("reception-daily-dashboard",ui("Dashboard và nhịp đầu ca","Dashboard and opening routine"),"/admin",[
    "Dashboard giúp lễ tân nhìn nhanh Guest Orders, Event Registrations, đăng ký học viên và hoạt động MoovPass. Menu thực tế còn có Students, Classes, Schedules, Tuition Plans, Receivables, Transactions và My Payslip; Inbox/MoovPass chỉ hiện khi tenant có entitlement phù hợp.",
    "Thẻ cảnh báo dẫn tới bản ghi pending; số liệu đã hoàn tất chỉ để tham khảo. Đầu ca cần ưu tiên việc ảnh hưởng khách đang chờ tại quầy, proof chờ đối chiếu, đăng ký chưa hoàn tất và yêu cầu MoovPass/top-up chưa xử lý.",
    "- Kiểm các thẻ pending trên Dashboard.\n- Mở Receivables để xem DUE/OVERDUE và dấu proof/intent.\n- Mở Transactions để xem hàng chờ chuyển khoản tay.\n- Kiểm Registrations rồi MoovPass.\n- Ghi lại việc cần học vụ, kế toán hoặc SALES hỗ trợ.",
    "Không dựa vào một con số dashboard để xác nhận tiền hay duyệt đơn. Nếu menu Inbox hoặc MoovPass không xuất hiện, kiểm entitlement của tenant trước khi báo lỗi phân quyền.",
  ],[
    "Reception Dashboard summarizes Guest Orders, Event Registrations, student registrations, and MoovPass activity. The menu also includes Students, Classes, Schedules, Tuition Plans, Receivables, Transactions, and My Payslip; Inbox and MoovPass depend on tenant entitlement.",
    "Urgent cards lead to pending records. Start with guests waiting at the desk, evidence awaiting reconciliation, incomplete registrations, and pending MoovPass top-ups.",
    "- Check pending cards.\n- Review DUE/OVERDUE receivables.\n- Review manual transfers.\n- Check registrations and MoovPass.\n- Record handoffs to Academic, Accounting, or SALES.",
    "Never confirm money or approve a request from a dashboard number alone. Check tenant entitlement when Inbox or MoovPass is absent.",
  ],1,[
    ["Đầu ca nên mở màn nào trước?","Which screen starts the shift?","Dashboard","Dashboard"],
    ["Khoản quá hạn xem ở đâu?","Where are overdue charges viewed?","Receivables","Receivables"],
    ["Proof chờ duyệt xem ở đâu?","Where is pending evidence reviewed?","Transactions","The Transactions screen"],
    ["Dashboard có đủ để xác nhận tiền không?","Is Dashboard enough to confirm payment?","Không, phải mở bản ghi và đối chiếu","No, open and reconcile the record"],
    ["Thiếu menu MoovPass nên kiểm gì?","What should be checked when MoovPass is absent?","Entitlement của tenant","Tenant entitlement"],
    ["Việc ngoài phạm vi cần làm gì?","What happens to out-of-scope work?","Bàn giao kèm dữ liệu cụ thể","Handoff with precise data"],
  ]),

  ch("reception-student-lookup",ui("Hồ sơ, lớp, lịch và gói học phí","Students, classes, schedules, and tuition plans"),"/admin/students",[
    "Lễ tân cập nhật thông tin hành chính của học viên/phụ huynh và tra cứu lớp, lịch để hỗ trợ tại quầy. Tuition Plans là nguồn giá và số buổi dùng khi xử lý đăng ký; RECEPTION chỉ đọc, không cấu hình pricing hoặc cấu trúc học thuật.",
    "Đối chiếu tên, liên hệ, người giám hộ, lớp đang học, lịch, trạng thái lớp và gói hiện hành. Tìm hồ sơ trùng trước khi tạo mới. Khi thông tin học thuật hoặc gói không phù hợp, ghi câu hỏi cho học vụ/quản lý.",
    "- Tìm theo tên, số điện thoại hoặc mã học viên.\n- Cập nhật đúng hồ sơ thay vì tạo bản trùng.\n- Tra Classes và Schedules.\n- Mở Tuition Plans để chọn gói phù hợp.\n- Ghi điều đã tư vấn và bước tiếp theo.",
    "Không tự mở lớp, đổi lịch, sửa giá hoặc gắn gói để khớp lời hứa. Không import hàng loạt trước khi kiểm template và dữ liệu trùng.",
  ],[
    "Reception updates administrative student/parent details and looks up classes and schedules. Tuition Plans provides current price and sessions for registration but is read-only for RECEPTION.",
    "Verify identity, guardian, active classes, schedule, class status, and plan. Search for duplicates before creation and hand academic/pricing exceptions to authorized staff.",
    "- Search by name, phone, or student ID.\n- Update rather than duplicate.\n- Read Classes and Schedules.\n- Select from Tuition Plans.\n- Record advice and next action.",
    "Do not create classes, change schedules, edit prices, or attach plans outside permission. Validate import templates and duplicates first.",
  ],7,[
    ["Trước khi tạo học viên cần làm gì?","What precedes creating a student?","Tìm hồ sơ trùng","Search for duplicates"],
    ["Classes dùng để làm gì với lễ tân?","How does Reception use Classes?","Tra cứu để hỗ trợ","Lookup for support"],
    ["Quyền trên Tuition Plans là gì?","What is the Tuition Plans permission?","Chỉ đọc và chọn gói","Read and select a plan"],
    ["Ai xử lý thay đổi học thuật?","Who handles academic changes?","Học vụ hoặc quản lý được quyền","Academic or an authorized manager"],
    ["Khi gói không phù hợp nên làm gì?","What happens when no plan fits?","Bàn giao, không tự sửa giá","Escalate without editing price"],
    ["Import học viên cần kiểm gì?","What should be checked before import?","Template và dữ liệu trùng","Template and duplicate data"],
  ]),

  ch("reception-registration-receivable",ui("Đăng ký và khoản phải thu","Registration and receivables"),"/admin/registrations",[
    "Registration ghi nhận yêu cầu học; Tuition Charge ghi nhận nghĩa vụ thanh toán. Đăng ký đã duyệt không đồng nghĩa khoản phải thu đã PAID. Lễ tân phải kiểm học viên, lớp và Tuition Plan rồi mới tạo hoặc duyệt đúng bước.",
    "Ở Registrations đọc trạng thái đơn, lớp, gói, số buổi và ghi chú. Ở Receivables đọc DRAFT, DUE, PAID, CANCELLED; OVERDUE là DUE quá hạn. pendingProof/pendingIntent cho biết có lần thanh toán chờ xử lý.",
    "- Kiểm hồ sơ và lớp còn phù hợp.\n- Chọn đúng Tuition Plan.\n- Tạo/duyệt Registration theo trạng thái.\n- Kiểm Tuition Charge tương ứng.\n- Chuyển sang Transactions nếu có proof hoặc intent.",
    "Không nhập số tiền tùy ý để khớp lời hứa, không coi approved registration là đã thu tiền và không cộng MoovPass trước khi điều kiện nghiệp vụ hoàn tất.",
  ],[
    "Registration records the learning request; Tuition Charge records the payment obligation. An approved registration is not automatically PAID. Verify learner, class, and Tuition Plan first.",
    "Read registration status, class, plan, sessions, and note. Receivables uses DRAFT, DUE, PAID, CANCELLED; OVERDUE is past-due DUE. pendingProof and pendingIntent signal payment work.",
    "- Verify learner and class.\n- Select the correct plan.\n- Process registration by status.\n- Check its charge.\n- Open Transactions for evidence or intent.",
    "Do not enter arbitrary amounts, equate approval with payment, or credit MoovPass before requirements are complete.",
  ],13,[
    ["Registration approved có nghĩa đã trả tiền không?","Does approved registration mean paid?","Không","No"],
    ["Khoản phải thu nằm ở đâu?","Where is the charge tracked?","Receivables","Receivables"],
    ["OVERDUE là gì?","What is OVERDUE?","DUE đã quá hạn","A past-due DUE charge"],
    ["Trước khi duyệt đơn cần kiểm gì?","What precedes registration approval?","Học viên, lớp và Tuition Plan","Learner, class, and Tuition Plan"],
    ["pendingIntent cho biết gì?","What does pendingIntent indicate?","Thanh toán online đang chờ","An online payment attempt is pending"],
    ["Khi có proof nên mở đâu?","Where is evidence handled?","Transactions","The Transactions screen"],
  ]),

  ch("reception-transactions",ui("Giao dịch và chuyển khoản tay","Transactions and manual transfers"),"/admin/transactions",[
    "Transactions hợp nhất ONLINE và MANUAL. Tab Tất cả dùng tra lịch sử; tab Chuyển khoản tay dùng xem proof. Nút Xác nhận/Từ chối phụ thuộc canConfirmPayments do chủ trung tâm cấu hình, nên một tài khoản RECEPTION có thể chỉ đọc.",
    "Phân biệt PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Với proof, đọc người gửi, số tiền, tài khoản nhận, khoản gốc, ảnh và thời điểm. Ảnh không thay thế sao kê thật.",
    "- Lọc loại và trạng thái.\n- Mở khoản gốc và mã tham chiếu.\n- Khớp proof với sao kê.\n- Nếu có quyền, xác nhận hoặc từ chối kèm lý do.\n- Nếu đã trả qua kênh khác, không xác nhận trùng.",
    "PENDING không phải thành công. Không bấm xác nhận chỉ vì khách đang chờ và không tìm đường vòng khi nút bị ẩn; đó có thể là cấu hình quyền đúng.",
  ],[
    "Transactions combines ONLINE and MANUAL. All is history; Manual Transfer is the evidence queue. Confirm/Reject depends on owner-configured canConfirmPayments, so Reception may be read-only.",
    "Distinguish PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED, and REJECTED. Read sender, amount, receiving account, source, image, and time. An image does not replace a bank statement.",
    "- Filter kind and status.\n- Open source and reference.\n- Match evidence to statement.\n- Confirm or reject with reason when allowed.\n- Never duplicate another successful channel.",
    "PENDING is not success. Do not confirm under queue pressure or bypass a hidden action.",
  ],19,[
    ["Online thành công có trạng thái gì?","Which online status means success?","SUCCEEDED","SUCCEEDED"],
    ["Ảnh chuyển khoản có đủ để xác nhận không?","Is an image sufficient confirmation?","Không, phải khớp sao kê","No, reconcile the statement"],
    ["Nút xác nhận phụ thuộc gì?","What controls the confirmation action?","canConfirmPayments","canConfirmPayments permission"],
    ["Từ chối proof cần gì?","What is required to reject evidence?","Lý do rõ ràng","A clear reason"],
    ["Khoản đã trả online thì làm gì với proof?","What happens to evidence after online payment?","Không xác nhận trùng","Do not confirm it twice"],
    ["Không thấy nút xác nhận nghĩa là gì?","What can a missing confirm action mean?","Tài khoản đang chỉ đọc","The account is read-only"],
  ],300),

  ch("reception-moovpass-topup",ui("MoovPass keys và yêu cầu nạp buổi","MoovPass keys and top-up requests"),"/admin/moovpass",[
    "MoovPass hub có Keys, Yêu cầu nạp buổi và Scan History. Keys dùng tạo/in/tra key; top-up request dùng kiểm đề nghị cộng lượt; History dùng audit. Menu chỉ xuất hiện khi tenant có entitlement MoovPass phù hợp, gồm phạm vi CENTER thường có Website add-on/MoovPass đã thống nhất.",
    "Key cần đúng học viên, loại, trạng thái, số lượt và thời hạn. Top-up request cần đúng người, số buổi, khoản thanh toán và trạng thái request. Một request đã hoàn tất hoặc thanh toán online thành công không được xử lý lại.",
    "- Tìm học viên trước khi tạo key.\n- Kiểm lượt còn lại và trạng thái.\n- Mở Top-up Requests, đối chiếu khoản tiền.\n- Chỉ xử lý khi điều kiện đã đủ.\n- Kiểm kết quả ở key và lịch sử.",
    "Không cộng lượt theo lời nhắn hoặc ảnh chưa xác nhận, không tạo key trùng và không xử lý lại request completed. Không có menu có thể là entitlement, không phải lỗi role.",
  ],[
    "MoovPass hub contains Keys, Top-up Requests, and Scan History. Keys creates and prints; top-up verifies session requests; History is audit. The menu requires a suitable MoovPass entitlement.",
    "Verify learner, key type, status, sessions, and expiry. A top-up needs learner, sessions, payment, and request status. Never repeat a completed or online-paid request.",
    "- Find the learner.\n- Check balance and status.\n- Open top-up requests and reconcile payment.\n- Process only when complete.\n- Verify the resulting key and history.",
    "Do not credit sessions from a message or unverified image, create duplicate keys, or repeat completed requests.",
  ],25,[
    ["MoovPass hub có mấy nhóm chính?","How many main MoovPass areas exist?","Ba: Keys, Top-up Requests, History","Three: Keys, Top-up Requests, and History"],
    ["Trước khi tạo key cần kiểm gì?","What precedes key creation?","Đúng học viên và key hiện có","The learner and existing key"],
    ["Top-up cần đối chiếu gì?","What must a top-up reconcile?","Số buổi và thanh toán","Sessions and payment"],
    ["Request completed có xử lý lại không?","Is a completed request processed again?","Không","No"],
    ["Không thấy MoovPass nên kiểm gì?","What should be checked when MoovPass is absent?","Entitlement tenant","Tenant entitlement"],
    ["Ảnh chưa xác nhận có cộng lượt không?","Can unverified evidence add sessions?","Không","No"],
  ]),

  ch("reception-scan-troubleshooting",ui("Quét tại quầy và xử lý lỗi","Desk scanning and troubleshooting"),"/admin/scan",[
    "Màn Scan dùng thao tác quét tại quầy; Scan History dùng tra kết quả và audit. Khi quét lỗi, lễ tân kiểm đúng key, học viên, trạng thái, lượt còn lại, thời hạn và ngữ cảnh lớp/sự kiện trước khi chuyển hỗ trợ.",
    "Ba nhóm lỗi thường gặp là đăng ký/thanh toán chưa hoàn tất nên chưa có lượt, key hết lượt/hết hạn, hoặc key không đúng lớp/ngữ cảnh. Lịch sử cần ghi thời gian, kết quả và thiết bị để truy vết.",
    "- Quét đúng mã một lần.\n- Đọc thông báo kết quả.\n- Tra key và lượt còn lại.\n- Kiểm registration/receivable hoặc lớp liên quan.\n- Ghi mã, thời gian, thiết bị và lỗi nếu cần hỗ trợ.",
    "Không mở cổng thủ công khi dữ liệu chưa khớp, không quét lặp để thử may và không sửa số lượt nhằm vượt lỗi. Những cách đó phá audit ra vào.",
  ],[
    "Scan performs desk scanning; Scan History provides results and audit. On failure, verify key, learner, status, balance, expiry, and class/event context.",
    "Common causes are incomplete registration/payment, no remaining sessions or expiry, and wrong class/context. Record time, outcome, and device for support.",
    "- Scan once.\n- Read the result.\n- Check key and balance.\n- Check registration/receivable or class.\n- Record code, time, device, and error.",
    "Do not open access manually, repeatedly rescan, or alter sessions to bypass an error; that corrupts access audit.",
  ],31,[
    ["Màn Scan dùng để làm gì?","What is Scan for?","Thực hiện quét tại quầy","Perform desk scanning"],
    ["Scan History dùng để làm gì?","What is Scan History for?","Tra kết quả và audit","Review results and audit"],
    ["Key hết lượt thì làm gì?","What happens when a key has no sessions?","Kiểm top-up hợp lệ","Check a valid top-up"],
    ["Quét lỗi cần ghi gì?","What should a scan error record?","Mã, thời gian, thiết bị và lỗi","Code, time, device, and error"],
    ["Có mở cổng khi dữ liệu lệch không?","Should access open when data conflicts?","Không","No"],
    ["Có sửa lượt để vượt lỗi không?","Should sessions be edited to bypass an error?","Không","No"],
  ]),

  ch("reception-public-inbox",ui("Guest Orders và Event Registrations","Guest Orders and Event Registrations"),"/admin/inbox",[
    "Inbox của RECEPTION không có Consultation. Khi tenant có website/subdomain nguồn public, Inbox hiển thị Guest Orders và Event Registrations; tenant không có nguồn này có thể ẩn Inbox để tránh trang rỗng.",
    "Guest Order cần dịch vụ/vé, số lượng, ngày dùng, liên hệ, payment và yêu cầu VAT. Event Registration cần sự kiện, vé/người tham dự, trạng thái và payment. Lễ tân thu thông tin VAT nhưng ACCOUNTANT/chủ trung tâm mới phát hành và đánh dấu Issued.",
    "- Mở đúng tab Guest hoặc Event.\n- Kiểm người liên hệ và nội dung đặt.\n- Tách trạng thái duyệt khỏi trạng thái tiền.\n- Approve/reject theo dữ liệu, ghi lý do khi từ chối.\n- Bàn giao VAT và cơ hội tuyển sinh đúng role.",
    "Không xử lý Consultation thay SALES, không đánh dấu VAT Issued và không coi approve yêu cầu là đã thu tiền. Nếu khách có nhu cầu học dài hạn, bàn giao SALES bằng thông tin cụ thể.",
  ],[
    "RECEPTION Inbox does not contain Consultations. With public website/subdomain sources it shows Guest Orders and Event Registrations; otherwise Inbox may be hidden.",
    "Guest Order includes service/ticket, quantity, visit date, contact, payment, and VAT request. Event Registration includes event, attendees/tickets, status, and payment. Reception collects VAT data; Accounting/owner issues and marks it.",
    "- Open the correct Guest or Event tab.\n- Verify contact and order.\n- Separate approval from payment.\n- Approve/reject from evidence and record rejection reason.\n- Handoff VAT and admissions opportunities.",
    "Do not handle Consultations, mark VAT Issued, or equate approval with payment. Send long-term learning interest to SALES.",
  ],37,[
    ["RECEPTION có thấy Consultation không?","Does RECEPTION see Consultations?","Không","No"],
    ["Inbox Guest/Event xuất hiện khi nào?","When does Guest/Event Inbox appear?","Tenant có nguồn website phù hợp","The tenant has eligible website sources"],
    ["Approve Event có nghĩa đã thu tiền không?","Does Event approval mean payment?","Không","No"],
    ["Ai đánh dấu VAT Issued?","Who marks VAT Issued?","ACCOUNTANT hoặc chủ trung tâm","ACCOUNTANT or the center owner"],
    ["Từ chối yêu cầu cần gì?","What is needed to reject a request?","Lý do rõ ràng","A clear reason"],
    ["Nhu cầu học dài hạn bàn giao ai?","Who receives long-term learning interest?","SALES","SALES"],
  ]),

  ch("reception-handoff-payslip",ui("Bàn giao, phiếu lương và bảo mật","Handoff, payslip, and privacy"),"/admin/my-payslip",[
    "Trước khi bàn giao, lễ tân tra hồ sơ, registration, receivable, transaction, MoovPass hoặc lịch liên quan rồi ghi mã, trạng thái, vấn đề và việc cần người nhận làm. My Payslip là tiện ích riêng để xem thu nhập của chính mình, không phải Payroll quản lý.",
    "Phiếu lương cần đọc đúng kỳ, các khoản cộng/trừ, gross/net và trạng thái. APPROVED nghĩa số liệu đã duyệt; PAID mới xác nhận đã trả. RECEPTION không xem phiếu người khác và không vào Payroll tổng.",
    "- Tra đủ nguồn trước khi chuyển.\n- Ghi mã bản ghi, trạng thái, lỗi và yêu cầu.\n- Chuyển học thuật cho Academic, tiền/VAT cho Accounting, lead cho SALES.\n- Mở My Payslip để xem kỳ của mình.\n- Xóa PDF và đăng xuất trên máy dùng chung.",
    "Không gửi dữ liệu tài chính/phiếu lương vào nhóm chat rộng, không dùng chung tài khoản và không chuyển việc với câu mơ hồ như 'nhờ kiểm tra giúp'.",
  ],[
    "Before handoff, inspect the student, registration, receivable, transaction, MoovPass, or schedule and record ID, status, issue, and requested action. My Payslip shows only the signed-in employee's income.",
    "Read period, additions/deductions, gross/net, and status. APPROVED means figures were approved; PAID confirms payment. Reception cannot inspect another payslip or master Payroll.",
    "- Check relevant sources.\n- Record ID, status, issue, and request.\n- Route academic, finance/VAT, and leads correctly.\n- Use My Payslip for personal periods.\n- Delete PDF and sign out on shared devices.",
    "Do not share financial or payslip data broadly, share accounts, or hand off a vague request.",
  ],43,[
    ["Bàn giao cần đủ gì?","What makes a useful handoff?","Mã, trạng thái, vấn đề và việc cần làm","ID, status, issue, and requested action"],
    ["Câu hỏi học thuật chuyển ai?","Who receives an academic question?","ACADEMIC","ACADEMIC"],
    ["RECEPTION xem phiếu lương ở đâu?","Where does Reception view payslips?","/admin/my-payslip","Admin Web My Payslip"],
    ["APPROVED có nghĩa đã trả chưa?","Does APPROVED mean paid?","Chưa, PAID mới xác nhận","No, PAID confirms payment"],
    ["Có xem phiếu người khác không?","Can Reception view another payslip?","Không","No"],
    ["Máy chung sau khi tải PDF cần làm gì?","What follows a shared-device PDF download?","Xóa file và đăng xuất","Delete the file and sign out"],
  ]),
];

export function currentReceptionCourse(course) {
  return { ...course, title:ui("Lễ tân vận hành quầy, thu tiền và MoovPass","Reception desk, collection, and MoovPass operations"), summary:ui("Từ hồ sơ và đăng ký đến khoản phải thu, giao dịch, MoovPass và bàn giao.","From records and registration to collection, MoovPass, and handoff."), description:ui("Khóa RECEPTION hiện hành về quầy, hồ sơ, Tuition Plans chỉ đọc, thu tiền theo quyền, MoovPass, Guest/Event có điều kiện và phiếu lương cá nhân.","Current RECEPTION training for desk work, records, read-only tuition plans, permission-based collection, MoovPass, conditional Guest/Event sources, and personal payslips."), chapters };
}
