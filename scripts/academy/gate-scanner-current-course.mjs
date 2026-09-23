// Nội dung GATE_SCANNER hiện hành cho Staff Web/PWA.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const ui = (vi, en) => ({ vi, en, zh:`门禁扫码培训：${vi}`, th:`บทเรียนสแกนประตู: ${vi}`, id:`Pelatihan pemindai gerbang: ${vi}`, ms:`Latihan pengimbas pintu: ${vi}` });
const practiceLabel = ui("Mở Staff Web", "Open Staff Web");
const heads = { vi:["Mục tiêu","Màn hình và dữ liệu","Quy trình thao tác","Lỗi cần tránh"], en:["Goal","Screen and data","Operating workflow","Mistakes to avoid"], zh:["目标","页面与数据","操作流程","应避免的错误"], th:["เป้าหมาย","หน้าจอและข้อมูล","ขั้นตอนการทำงาน","ข้อผิดพลาดที่ควรหลีกเลี่ยง"], id:["Tujuan","Layar dan data","Alur kerja","Kesalahan yang dihindari"], ms:["Matlamat","Skrin dan data","Aliran kerja","Kesilapan yang dielakkan"] };
function content(title, vi, en) { return Object.fromEntries(LANGS.map(lang => { const body=lang==="en"?en:vi; const out=[`## ${title[lang]}`,""]; body.forEach((p,i)=>out.push(`### ${heads[lang][i]}`,"",p,"")); return [lang,out.join("\n").trim()]; })); }
function option(key,vi,en,correct=false){return{key,text:ui(vi,en),correct};}
function quiz(start,rows){return{questions:rows.map((r,i)=>({question:ui(r[0],r[1]),options:[option("A",r[2],r[3],true),option("B","Quét lại liên tục","Scan repeatedly"),option("C","Tự sửa dữ liệu hoặc số lượt","Edit data or credits"),option("D","Bỏ qua kết quả trên màn hình","Ignore the on-screen result")],explanation:ui(`Tình huống ${start+i}: ${r[2]} giúp tránh consume sai và giữ được dấu vết.`,`Scenario ${start+i}: ${r[3]} prevents incorrect consumption and preserves an audit trail.`)}))};}
function ch(slug,title,path,vi,en,start,rows,sec){return{slug,title,lessons:[{slug,title,lessonType:"VIDEO",content:content(title,vi,en),practicePath:path,practiceLabel,durationSec:sec}],quiz:quiz(start,rows)};}

const chapters = [
  ch("gate-scanner-correct-scan-flows",ui("Dashboard, ba chế độ và quét đúng","Dashboard, three modes, and correct scanning"),"https://staff.moovpark.com/",[
    "Staff Web dành cho GATE_SCANNER có Dashboard, nút Scan trung tâm và History. Lookup không còn là tab riêng mà là một mode trong Scan; cài đặt, ngôn ngữ và đăng xuất nằm trong Drawer trên header. Dashboard giúp chuẩn bị ca nhưng KPI tổng có thể gồm lượt của nhân viên khác trong cùng partner.",
    "Scanner mặc định ở `checkin` và có ba mode: `checkin` consume lượt học, `lookup` chỉ đọc không consume, `event` check-in vé sự kiện/nhóm. Class selector trong check-in là tùy chọn, có thể để Tất cả lớp; khi biết lớp/ca thì nên chọn đúng lớp. Sau khi đọc QR, camera tạm dừng và result modal hiển thị kết quả.",
    "- Đăng nhập đúng tài khoản ca trực và kiểm camera, mạng, pin.\n- Đọc số quét hôm nay và lượt gần đây trên Dashboard.\n- Bấm Scan, kiểm lại mode trước khi đưa QR vào camera.\n- Với check-in, chọn lớp khi biết chính xác rồi quét một lần.\n- Đọc học viên, trạng thái, thời gian và số lượt trước khi bấm Quét mã khác.\n- Dùng lookup khi chỉ cần xem; dùng event cho vé sự kiện và kiểm `checkedInNow` của vé nhóm.",
    "Không coi mọi KPI Dashboard là thành tích cá nhân. Không dùng check-in để tra cứu, không gọi class selector là bắt buộc, không thử nhiều mode để đoán loại QR và không quét người tiếp theo trước khi đọc xong result modal. Event ticket không phải lượt học MoovPass.",
  ],[
    "Staff Web provides Dashboard, a central Scan action, History, and a header Drawer. Lookup is a Scan mode, not a navigation tab. Dashboard is for shift awareness; partner aggregates may include other staff.",
    "Scanner defaults to checkin. Checkin consumes a learning pass, lookup is read-only, and event handles event/group tickets. Class selection is optional. QR decoding pauses the camera and opens a result modal.",
    "- Sign in with the shift account and check camera, network, and battery.\n- Read today's scans and recent activity.\n- Open Scan and verify mode.\n- Select the known Class and scan once.\n- Read identity, status, time, and credit before Scan another.\n- Use lookup for inspection and event for tickets, including checkedInNow.",
    "Do not treat partner KPIs as personal, use checkin for inspection, claim Class is mandatory, guess QR type across modes, or continue before reading the result.",
  ],1,[
    ["Thanh dưới hiện có gì?","What is in the bottom navigation?","Dashboard, Scan và History","Dashboard, Scan, and History"],
    ["Lookup nằm ở đâu?","Where is Lookup now?","Một mode trong màn Scan","A mode inside Scan"],
    ["Mode nào consume lượt?","Which mode consumes a pass?","checkin","checkin"],
    ["Class selector có luôn bắt buộc không?","Is Class selection always required?","Không, hiện là tùy chọn","No, it is optional"],
    ["Sau khi camera đọc QR cần làm gì?","What follows QR decoding?","Đọc result modal trước khi quét tiếp","Read the result modal before continuing"],
    ["Vé nhóm cần kiểm gì?","What must be checked for a group ticket?","Tên sự kiện và checkedInNow","Event name and checkedInNow"],
  ],390),

  ch("gate-scanner-failure-and-recovery",ui("History, lỗi mạng và bàn giao tại cổng","History, network errors, and gate handoff"),"https://staff.moovpark.com/",[
    "Khi quét không thành công, Gate Scanner đọc đúng thông báo, giữ hàng chờ trật tự và chuyển đúng người; không tự sửa lớp, số lượt hoặc thanh toán. History là lịch sử check-in theo `staffId` trong 7 ngày gần nhất, không phải audit MoovPass toàn tenant ở Admin Web.",
    "History lọc All, pass theo buổi, theo ngày hoặc theo lượt vào; nhóm bản ghi thành Hôm nay, Hôm qua và Trước đó. Mỗi dòng có mã, loại pass, lượt đã dùng/tổng lượt, partner và thời gian. Lookup trong Scan có thể cho biết học viên, lớp, loại pass, lượt còn lại, lần quét gần nhất và thông tin liên hệ cần bảo mật. Event scan không được mặc định là sẽ xuất hiện trong cùng History.",
    "- Hết lượt: chuyển RECEPTION/ACCOUNTANT kiểm khoản và top-up; không tự cộng lượt.\n- Sai lớp/sai ca: dùng lookup rồi chuyển RECEPTION/ACADEMIC xác minh lịch.\n- Phụ huynh nói đã trả tiền: ghi mã, học viên, lớp, thời điểm và thông báo; không đối soát tại cổng.\n- Khi lỗi mạng, dừng quét, khôi phục kết nối rồi kiểm History/Dashboard recent scans trước khi thử lại.\n- Nếu trạng thái vẫn không rõ, ghi lại case và gọi người phụ trách ca.\n- Mở Drawer để đổi ngôn ngữ khi cần và đăng xuất cuối ca.",
    "Staff Web chưa có offline queue được xác nhận, nên không hứa tự đồng bộ. Không quét lặp trong lúc request treo, không cho qua chỉ vì camera đọc được QR hoặc phụ huynh nói đã thanh toán. Không dùng chung tài khoản, không phát tán QR/thông tin liên hệ và không tìm cách vào Admin Web hay quản trị MoovPass.",
  ],[
    "On failure, Gate Scanner reads the server message, controls the queue, and hands off without editing classes, credits, or payments. History is staff-scoped for the latest seven days, not tenant-wide Admin audit.",
    "History filters All, session, day, and entry passes and groups Today, Yesterday, and Earlier. Lookup may show learner, Class, pass balance, last scan, and protected contact data. Event scans are not assumed to share this history.",
    "- Send no-credit cases to Reception/Accounting.\n- Use lookup and hand wrong Class/session to Reception/Academic.\n- Record payment claims without reconciling at the gate.\n- On network failure, stop, restore connectivity, and check History/recent scans before retrying.\n- Escalate unclear status with precise details.\n- Use Drawer and sign out after the shift.",
    "There is no confirmed offline queue. Do not repeat a pending request, admit from QR recognition alone, share accounts/data, or bypass Staff Web permissions.",
  ],7,[
    ["History mặc định xem bao lâu?","What is the default History window?","7 ngày gần nhất","The latest seven days"],
    ["History này thuộc phạm vi nào?","What is this History scoped to?","Nhân viên đang đăng nhập","The signed-in staff member"],
    ["Mất mạng sau khi quét nên làm gì?","What follows a network error after scanning?","Khôi phục mạng và kiểm History trước khi thử lại","Restore connectivity and check History before retrying"],
    ["Hết lượt chuyển ai?","Who handles no-credit cases?","RECEPTION hoặc ACCOUNTANT","RECEPTION or ACCOUNTANT"],
    ["Sai lớp hoặc ca chuyển ai?","Who handles wrong Class/session?","RECEPTION hoặc ACADEMIC","RECEPTION or ACADEMIC"],
    ["GATE_SCANNER có quản trị key không?","Can GATE_SCANNER administer keys?","Không, chỉ scan và lookup theo quyền","No, only authorized scan and lookup"],
  ],420),
];

export function currentGateScannerCourse(course){return{...course,title:ui("Quét cổng và xử lý check-in","Gate scanning and check-in handling"),summary:ui("Dùng Dashboard, Scan và History để quét đúng, tránh consume trùng và bàn giao lỗi an toàn.","Use Dashboard, Scan, and History for correct scanning, duplicate prevention, and safe handoff."),description:ui("Khóa hiện hành cho GATE_SCANNER trên Staff Web/PWA: ba mode, result modal, History 7 ngày, lỗi mạng và ranh giới read-only.","Current GATE_SCANNER course for Staff Web/PWA: three modes, result modal, seven-day History, network recovery, and read-only boundaries."),chapters};}
