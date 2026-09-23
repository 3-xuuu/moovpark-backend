// Định nghĩa gộp course PARTNER: 24 bài nguồn -> 8 video 3-10 phút.
// Mỗi group chỉ lấy bài trong cùng chapter để quiz cuối chương
// luôn kiểm tra đúng kiến thức vừa được dạy.

export const GROUPS = {
  "partner-branch-scope-and-delegation": [
    {
      slug: "partner-account-scope-and-delegation",
      practicePath: "/admin",
      screens: ["/admin", "/admin/settings", "/admin/translation-review"],
      targetSec: 330,
      title: {
        vi: "Tài khoản chi nhánh và phần việc được giao",
        en: "Branch account, scope, and delegation",
        zh: "分校账号、范围与授权",
        th: "บัญชีสาขา scope และ delegation",
        id: "Akun cabang, scope, dan delegasi",
        ms: "Akaun cawangan, skop dan delegasi",
      },
    },
  ],
  "partner-program-course-class-setup": [
    {
      slug: "partner-programs-and-courses",
      practicePath: "/admin/programs",
      screens: ["/admin/programs", "/admin/courses"],
      targetSec: 300,
      lessons: ["partner-build-program-structure", "partner-create-and-publish-course"],
      title: {
        vi: "Xây chương trình và khoá học",
        en: "Build programs and courses",
        zh: "创建项目与课程",
        th: "สร้างโปรแกรมและคอร์ส",
        id: "Membangun program dan kursus",
        ms: "Membina program dan kursus",
      },
    },
    {
      slug: "partner-classes-teachers-and-schedules",
      practicePath: "/admin/classes",
      screens: ["/admin/classes", "/admin/teacher-assignments", "/admin/schedules"],
      targetSec: 360,
      lessons: ["partner-open-class-and-assign-teacher", "partner-build-conflict-free-schedule"],
      title: {
        vi: "Mở lớp, phân công và xếp lịch",
        en: "Open classes, assign teachers, and schedule",
        zh: "开班、分配教师与排课",
        th: "เปิดชั้น มอบหมายครู และจัดตาราง",
        id: "Membuka kelas, menugaskan guru, dan menjadwalkan",
        ms: "Membuka kelas, menugaskan guru dan menjadualkan",
      },
    },
  ],
  "partner-registration-student-attendance": [
    {
      slug: "partner-registrations-students-attendance-and-events",
      practicePath: "/admin/registrations",
      screens: ["/admin/registrations", "/admin/tuition-plans", "/admin/students", "/admin/attendance", "/admin/inbox", "/admin/events"],
      targetSec: 420,
      title: {
        vi: "Đăng ký, học viên, điểm danh và sự kiện",
        en: "Registrations, students, attendance, and events",
        zh: "报名、学员、考勤与活动",
        th: "การสมัคร นักเรียน การเข้าเรียน และกิจกรรม",
        id: "Pendaftaran, siswa, kehadiran, dan acara",
        ms: "Pendaftaran, pelajar, kehadiran dan acara",
      },
    },
  ],
  "partner-revenue-invoices-and-payroll": [
    {
      slug: "partner-finance-and-reconciliation",
      practicePath: "/admin/revenue",
      screens: ["/admin/receivables", "/admin/transactions", "/admin/invoices", "/admin/revenue", "/admin/bank-accounts", "/admin/payment-provider", "/admin/payroll-prepare"],
      targetSec: 420,
      title: {
        vi: "Tài chính, đối soát và chuẩn bị lương nháp",
        en: "Finance, reconciliation, and payroll preparation",
        zh: "财务、对账与薪资准备",
        th: "การเงิน การกระทบยอด และการเตรียม payroll",
        id: "Keuangan, rekonsiliasi, dan persiapan payroll",
        ms: "Kewangan, rekonsiliasi dan penyediaan payroll",
      },
    },
  ],
  "partner-delegated-people-and-services": [
    {
      slug: "partner-delegated-people-and-services",
      practicePath: "/admin/staff",
      screens: ["/admin/staff", "/admin/recruitment", "/admin/moovpass", "/admin/notifications"],
      targetSec: 420,
      title: {
        vi: "Quản lý người và dịch vụ trong đúng phần việc",
        en: "Delegated people and services",
        zh: "授权的人员与服务",
        th: "บุคลากรและบริการที่ได้รับมอบสิทธิ์",
        id: "SDM dan layanan yang didelegasikan",
        ms: "Kakitangan dan perkhidmatan yang diwakilkan",
      },
    },
  ],
  "partner-quality-reports-certificates": [
    {
      slug: "partner-reviews-and-reports",
      practicePath: "/admin/reviews",
      screens: ["/admin/reviews", "/admin/reports"],
      targetSec: 240,
      lessons: ["partner-read-and-act-on-reviews", "partner-use-reports-when-delegated"],
      title: {
        vi: "Đánh giá và báo cáo chi nhánh",
        en: "Branch reviews and reports",
        zh: "分校评价与报表",
        th: "รีวิวและรายงานสาขา",
        id: "Ulasan dan laporan cabang",
        ms: "Ulasan dan laporan cawangan",
      },
    },
    {
      slug: "partner-certificates-and-month-end",
      practicePath: "/admin/certificates",
      screens: ["/admin/certificates", "/admin"],
      targetSec: 210,
      lessons: ["partner-issue-certificates-when-delegated", "partner-month-end-control-checklist"],
      title: {
        vi: "Chứng chỉ và kiểm soát cuối tháng",
        en: "Certificates and month-end control",
        zh: "证书与月末管控",
        th: "ใบรับรองและการควบคุมสิ้นเดือน",
        id: "Sertifikat dan kontrol akhir bulan",
        ms: "Sijil dan kawalan akhir bulan",
      },
    },
  ],
};
