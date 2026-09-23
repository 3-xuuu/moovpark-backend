// Nội dung ACCOUNTANT tenant hiện hành. Không trộn với SYSTEM_ACCOUNTANT.
const LANGS = ["vi", "en", "zh", "th", "id", "ms"];
const ui = (vi, en) => ({ vi, en, zh: `会计培训：${vi}`, th: `บทเรียนบัญชี: ${vi}`, id: `Pelatihan akuntan: ${vi}`, ms: `Latihan akauntan: ${vi}` });
const practiceLabel = ui("Mở màn hình thực hành", "Open the practice screen");

const headings = {
  vi: ["Mục tiêu", "Màn hình và dữ liệu", "Quy trình thao tác", "Lỗi cần tránh"],
  en: ["Goal", "Screen and data", "Operating workflow", "Mistakes to avoid"],
  zh: ["目标", "页面与数据", "操作流程", "应避免的错误"],
  th: ["เป้าหมาย", "หน้าจอและข้อมูล", "ขั้นตอนการทำงาน", "ข้อผิดพลาดที่ควรหลีกเลี่ยง"],
  id: ["Tujuan", "Layar dan data", "Alur kerja", "Kesalahan yang dihindari"],
  ms: ["Matlamat", "Skrin dan data", "Aliran kerja", "Kesilapan yang dielakkan"],
};

function content(title, vi, en) {
  return Object.fromEntries(LANGS.map((lang) => {
    const body = lang === "en" ? en : vi;
    const lines = [`## ${title[lang]}`, ""];
    body.forEach((part, i) => lines.push(`### ${headings[lang][i]}`, "", part, ""));
    return [lang, lines.join("\n").trim()];
  }));
}

function option(key, vi, en, correct = false) { return { key, text: ui(vi, en), correct }; }
function q(n, vi, en, rightVi, rightEn, bVi, bEn, cVi, cEn, dVi, dEn) {
  return {
    question: ui(vi, en),
    options: [option("A", rightVi, rightEn, true), option("B", bVi, bEn), option("C", cVi, cEn), option("D", dVi, dEn)],
    explanation: ui(`Tình huống ${n}: ${rightVi} là cách xử lý đúng phạm vi và giữ được dấu vết đối chiếu.`, `Scenario ${n}: ${rightEn} is permission-safe and preserves an auditable record.`),
  };
}

function lesson(slug, title, path, vi, en, sec = 240) {
  return { slug, title, lessonType: "VIDEO", content: content(title, vi, en), practicePath: path, practiceLabel, durationSec: sec };
}
function chapter(slug, title, lessons, questions) { return { slug, title, lessons, quiz: { questions } }; }

const commonWrong = ["Tự sửa dữ liệu nguồn", "Edit source data directly", "Ghi riêng ngoài hệ thống", "Keep it outside the system", "Bỏ qua trạng thái", "Ignore the status"];

const chapters = [
  chapter("accountant-receivables", ui("Phạm vi kế toán và khoản phải thu", "Accounting scope and receivables"), [
    lesson("accountant-receivables", ui("Đọc khoản phải thu đúng trạng thái", "Read receivables by status"), "/admin/receivables", [
      "ACCOUNTANT tenant bắt đầu ở nhóm Tài chính, không có dashboard nghiệp vụ riêng. Khoản phải thu là nơi theo dõi tuition charge theo học viên, phụ huynh, lớp, gói, hạn thanh toán và chi nhánh. Màn này giúp biết số tiền cần thu và mức độ ưu tiên, không phải nơi tự sửa học phí hay xác nhận tiền.",
      "Đọc các trạng thái DRAFT, DUE, PAID và CANCELLED. OVERDUE là khoản DUE đã quá hạn, không phải một trạng thái thanh toán mới. Phần tổng hợp cho biết số lượng và tổng tiền đến hạn, quá hạn, đã trả. Dấu pendingProof và pendingIntent cho biết đang có bằng chứng chuyển khoản hoặc giao dịch online chờ xử lý.",
      "- Chọn đúng chi nhánh nếu tài khoản root đang xem cả cây.\n- Lọc DUE và OVERDUE để ưu tiên đối chiếu.\n- Tìm theo học viên, phụ huynh hoặc thông tin khoản thu.\n- Kiểm tra pending proof/pending intent trước khi kết luận chưa trả.\n- Chuyển sang Giao dịch để xem lần thanh toán cụ thể.",
      "Không đổi một khoản thành PAID chỉ vì phụ huynh báo đã chuyển. Không lấy ảnh chụp làm kết luận cuối và không tạo thêm khoản phải thu để bù cho dữ liệu chưa hiểu rõ. Hãy đối chiếu giao dịch và sao kê trước.",
    ], [
      "Tenant ACCOUNTANT starts in Finance rather than a role dashboard. Receivables tracks tuition charges by learner, parent, class, plan, due date, and branch. It shows what should be collected but is not the place to edit tuition or confirm money.",
      "Read DRAFT, DUE, PAID, and CANCELLED. OVERDUE means a DUE charge past its due date. Summary cards show due, overdue, and paid counts and totals. pendingProof and pendingIntent indicate manual evidence or an online attempt waiting for resolution.",
      "- Select the correct branch when root scope covers the tree.\n- Filter DUE and OVERDUE.\n- Search by learner, parent, or charge.\n- Check pending evidence before concluding unpaid.\n- Open Transactions for the payment attempt.",
      "Do not mark a charge paid because a parent says money was sent. Do not treat an image as final proof or create a replacement charge before understanding the source record.",
    ])
  ], [
    q(1,"OVERDUE nghĩa là gì?","What does OVERDUE mean?","Khoản DUE đã quá hạn","A DUE charge past its due date",...commonWrong),
    q(2,"pendingProof cho biết gì?","What does pendingProof indicate?","Có bằng chứng chuyển khoản đang chờ xử lý","Manual payment evidence is waiting",...commonWrong),
    q(3,"Muốn xem lần thanh toán cụ thể nên đi đâu?","Where are payment attempts inspected?","Giao dịch","Transactions",...commonWrong),
    q(4,"Receivables dùng để làm gì?","What is Receivables for?","Theo dõi nghĩa vụ thu và trạng thái","Track collection obligations and status",...commonWrong),
    q(5,"Tài khoản root cần kiểm gì trước khi đọc số liệu?","What should root scope check first?","Chi nhánh đang chọn","The selected branch",...commonWrong),
    q(6,"Phụ huynh báo đã chuyển tiền thì làm gì?","What follows a parent's payment claim?","Đối chiếu giao dịch và sao kê","Reconcile the transaction and bank statement",...commonWrong),
  ]),

  chapter("accountant-transactions", ui("Đối chiếu giao dịch và chuyển khoản tay", "Transactions and manual transfers"), [
    lesson("accountant-transactions", ui("Đọc giao dịch online và manual", "Read online and manual transactions"), "/admin/transactions", [
      "Hub Giao dịch hợp nhất các lần thanh toán online và chuyển khoản tay. ACCOUNTANT đọc loại ONLINE hoặc MANUAL, nguồn phát sinh, người trả, số tiền, phương thức, tham chiếu, chi nhánh và thời điểm để dựng lại chính xác điều đã xảy ra.",
      "Tab Tất cả có các trạng thái PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED và REJECTED. Tab Chuyển khoản tay là hàng chờ ảnh bằng chứng. Route /admin/manual-payments chỉ còn phục vụ deep-link; khi quay và đào tạo nên đi từ tab trong /admin/transactions.",
      "- Lọc loại và trạng thái giao dịch.\n- Mở đúng khoản gốc và mã tham chiếu.\n- Với online, chỉ SUCCEEDED mới thể hiện thành công.\n- Với manual, mở ảnh và đối chiếu sao kê, số tiền, tài khoản nhận, người gửi.\n- Xác nhận hoặc từ chối theo quyền; từ chối phải ghi lý do.",
      "PENDING không phải đã thu tiền. Ảnh chuyển khoản có thể giả, sai số tiền hoặc trùng giao dịch online. Nếu khoản gốc đã được thanh toán bằng kênh khác, không xác nhận proof lần nữa.",
    ], [
      "Transactions combines online attempts and manual transfers. ACCOUNTANT reads kind, source, payer, amount, method, reference, branch, and time to reconstruct the payment accurately.",
      "All includes PENDING, SUCCEEDED, FAILED, EXPIRED, CANCELLED, and REJECTED. Manual Transfer is the evidence queue. The old manual-payments route remains only as a deep link; training should enter through Transactions.",
      "- Filter kind and status.\n- Open the source charge and reference.\n- Treat only online SUCCEEDED as success.\n- For manual evidence, reconcile image, statement, amount, receiving account, and sender.\n- Confirm or reject only within permission and provide a rejection reason.",
      "PENDING is not paid. An image can be forged, mismatched, or duplicate an online success. Never confirm manual evidence when the source was already paid through another channel.",
    ])
  ], [
    q(7,"Trạng thái online nào thể hiện thành công?","Which online status means success?","SUCCEEDED","SUCCEEDED",...commonWrong),
    q(8,"PENDING có nghĩa đã nhận tiền chưa?","Does PENDING mean money was received?","Chưa","No",...commonWrong),
    q(9,"Tab Chuyển khoản tay chứa gì?","What is in Manual Transfer?","Hàng chờ bằng chứng chuyển khoản","The manual evidence queue",...commonWrong),
    q(10,"Trước khi xác nhận ảnh cần làm gì?","What precedes confirming an image?","Khớp sao kê, số tiền và tài khoản nhận","Match statement, amount, and receiving account",...commonWrong),
    q(11,"Khi từ chối proof cần gì?","What is required to reject evidence?","Lý do rõ ràng","A clear reason",...commonWrong),
    q(12,"Khoản đã trả online thì xử lý proof chờ thế nào?","What happens to pending evidence after online payment?","Không xác nhận trùng và từ chối phù hợp","Avoid duplicate confirmation and reject appropriately",...commonWrong),
  ]),

  chapter("accountant-invoices-vat", ui("Hóa đơn và yêu cầu VAT", "Invoices and VAT requests"), [
    lesson("accountant-invoices-vat", ui("Đối chiếu hóa đơn và đánh dấu VAT đã xuất", "Reconcile invoices and mark VAT issued"), "/admin/invoices", [
      "Trang Hóa đơn hiện là một hub gồm tab Invoices và VAT Requests. Invoices dùng để đọc hóa đơn học phí/MoovPass, nguồn, người trả, số tiền, trạng thái và bằng chứng. VAT Requests gom yêu cầu từ Guest Order và Event Registration để kế toán phát hành chứng từ ngoài hệ thống.",
      "Ở yêu cầu VAT, kiểm tên doanh nghiệp, mã số thuế, địa chỉ, email nhận hóa đơn, nguồn và tham chiếu. MoovPark chưa tự tạo hóa đơn điện tử hợp pháp có seri và chữ ký số; nút đánh dấu đã xuất chỉ ghi nhận kế toán đã hoàn tất trên phần mềm hóa đơn bên ngoài.",
      "- Chọn tab và phạm vi chi nhánh đúng.\n- Đối chiếu hóa đơn với khoản thu/giao dịch liên quan.\n- Với VAT, kiểm đủ thông tin doanh nghiệp.\n- Phát hành hóa đơn thật ở hệ thống chuyên dụng.\n- Chỉ sau đó mới đánh dấu Issued trên MoovPark.",
      "ACCOUNTANT được xử lý VAT request nhưng không vì vậy có quyền vận hành Guest Order hoặc Event Registration. Không đánh dấu Issued để dọn hàng chờ khi hóa đơn thật chưa phát hành.",
    ], [
      "Invoices is now a hub with Invoices and VAT Requests. Invoices shows tuition/MoovPass documents, source, payer, amount, status, and evidence. VAT Requests collects requests originating from Guest Orders and Event Registrations for external issuance.",
      "Verify company name, tax code, address, delivery email, source, and reference. MoovPark does not generate a legally signed e-invoice; marking issued records completion in an external invoicing product.",
      "- Select the correct tab and branch.\n- Reconcile the invoice with its charge and transaction.\n- Verify company details.\n- Issue the legal document externally.\n- Then mark Issued in MoovPark.",
      "Access to VAT requests does not grant operational access to Guest Orders or Event Registrations. Never mark Issued merely to clear the queue.",
    ])
  ], [
    q(13,"Trang Invoices hiện có những tab nào?","Which tabs are in Invoices?","Invoices và VAT Requests","Invoices and VAT Requests",...commonWrong),
    q(14,"MoovPark có tự phát hành hóa đơn VAT hợp pháp không?","Does MoovPark issue the legal VAT invoice?","Không, hiện chỉ theo dõi trạng thái","No, it currently tracks status",...commonWrong),
    q(15,"Khi nào đánh dấu Issued?","When is Issued marked?","Sau khi hóa đơn thật đã phát hành","After the legal invoice is issued",...commonWrong),
    q(16,"VAT request cần kiểm thông tin nào?","What should a VAT request verify?","Doanh nghiệp, mã số thuế, địa chỉ và email","Company, tax code, address, and email",...commonWrong),
    q(17,"Kế toán có vận hành Guest Order không?","Does Accounting operate Guest Orders?","Không, chỉ xử lý yêu cầu VAT phát sinh","No, it only handles the resulting VAT request",...commonWrong),
    q(18,"Route VAT riêng nên dùng thế nào khi quay?","How should the separate VAT route be treated in recording?","Dùng tab VAT trong Invoices làm luồng chính","Use the VAT tab in Invoices as the main flow",...commonWrong),
  ]),

  chapter("accountant-subscription", ui("Subscription và VAT của gói nền tảng", "Subscription and platform-plan VAT"), [
    lesson("accountant-subscription", ui("Đối chiếu lịch sử mua gói", "Reconcile subscription purchases"), "/admin/subscription", [
      "Subscription là chi phí tenant mua gói sử dụng MoovPark, khác hoàn toàn khoản phải thu học phí/MoovPass của phụ huynh. ACCOUNTANT tenant dùng màn này để đọc gói, kỳ hạn, số tiền, trạng thái mua và lịch sử chứng từ/VAT của chính tenant.",
      "Đọc Purchase History theo thời điểm, gói, số tiền và trạng thái. Khi có yêu cầu VAT, kiểm thông tin doanh nghiệp của tenant và trạng thái xử lý. Đây không phải màn hóa đơn subscription toàn nền tảng của SYSTEM_ACCOUNTANT.",
      "- Mở lịch sử mua đúng giao dịch.\n- Khớp gói, kỳ hạn, số tiền và trạng thái.\n- Kiểm thông tin VAT tenant đã cung cấp.\n- Ghi nhận hoặc bàn giao sai lệch với mã giao dịch.\n- Không dùng lịch sử subscription để kết luận học phí đã trả.",
      "Không trộn chi phí phần mềm với khoản thu của học viên. Không dạy ACCOUNTANT tenant truy cập doanh thu toàn nền tảng, tài khoản SYSTEM_ACCOUNTANT hoặc hóa đơn của tenant khác.",
    ], [
      "Subscription is the tenant's MoovPark plan cost, separate from family tuition and MoovPass receivables. Tenant ACCOUNTANT uses it to read plan, term, amount, purchase status, and the tenant's VAT history.",
      "Read Purchase History by time, plan, amount, and status. Verify tenant company details and VAT processing. This is not the platform-wide subscription invoice screen owned by SYSTEM_ACCOUNTANT.",
      "- Open the correct purchase.\n- Match plan, term, amount, and status.\n- Verify tenant VAT data.\n- Report a mismatch with its reference.\n- Never infer tuition payment from subscription history.",
      "Do not mix software expense with student collections or train tenant ACCOUNTANT to access platform revenue, SYSTEM_ACCOUNTANT tools, or another tenant's invoice.",
    ])
  ], [
    q(19,"Subscription trong khóa này là gì?","What is Subscription in this course?","Gói phần mềm của tenant","The tenant's software plan",...commonWrong),
    q(20,"Subscription có phải học phí không?","Is Subscription tuition?","Không","No",...commonWrong),
    q(21,"Purchase History cần đối chiếu gì?","What is reconciled in Purchase History?","Gói, kỳ hạn, số tiền và trạng thái","Plan, term, amount, and status",...commonWrong),
    q(22,"Khóa này có dạy SYSTEM_ACCOUNTANT không?","Does this course train SYSTEM_ACCOUNTANT?","Không","No",...commonWrong),
    q(23,"Sai lệch purchase nên báo kèm gì?","What identifies a purchase discrepancy?","Mã giao dịch","The transaction reference",...commonWrong),
    q(24,"Có dùng subscription để kết luận học phí đã trả không?","Can subscription history prove tuition payment?","Không","No",...commonWrong),
  ]),

  chapter("accountant-payroll-scope", ui("Payroll root và đề xuất chi nhánh", "Root payroll and branch proposals"), [
    lesson("accountant-root-payroll", ui("Quản lý bảng lương tại root", "Manage payroll at root"), "/admin/payroll", [
      "ACCOUNTANT gắn tại root dùng Payroll để quản hợp đồng lương, kỳ lương, khoản cộng/trừ, đề xuất chi nhánh và phiếu lương trong phạm vi tenant. Các thao tác ghi yêu cầu gói có feature PAYROLL; nếu gói không có feature, dữ liệu cũ có thể đọc nhưng không tạo hoặc sửa mới.",
      "Chuỗi kỳ lương là DRAFT, LOCKED, APPROVED rồi PAID. Root ACCOUNTANT được quản lý, duyệt LOCKED thành APPROVED và đánh dấu APPROVED thành PAID. PAID chỉ dùng sau khi tiền đã chuyển thật. Khoản cộng/trừ phải có nhãn và lý do kiểm lại được.",
      "- Kiểm hợp đồng lương và đề xuất chi nhánh.\n- Tạo đúng kỳ và rà người nhận.\n- Hoàn thiện khoản cộng/trừ khi còn DRAFT.\n- Khóa kỳ sau khi số liệu ổn.\n- Duyệt rồi đánh dấu PAID theo chứng từ chuyển tiền.",
      "Không sửa dòng sau khi kỳ đã khóa bằng đường vòng, không duyệt để đóng việc và không đánh dấu PAID trước khi chuyển tiền. Mọi thay đổi nhạy cảm phải có nguồn và người thực hiện rõ ràng.",
    ], [
      "A root ACCOUNTANT manages compensation, periods, additions, deductions, branch proposals, and payslips within the tenant. Writes require the PAYROLL plan feature; without it, existing data may remain readable while new writes are blocked.",
      "The period sequence is DRAFT, LOCKED, APPROVED, then PAID. Root ACCOUNTANT can manage, approve LOCKED, and mark APPROVED as PAID only after actual transfer. Every adjustment needs a reviewable label and reason.",
      "- Verify compensation and branch proposals.\n- Generate the correct period and payees.\n- Complete DRAFT adjustments.\n- Lock after reconciliation.\n- Approve and mark paid against transfer evidence.",
      "Do not bypass a lock, approve merely to close work, or mark paid before transfer. Sensitive changes need a clear source and actor.",
    ], 300),
    lesson("accountant-branch-payroll-prepare", ui("Gửi đề xuất lương từ chi nhánh", "Submit payroll proposals from a branch"), "/admin/payroll-prepare", [
      "ACCOUNTANT tại chi nhánh không quản kỳ lương tổng. Khi root cấp capability PREPARE_BRANCH_PAYROLL, tài khoản dùng Payroll Preparation để gửi khoản đề xuất cho nhân sự thuộc chi nhánh và theo dõi kết quả duyệt.",
      "Mỗi đề xuất có nhân sự, kỳ, loại khoản, số tiền, nhãn, ghi chú và trạng thái PENDING, APPROVED hoặc REJECTED. Đề xuất không tự trở thành tiền lương đã duyệt; root ACCOUNTANT hoặc chủ trung tâm xem xét trước khi đưa vào kỳ tổng.",
      "- Chọn đúng nhân sự và kỳ.\n- Chọn loại khoản và nhập số tiền hợp lệ.\n- Ghi nhãn cùng lý do đủ đối chiếu.\n- Gửi một lần rồi theo dõi trạng thái.\n- Sửa nghiệp vụ theo phản hồi thay vì gửi bản trùng.",
      "Không nói kế toán chi nhánh được khóa, duyệt hoặc chi kỳ lương. Nếu không có capability, việc bị chặn là phân quyền đúng, không phải lỗi hệ thống.",
    ], [
      "A branch ACCOUNTANT does not manage the master payroll period. With PREPARE_BRANCH_PAYROLL delegated by root, Payroll Preparation submits proposed items for branch staff and tracks review.",
      "A proposal includes staff, period, item type, amount, label, note, and PENDING, APPROVED, or REJECTED status. It is not an approved payroll item until root review.",
      "- Select the right staff and period.\n- Choose item type and valid amount.\n- Add a reviewable label and reason.\n- Submit once and track status.\n- Respond to review rather than duplicate the proposal.",
      "Do not claim branch Accounting can lock, approve, or pay the master period. A missing capability is correct authorization behavior.",
    ], 300)
  ], [
    q(25,"Ai dùng bảng lương tổng tại root?","Who uses master payroll at root?","Chủ trung tâm hoặc ACCOUNTANT root","The center owner or root ACCOUNTANT",...commonWrong),
    q(26,"Chuỗi trạng thái kỳ lương đúng là gì?","What is the payroll status sequence?","DRAFT → LOCKED → APPROVED → PAID","DRAFT to LOCKED to APPROVED to PAID",...commonWrong),
    q(27,"Khi nào đánh dấu PAID?","When is PAID marked?","Sau khi tiền đã chuyển thật","After money was actually transferred",...commonWrong),
    q(28,"ACCOUNTANT chi nhánh cần gì để chuẩn bị payroll?","What enables branch payroll preparation?","PREPARE_BRANCH_PAYROLL","The PREPARE_BRANCH_PAYROLL capability",...commonWrong),
    q(29,"Đề xuất PENDING có phải kỳ đã duyệt không?","Is a PENDING proposal approved payroll?","Không","No",...commonWrong),
    q(30,"Thao tác ghi payroll phụ thuộc gì?","What gates payroll writes?","Feature PAYROLL của gói","The plan's PAYROLL feature",...commonWrong),
  ]),

  chapter("accountant-my-payslip", ui("Phiếu lương cá nhân và bảo mật", "Personal payslip and privacy"), [
    lesson("accountant-my-payslip", ui("Xem và tải phiếu lương của mình", "View and download my payslip"), "/admin/my-payslip", [
      "ACCOUNTANT cũng là nhân viên nên có màn My Payslip riêng. Đây là nơi xem thu nhập của chính mình, tách khỏi Payroll dùng để quản lý lương của tenant. Danh sách chỉ công bố các kỳ phù hợp; dữ liệu người khác không được mở từ màn tự phục vụ.",
      "Mở đúng tháng và đối chiếu lương cơ bản, phụ cấp, hoa hồng, thưởng, điều chỉnh, khấu trừ, tổng thu nhập và thực nhận. APPROVED nghĩa số liệu đã duyệt nhưng chưa khẳng định tiền đã chuyển; PAID mới ghi nhận đã trả.",
      "- Mở My Payslip thay vì Payroll tổng.\n- Chọn đúng kỳ và đọc trạng thái.\n- Đối chiếu từng dòng với tổng gross/net.\n- Tải PDF khi thật sự cần.\n- Báo sai lệch bằng kỳ lương và tên khoản cụ thể.",
      "Phiếu lương là dữ liệu riêng tư. Không gửi vào nhóm chat, không mở của người khác và không để file trên máy dùng chung. Sau khi tải trên thiết bị công cộng, xóa file và đăng xuất.",
    ], [
      "ACCOUNTANT is also an employee and has a separate My Payslip screen. It shows the signed-in user's income and is distinct from tenant payroll management. Self-service does not expose another person's payslip.",
      "Open the correct month and reconcile base pay, allowance, commission, bonus, adjustment, deduction, gross, and net. APPROVED means figures were approved; PAID records payment.",
      "- Use My Payslip rather than master Payroll.\n- Select the period and read status.\n- Reconcile each item and gross/net.\n- Download PDF only when needed.\n- Report the period and item for a discrepancy.",
      "Payslips are private. Do not share them, access another person's record, or leave a file on a shared device. Delete it and sign out after public-device use.",
    ])
  ], [
    q(31,"ACCOUNTANT xem phiếu lương cá nhân ở đâu?","Where does ACCOUNTANT view a personal payslip?","/admin/my-payslip","Admin Web at /admin/my-payslip",...commonWrong),
    q(32,"APPROVED có nghĩa đã trả chưa?","Does APPROVED mean paid?","Chưa, PAID mới xác nhận","No, PAID confirms payment",...commonWrong),
    q(33,"My Payslip có xem phiếu người khác không?","Can My Payslip show another person's record?","Không","No",...commonWrong),
    q(34,"Khi thấy sai lệch cần báo gì?","What identifies a payslip discrepancy?","Kỳ lương và tên khoản","The payroll period and item",...commonWrong),
    q(35,"PDF phiếu lương là dữ liệu gì?","What kind of data is a payslip PDF?","Dữ liệu riêng tư","Private data",...commonWrong),
    q(36,"Dùng máy chung sau khi tải PDF cần làm gì?","What follows a shared-device download?","Xóa file và đăng xuất","Delete the file and sign out",...commonWrong),
  ]),
];

export function currentAccountantCourse(course) {
  return {
    ...course,
    title: ui("Kế toán vận hành thu tiền, hóa đơn và bảng lương", "Collection, invoice, and payroll operations"),
    summary: ui("Đối chiếu khoản phải thu, giao dịch, VAT và payroll đúng phạm vi.", "Reconcile receivables, transactions, VAT, and payroll within permission."),
    description: ui("Khóa ACCOUNTANT tenant về Hub Thu tiền, hóa đơn/VAT, subscription, payroll root/chi nhánh và phiếu lương cá nhân; không trộn với SYSTEM_ACCOUNTANT.", "Tenant ACCOUNTANT training for collection, invoices/VAT, subscription, root/branch payroll, and personal payslips without mixing SYSTEM_ACCOUNTANT duties."),
    chapters,
  };
}
