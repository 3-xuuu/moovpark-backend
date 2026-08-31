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
    { slug: "reception-role-and-daily-rhythm", targetSec: 420 },
    { slug: "reception-students-and-parents", targetSec: 420 },
    { slug: "reception-registrations-and-payments", targetSec: 420 },
    { slug: "reception-moovpass-and-gate-issues", targetSec: 420 },
    { slug: "reception-inbox-and-parent-communication", targetSec: 420 },
    { slug: "reception-boundaries-and-escalation", targetSec: 420 },
  ],
  academic: [
    { slug: "academic-role-and-content-tree", targetSec: 420 },
    { slug: "academic-programs-and-courses", targetSec: 420 },
    { slug: "academic-classes-and-scheduling", targetSec: 420 },
    { slug: "academic-teacher-assignment", targetSec: 420 },
    { slug: "academic-lessons-and-materials", targetSec: 420 },
    { slug: "academic-import-and-report-templates", targetSec: 420 },
    { slug: "academic-students-attendance-certificates-notifications", targetSec: 480 },
  ],
  sales: [
    { slug: "sales-scope-and-daily-rhythm", targetSec: 480 },
    { slug: "sales-inbox-to-registration", targetSec: 480 },
    { slug: "sales-lead-pipeline", targetSec: 540 },
    { slug: "sales-targets-ranking-and-sla", targetSec: 480 },
  ],
  accountant: [
    { slug: "accountant-tuition-and-moovpass-invoices", targetSec: 420 },
    { slug: "accountant-subscription-and-vat", targetSec: 360 },
    { slug: "accountant-root-payroll", targetSec: 540 },
  ],
  hr: [
    { slug: "hr-job-posts-and-channels", targetSec: 360 },
    { slug: "hr-candidates-interviews-and-handoff", targetSec: 480 },
    { slug: "hr-staff-management", targetSec: 420 },
  ],
  "gate-scanner": [
    { slug: "gate-scanner-correct-scan-flows", targetSec: 360 },
    { slug: "gate-scanner-failure-and-recovery", targetSec: 390 },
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
