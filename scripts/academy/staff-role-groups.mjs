// Nhóm course cho các role nhân viên: một chapter = một video 3-10 phút.
// Giữ ranh giới chapter để quiz ngay sau video luôn khớp nội dung.

export const STAFF_ROLE_GROUPS = {
  teacher: [
    { slug: "teacher-account-profile-and-scope", targetSec: 420 },
    { slug: "teacher-schedule-and-attendance", targetSec: 540 },
    { slug: "teacher-classes-and-session-content", targetSec: 540 },
    { slug: "teacher-assignments-and-grading", targetSec: 540 },
    { slug: "teacher-reports-and-family-contact", targetSec: 540 },
    { slug: "teacher-notifications-live-and-security", targetSec: 540 },
  ],
  reception: [
    { slug: "reception-daily-dashboard", targetSec: 240 },
    { slug: "reception-student-lookup", targetSec: 300 },
    { slug: "reception-registration-receivable", targetSec: 300 },
    { slug: "reception-transactions", targetSec: 300 },
    { slug: "reception-moovpass-topup", targetSec: 300 },
    { slug: "reception-scan-troubleshooting", targetSec: 300 },
    { slug: "reception-public-inbox", targetSec: 300 },
    { slug: "reception-handoff-payslip", targetSec: 240 },
  ],
  academic: [
    { slug: "academic-dashboard-scope", targetSec: 300 },
    { slug: "academic-content-management", targetSec: 300 },
    { slug: "academic-classes-schedules", targetSec: 300 },
    { slug: "academic-teacher-pool", targetSec: 330 },
    { slug: "academic-students-import", targetSec: 300 },
    { slug: "academic-attendance-quality", targetSec: 300 },
    { slug: "academic-reports-approval", targetSec: 330 },
    { slug: "academic-reviews-certificates-notifications", targetSec: 330 },
    { slug: "academic-handoff-payslip", targetSec: 300 },
  ],
  sales: [
    { slug: "sales-scope-and-daily-rhythm", targetSec: 240 },
    { slug: "sales-inbox-to-registration", targetSec: 240 },
    { slug: "sales-lead-pipeline", targetSec: 300 },
    { slug: "sales-conversion-and-handoff", targetSec: 240 },
    { slug: "sales-priorities-and-self-service", targetSec: 240 },
  ],
  accountant: [
    { slug: "accountant-receivables", targetSec: 240 },
    { slug: "accountant-transactions", targetSec: 300 },
    { slug: "accountant-invoices-and-vat", targetSec: 240 },
    { slug: "accountant-subscription", targetSec: 240 },
    { slug: "accountant-payroll-root-and-branch", targetSec: 600 },
    { slug: "accountant-my-payslip", targetSec: 240 },
  ],
  hr: [
    { slug: "hr-job-posts-channels", targetSec: 330 },
    { slug: "hr-candidates-interviews", targetSec: 330 },
    { slug: "hr-hire-category-account", targetSec: 360 },
    { slug: "hr-teachers-staff", targetSec: 360 },
    { slug: "hr-payslip-privacy", targetSec: 330 },
  ],
  "gate-scanner": [
    { slug: "gate-scanner-correct-scan-flows", targetSec: 390 },
    { slug: "gate-scanner-failure-and-recovery", targetSec: 420 },
  ],
};

export const STAFF_ROLE_LABELS = {
  teacher: "TEACHER",
  reception: "RECEPTION",
  academic: "ACADEMIC",
  sales: "SALES",
  accountant: "ACCOUNTANT",
  hr: "HR",
  "gate-scanner": "GATE_SCANNER",
};
