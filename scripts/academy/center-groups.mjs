// Định nghĩa gộp bài CENTER: 24 bài gốc -> 7 video (mỗi video 3-10 phút).
// Dùng chung cho merge-center-lessons.mjs và build-center-video-script.mjs.
// chapterSlug -> danh sách video. Thiếu `lessons` nghĩa là gộp cả chương thành 1 video.

export const GROUPS = {
  "chain-model-center-and-branches": [
    {
      slug: "chain-model-and-branch-setup",
      practicePath: "/admin",
      targetSec: 480,
      // Khai `lessons` tường minh từ khi chương có thêm bài Cài đặt: gộp cả 5 bài
      // vào 1 video sẽ vượt 10 phút.
      lessons: [
        "why-you-dont-see-classes-menu",
        "center-profile-and-settings",
        "reading-the-chain-dashboard",
      ],
      // Bài đầu có mở Chi nhánh để chứng minh lớp học nằm ở tầng dưới.
      extraScreens: ["/admin/partners"],
      title: {
        vi: "Mô hình chuỗi và hồ sơ trung tâm",
        en: "Chain model and center profile",
        zh: "连锁模式与中心资料",
        th: "โมเดลเครือข่ายและข้อมูลศูนย์",
        id: "Model rantai dan profil pusat",
        ms: "Model rantaian dan profil pusat",
      },
    },
    {
      slug: "opening-branches-and-delegation",
      practicePath: "/admin/partners",
      targetSec: 330,
      lessons: ["opening-a-new-branch", "delegating-modules-to-branches"],
      title: {
        vi: "Mở chi nhánh và uỷ quyền",
        en: "Opening branches and delegating",
        zh: "开设分校与授权",
        th: "การเปิดสาขาและการมอบสิทธิ์",
        id: "Membuka cabang dan mendelegasikan",
        ms: "Membuka cawangan dan mewakilkan",
      },
    },
  ],
  "shared-resources-people-across-chain": [
    {
      slug: "teachers-students-and-import",
      practicePath: "/admin/students",
      targetSec: 330,
      lessons: ["teachers-and-students-belong-to-chain", "students-and-bulk-import"],
      title: {
        vi: "Giáo viên, học viên và nhập dữ liệu hàng loạt",
        en: "Teachers, students and bulk import",
        zh: "教师、学员与批量导入",
        th: "ครู นักเรียน และการนำเข้าจำนวนมาก",
        id: "Guru, siswa dan impor massal",
        ms: "Guru, pelajar dan import pukal",
      },
    },
    {
      slug: "people-staff-and-training",
      practicePath: "/admin/staff",
      targetSec: 420,
      lessons: ["six-staff-roles", "recruiting-via-moovpark-channel", "self-authored-training-materials"],
      title: {
        vi: "Nhân sự, tuyển dụng và đào tạo nội bộ",
        en: "Staff, recruitment and in-house training",
        zh: "人事、招聘与内部培训",
        th: "บุคลากร การสรรหา และการอบรมภายใน",
        id: "Kepegawaian, rekrutmen dan pelatihan internal",
        ms: "Kakitangan, pengambilan dan latihan dalaman",
      },
    },
  ],
  "attendance-and-moovpass-chainwide": [
    { slug: "attendance-and-moovpass", practicePath: "/admin/attendance", targetSec: 420 },
  ],
  "finance-and-subscription": [
    {
      slug: "collecting-money",
      practicePath: "/admin/bank-accounts",
      targetSec: 330,
      lessons: ["chain-bank-accounts", "online-payment-vs-bank-account"],
      title: {
        vi: "Nhận tiền: tài khoản ngân hàng và thanh toán online",
        en: "Getting paid: bank accounts and online payment",
        zh: "收款：银行账户与在线支付",
        th: "การรับเงิน: บัญชีธนาคารและการชำระเงินออนไลน์",
        id: "Menerima uang: rekening bank dan pembayaran online",
        ms: "Menerima wang: akaun bank dan pembayaran dalam talian",
      },
    },
    {
      slug: "invoices-and-revenue",
      practicePath: "/admin/invoices",
      targetSec: 330,
      lessons: ["two-types-of-invoices", "reading-chainwide-revenue"],
      title: {
        vi: "Hoá đơn và doanh thu toàn chuỗi",
        en: "Invoices and chain-wide revenue",
        zh: "发票与全连锁收入",
        th: "ใบแจ้งหนี้และรายได้ทั้งเครือข่าย",
        id: "Faktur dan pendapatan seluruh rantai",
        ms: "Invois dan hasil seluruh rantaian",
      },
    },
    {
      slug: "paying-out-and-plan",
      practicePath: "/admin/payroll",
      targetSec: 270,
      lessons: ["branch-payroll-preparation-and-root-approval", "limits-and-upgrades"],
      title: {
        vi: "Chi tiền: bảng lương và gói cước",
        en: "Paying out: payroll and subscription plan",
        zh: "支出：工资表与订阅套餐",
        th: "การจ่ายเงิน: บัญชีเงินเดือนและแพ็กเกจสมาชิก",
        id: "Pengeluaran: penggajian dan paket langganan",
        ms: "Pembayaran keluar: penggajian dan pakej langganan",
      },
    },
  ],
  "admissions-and-communications": [
    {
      slug: "admissions-and-communications",
      practicePath: "/admin/inbox",
      targetSec: 390,
      // Moov AI được nói trong lời thoại nhưng không là practicePath của bài nào
      // (bài "banner-and-moov-ai" trỏ /admin/banners) → khai thêm ở đây kẻo người
      // quay không biết phải mở màn nào.
      extraScreens: ["/admin/ai-assistant"],
    },
  ],
  "reports-certificates-and-reviews": [
    { slug: "reports-certificates-and-reviews", practicePath: "/admin/reports", targetSec: 330 },
  ],
};
