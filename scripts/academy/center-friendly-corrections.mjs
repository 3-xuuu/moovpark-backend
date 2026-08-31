const LANGS = new Set(["vi", "en", "zh", "th", "id", "ms"]);

const replacements = {
  vi: [
    [/uỷ quyền/g, "giao quyền"],
    [/Uỷ quyền/g, "Giao quyền"],
    [/ủy quyền/g, "giao quyền"],
    [/Ủy quyền/g, "Giao quyền"],
    [/slogan/g, "khẩu hiệu"],
    [/Slogan/g, "Khẩu hiệu"],
    [/KPI/g, "chỉ số công việc"],
  ],
  en: [
    [/CENTER users/g, "center-owner users"],
    [/CENTER account/g, "center-owner account"],
    [/root level/g, "main-center level"],
    [/root center's/g, "main center's"],
    [/root center/g, "main center"],
    [/main center center group/g, "center group"],
    [/root's/g, "main center's"],
    [/Root Accounting/g, "Main-center accounting"],
    [/Root/g, "Main center"],
    [/\broot\b/g, "main center"],
    [/tenant\/branch scope/g, "center-group and branch range"],
    [/tenant's/g, "center group's"],
    [/\btenant\b/g, "center group"],
    [/\bbackend\b/g, "system"],
    [/\bUI\b/g, "screen"],
    [/login account/g, "account you sign in with"],
    [/\bscope\b/g, "view range"],
    [/\bsource\b/g, "place it came from"],
    [/subscription invoice/g, "service-package invoice"],
    [/Subscription invoice/g, "Service-package invoice"],
    [/subscription purchase/g, "service-package purchase"],
    [/Subscription purchase/g, "Service-package purchase"],
    [/subscription plan/g, "service package"],
    [/Subscription plan/g, "Service package"],
    [/\bsubscription\b/g, "service package"],
    [/delegate to branches/g, "assign work to branches"],
    [/delegating to more branches/g, "assigning work to more branches"],
    [/delegating/g, "assigning work"],
    [/delegation area/g, "work area"],
    [/delegation/g, "assigned work"],
    [/Delegating capabilities to branches, piece by piece/g, "Assigning work to branches, one part at a time"],
    [/Delegating to more branches/g, "Assigning work to more branches"],
    [/delegated the Notifications area/g, "given responsibility for Notifications"],
    [/delegated Recruitment/g, "given responsibility for Recruitment"],
    [/\bdelegated\b/g, "assigned"],
    [/admissions funnel/g, "student-enquiry list"],
    [/\badmissions\b/g, "student intake"],
    [/\bnotifications\b/g, "messages"],
    [/\bfinance\b/g, "money"],
    [/\bfeedback\b/g, "reviews"],
    [/even a assigned branch/g, "even a branch given this work"],
    [/credential template/g, "certificate template"],
    [/credential/g, "certificate design"],
  ],
  zh: [
    [/CENTER 用户/g, "中心负责人"],
    [/root 层/g, "总中心层级"],
    [/root 的/g, "总中心的"],
    [/root/g, "总中心"],
    [/Root/g, "总中心"],
    [/租户\/分校范围/g, "中心集团与分校范围"],
    [/租户/g, "中心集团"],
    [/后端/g, "系统"],
    [/UI/g, "页面"],
    [/订阅套餐/g, "使用套餐"],
    [/订阅发票/g, "使用套餐发票"],
    [/订阅购买/g, "购买使用套餐"],
    [/套餐限额/g, "套餐可用数量"],
    [/授权/g, "分配工作"],
    [/权限/g, "可操作内容"],
    [/作用范围/g, "可查看范围"],
    [/范围/g, "可查看范围"],
    [/来源列/g, "来源信息"],
    [/来源/g, "来源信息"],
    [/可查看可查看范围/g, "可查看范围"],
    [/来源信息信息信息/g, "来源信息"],
    [/来源信息信息/g, "来源信息"],
    [/页面 限制/g, "页面限制"],
    [/可操作内容/g, "权限"],
    [/Banner/g, "横幅"],
  ],
  th: [
    [/ผู้ใช้ CENTER/g, "ผู้ดูแลศูนย์"],
    [/ระดับ root/g, "ระดับศูนย์หลัก"],
    [/root และสาขา/g, "ศูนย์หลักและสาขา"],
    [/ฝ่ายบัญชี root/g, "ฝ่ายบัญชีของศูนย์หลัก"],
    [/root/g, "ศูนย์หลัก"],
    [/tenant\/สาขา/g, "กลุ่มศูนย์และสาขา"],
    [/tenant/g, "กลุ่มศูนย์"],
    [/แบ็กเอนด์/g, "ระบบ"],
    [/UI/g, "หน้าจอ"],
    [/delegation/g, "การแบ่งงาน"],
    [/attendance/g, "การเข้าเรียน"],
    [/admissions/g, "การรับสมัครนักเรียน"],
    [/notifications/g, "การแจ้งเตือน"],
    [/reports/g, "รายงาน"],
    [/certificates/g, "ใบรับรอง"],
    [/feedback/g, "ข้อคิดเห็น"],
    [/finance/g, "การเงิน"],
    [/scope/g, "ขอบเขตที่เห็นได้"],
    [/source/g, "แหล่งที่มา"],
    [/แพ็กเกจสมาชิก/g, "แพ็กเกจการใช้งาน"],
  ],
  id: [
    [/pengguna CENTER/g, "pemilik pusat"],
    [/level root/g, "tingkat pusat utama"],
    [/kantor pusat/g, "pusat utama"],
    [/Kantor pusat/g, "Pusat utama"],
    [/Akuntansi root/g, "Akuntansi pusat utama"],
    [/Root/g, "Pusat utama"],
    [/\broot\b/g, "pusat utama"],
    [/tenant\/cabang/g, "kelompok pusat dan cabang"],
    [/\btenant\b/g, "kelompok pusat"],
    [/\bbackend\b/g, "sistem"],
    [/\bUI\b/g, "layar"],
    [/cakupannya sendiri/g, "wilayah datanya sendiri"],
    [/cakupan/g, "wilayah data"],
    [/paket langganan/g, "paket layanan"],
    [/faktur langganan/g, "faktur paket layanan"],
    [/pembelian langganan/g, "pembelian paket layanan"],
    [/\blangganan\b/g, "paket layanan"],
    [/mendelegasikan/g, "membagi tugas"],
    [/Mendelegasikan/g, "Membagi tugas"],
    [/delegasi/g, "pembagian tugas"],
    [/didelegasikan/g, "diberi tugas"],
    [/Membagi tugas wewenang ke cabang secara bertahap/g, "Membagi tugas ke cabang secara bertahap"],
    [/membuka wewenang/g, "membuka bagian kerja"],
    [/dipembagian tugaskan/g, "diberi tugas"],
    [/\battendance\b/g, "kehadiran"],
    [/\bfinance\b/g, "keuangan"],
    [/\badmissions\b/g, "penerimaan siswa"],
    [/\bnotifications\b/g, "notifikasi"],
    [/\breports\b/g, "laporan"],
    [/\bcertificates\b/g, "sertifikat"],
    [/\bfeedback\b/g, "masukan"],
  ],
  ms: [
    [/pengguna CENTER/g, "pemilik pusat"],
    [/tahap root/g, "peringkat pusat utama"],
    [/Perakaunan root/g, "Perakaunan pusat utama"],
    [/Root/g, "Pusat utama"],
    [/\broot\b/g, "pusat utama"],
    [/tenant\/cawangan/g, "kumpulan pusat dan cawangan"],
    [/\btenant\b/g, "kumpulan pusat"],
    [/bahagian belakang/g, "sistem"],
    [/\bbackend\b/g, "sistem"],
    [/\bUI\b/g, "skrin"],
    [/Skop/g, "Lingkungan"],
    [/skop/g, "lingkungan"],
    [/pakej langganan/g, "pakej perkhidmatan"],
    [/pakej perkhidmatan pakej/g, "pakej perkhidmatan"],
    [/invois langganan/g, "invois pakej perkhidmatan"],
    [/pembelian langganan/g, "pembelian pakej perkhidmatan"],
    [/\blangganan\b/g, "pakej perkhidmatan"],
    [/delegation/g, "pembahagian tugas"],
    [/mewakilkan/g, "membahagi tugas"],
    [/Mewakilkan/g, "Membahagi tugas"],
    [/pewakilan/g, "pembahagian tugas"],
    [/diwakilkan/g, "diberi tugas"],
    [/Membahagi tugas keupayaan kepada cawangan sedikit demi sedikit/g, "Membahagi tugas kepada cawangan sedikit demi sedikit"],
    [/membuka keupayaan/g, "membuka bahagian kerja"],
    [/keupayaan untuk memadankan/g, "cara untuk memadankan bayaran"],
    [/keupayaan melihat/g, "cara melihat"],
    [/keupayaan dan lingkungan/g, "hak kerja dan lingkungan"],
    [/templat kelayakan/g, "templat sijil"],
    [/kelayakan mereka sendiri/g, "sijil mereka sendiri"],
    [/mereka bentuk kelayakan sendiri/g, "mereka bentuk sijil sendiri"],
    [/Sijil ialah kelayakan pusat/g, "Sijil ialah bukti belajar daripada pusat"],
    [/\battendance\b/g, "kehadiran"],
    [/\bfinance\b/g, "kewangan"],
    [/\badmissions\b/g, "kemasukan pelajar"],
    [/\bnotifications\b/g, "pemberitahuan"],
    [/\breports\b/g, "laporan"],
    [/\bcertificates\b/g, "sijil"],
    [/\bfeedback\b/g, "maklum balas"],
  ],
};

function getLang(path) {
  for (let i = path.length - 1; i >= 0; i -= 1) {
    if (LANGS.has(path[i])) return path[i];
  }
  return null;
}

function shouldSkip(path) {
  const key = path.at(-1);
  return key === "slug" || key === "practicePath" || key === "role";
}

function polishString(value, lang) {
  let out = value;
  for (const [pattern, replacement] of replacements[lang] ?? []) {
    out = out.replace(pattern, replacement);
  }
  if (lang === "zh") {
    out = out
      .replace(/(?:可查看)+范围/g, "可查看范围")
      .replace(/(?:来源信息)+/g, "来源信息");
  }
  if (lang === "en") {
    out = out.replace(/main center center group/g, "center group");
  }
  if (lang === "ms") {
    out = out.replace(/pakej perkhidmatan pakej/g, "pakej perkhidmatan");
  }
  return out;
}

function walk(value, path = []) {
  if (Array.isArray(value)) {
    return value.map((item, index) => walk(item, [...path, String(index)]));
  }
  if (value && typeof value === "object") {
    return Object.fromEntries(
      Object.entries(value).map(([key, item]) => [key, walk(item, [...path, key])]),
    );
  }
  if (typeof value === "string" && !shouldSkip(path)) {
    const lang = getLang(path);
    return lang ? polishString(value, lang) : value;
  }
  return value;
}

export function buildCenterFriendlyCourse(source) {
  const course = walk(source);

  course.summary.vi =
    "Nắm cách điều hành trung tâm trên MoovPark bằng ngôn ngữ dễ hiểu: mở chi nhánh, giao quyền cho đúng người, theo dõi vận hành, tiền bạc, tuyển sinh, báo cáo và chất lượng toàn chuỗi.";
  course.summary.en =
    "Learn how to run a center chain in plain language: branches, shared people, attendance, money, student enquiries, reports, certificates, and quality reviews.";
  course.summary.zh =
    "用容易理解的方式学习管理中心连锁：分校、共享人员、考勤、收支、招生咨询、报表、证书和质量评价。";
  course.summary.th =
    "เรียนรู้การดูแลเครือข่ายศูนย์ด้วยภาษาที่เข้าใจง่าย: สาขา บุคลากรร่วม การเข้าเรียน การเงิน คำถามจากผู้สนใจ รายงาน ใบรับรอง และคุณภาพ";
  course.summary.id =
    "Belajar menjalankan rantai pusat dengan bahasa sederhana: cabang, data orang bersama, kehadiran, uang, calon siswa, laporan, sertifikat, dan mutu layanan.";
  course.summary.ms =
    "Belajar mengurus rantaian pusat dengan bahasa mudah: cawangan, rekod orang bersama, kehadiran, wang, pertanyaan bakal pelajar, laporan, sijil dan mutu perkhidmatan.";

  course.description.vi =
    "Khoá này dành cho chủ trung tâm hoặc quản lý chuỗi. Mỗi bài nói rõ nên mở màn hình nào, cần kiểm thông tin gì, thao tác ra sao và lỗi nào dễ gặp. Các tính năng như MoovPass, Hộp tin nhắn, trang giới thiệu trung tâm hoặc Moov AI chỉ hiện khi tài khoản/gói sử dụng của trung tâm được bật.";
  course.description.en =
    "This course helps center owners manage MoovPark without technical wording: opening branches, assigning work, shared teacher and student records, attendance, MoovPass, money, student enquiries, messages, reports, certificates, and quality reviews.";
  course.description.zh =
    "本课程帮助中心负责人不用技术词也能管理 MoovPark：开设分校、分配工作、维护教师与学员资料、查看考勤与 MoovPass、处理收支、招生咨询、通知、报表、证书和质量评价。";
  course.description.th =
    "คอร์สนี้ช่วยเจ้าของศูนย์ใช้ MoovPark โดยไม่ต้องเข้าใจศัพท์เทคนิค: เปิดสาขา แบ่งงาน ดูข้อมูลครูและนักเรียน การเข้าเรียน MoovPass การเงิน คำถามจากผู้สนใจ การแจ้งเตือน รายงาน ใบรับรอง และคุณภาพ";
  course.description.id =
    "Kursus ini membantu pemilik pusat memakai MoovPark tanpa istilah teknis: membuka cabang, membagi tugas, mengelola data guru dan siswa, kehadiran, MoovPass, uang, calon siswa, notifikasi, laporan, sertifikat, dan mutu layanan.";
  course.description.ms =
    "Kursus ini membantu pemilik pusat menggunakan MoovPark tanpa istilah teknikal: membuka cawangan, membahagi tugas, mengurus rekod guru dan pelajar, kehadiran, MoovPass, wang, bakal pelajar, pemberitahuan, laporan, sijil dan mutu perkhidmatan.";

  return course;
}
