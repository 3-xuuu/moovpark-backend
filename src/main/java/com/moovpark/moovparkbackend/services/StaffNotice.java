package com.moovpark.moovparkbackend.services;

/**
 * Các loại thông báo hệ thống gửi cho nhân viên trường, kèm tiêu đề đã dịch.
 *
 * <p>WHY là enum chứ không phải chuỗi truyền vào: tiêu đề trước đây được viết thẳng
 * tiếng Việt tại chỗ gọi ({@code "Bạn có lead mới"}). Sản phẩm chạy ở SG/TH/ID/MY/CN,
 * nên mỗi chuỗi hard-code là một dòng tiếng Việt hiện trên màn hình người không đọc
 * được nó. Gom vào đây thì tầng nghiệp vụ chỉ nói "chuyện gì vừa xảy ra", còn việc
 * diễn đạt thuộc về tầng thông báo.</p>
 *
 * <p>Không dùng {@code MessageSource}: catalog tĩnh khớp cách các thông báo khác của
 * hệ thống đang làm (xem {@code liveStartedTitle}), và số chuỗi ở đây đếm trên đầu
 * ngón tay. Thêm một cơ chế i18n thứ hai cho vài dòng chữ là đắt hơn giá trị.</p>
 */
public enum StaffNotice {

    /** Lead vừa được giao đích danh cho người nhận. */
    LEAD_ASSIGNED,

    /** Lead từ form/fanpage rơi vào phễu, chưa ai nhận. */
    LEAD_UNCLAIMED,

    /** Phụ huynh đã có lead quay lại qua một kênh khác (A1-01); subject = tên phụ huynh. */
    LEAD_RETURNED,

    /** Yêu cầu quyền dữ liệu của phụ huynh sắp hoặc đã quá hạn xử lý (A13-03); subject = số yêu cầu. */
    DATA_REQUEST_DUE,

    /** Khách chat AI cần người thật tư vấn (đòi gặp nhân viên / AI không trả lời được). subject = lý do. */
    AI_HANDOFF,

    /** Kỳ lương đã chi — phiếu lương của người nhận đã sẵn sàng. subject = "MM/yyyy". */
    PAYSLIP_READY,

    /** Kế toán đã khoá kỳ, chờ chủ trường duyệt chi. subject = "MM/yyyy". */
    PAYROLL_LOCKED,

    /** Chủ trường đã duyệt chi, kế toán có thể chuyển tiền. subject = "MM/yyyy". */
    PAYROLL_APPROVED,

    /** Batch churn tuần đã tạo snapshot mới cần quản lý/học vụ xem. */
    CHURN_RISK_READY,

    /** Low-rating or sensitive negative feedback needs same-day attention. */
    SATISFACTION_ALERT,

    /** Five-bullet Monday summary from deterministic executive metrics. */
    EXECUTIVE_WEEKLY_SUMMARY,

    /** Phụ huynh / sales gửi đơn đăng ký lớp mới, chờ duyệt. subject = "học viên — lớp". */
    REGISTRATION_SUBMITTED,

    /** Tiền đã vào cổng nhưng không áp được vào đơn — kế toán cần xử lý. subject = mô tả khoản tiền. */
    PAYMENT_UNAPPLIED,

    /** Bảo lưu sắp hết hạn hoặc đã quá hạn mà học viên chưa quay lại. subject = "học viên — lớp". */
    FREEZE_ENDING,

    /** Số buổi trên thẻ lệch sổ buổi học — cần kiểm tra. subject = số thẻ lệch. */
    SESSION_BALANCE_MISMATCH,

    /** Lớp theo khoá đã qua ngày kết thúc, cần rà soát chuyên cần và chốt kết quả. subject = tên lớp. */
    CLASS_END_REVIEW,

    /** Phụ huynh trả lời khảo sát cuối khoá là sẽ / có thể học tiếp — cần gọi lại để chốt. subject = "học viên — lớp". */
    RENEWAL_FOLLOW_UP,

    /** Cam kết đầu ra sắp hết hạn nộp kết quả mà chưa có kết quả. subject = "học viên — lớp". */
    GUARANTEE_DUE,

    /** Giáo viên được giao chấm một môn trong học bạ kỳ của một lớp. subject = "lớp — môn". */
    REPORT_PART_ASSIGNED,

    /** Học bạ kỳ bị trả lại để sửa; giáo viên chủ nhiệm và giáo viên môn đều được báo. subject = "học viên — lớp". */
    REPORT_RETURNED,

    /** Món bán bằng điểm chạm ngưỡng sắp hết (hoặc đã hết) hàng. subject = "tên món (số còn lại)". */
    POINT_STOCK_LOW,

    /** Thu ngân / lễ tân xin huỷ đơn điểm quá 15 phút, chờ quản lý duyệt. subject = "số biên nhận — lý do". */
    POINT_VOID_REQUESTED,

    /** Yêu cầu huỷ đơn điểm của bạn đã được duyệt (điểm + kho đã hoàn). subject = số biên nhận. */
    POINT_VOID_APPROVED,

    /** Yêu cầu huỷ đơn điểm của bạn bị từ chối. subject = "số biên nhận — ghi chú". */
    POINT_VOID_REJECTED,

    /** Giáo viên trả theo buổi xin nhận lương sớm, chờ trung tâm chuyển khoản. subject = "giáo viên — số tiền". */
    PAY_ADVANCE_REQUESTED,

    /** Bản dịch bị người duyệt từ chối. subject = "nội dung — lý do". */
    TRANSLATION_REJECTED;

    /** Tiêu đề theo ngôn ngữ nguồn của tenant. Ngôn ngữ lạ → tiếng Anh. */
    public String title(String lang) {
        return switch (this) {
            case LEAD_ASSIGNED -> switch (safe(lang)) {
                case "vi" -> "Bạn có lead mới";
                case "th" -> "คุณมีลูกค้ามุ่งหวังรายใหม่";
                case "id" -> "Anda punya prospek baru";
                case "ms" -> "Anda ada prospek baharu";
                case "zh" -> "您有新的意向客户";
                default -> "You have a new lead";
            };
            case LEAD_UNCLAIMED -> switch (safe(lang)) {
                case "vi" -> "Lead mới chưa có người nhận";
                case "th" -> "มีลูกค้ามุ่งหวังรายใหม่ที่ยังไม่มีผู้รับผิดชอบ";
                case "id" -> "Prospek baru belum ada penanggung jawab";
                case "ms" -> "Prospek baharu belum ada penyelia";
                case "zh" -> "有新的意向客户尚未分配";
                default -> "New lead waiting to be claimed";
            };
            case LEAD_RETURNED -> switch (safe(lang)) {
                case "vi" -> "Phụ huynh đã có lead vừa liên hệ lại";
                case "th" -> "ผู้ปกครองที่มีอยู่ในระบบติดต่อกลับมาอีกครั้ง";
                case "id" -> "Orang tua yang sudah ada kembali menghubungi";
                case "ms" -> "Ibu bapa sedia ada menghubungi semula";
                case "zh" -> "已有意向客户再次联系";
                case "fr" -> "Un parent déjà en contact vous a recontacté";
                case "es" -> "Una familia ya registrada ha vuelto a contactar";
                default -> "An existing lead got in touch again";
            };
            case DATA_REQUEST_DUE -> switch (safe(lang)) {
                case "vi" -> "Có yêu cầu xoá dữ liệu của phụ huynh sắp hoặc đã quá hạn xử lý";
                case "th" -> "มีคำขอลบข้อมูลของผู้ปกครองที่ใกล้ครบหรือเกินกำหนดดำเนินการ";
                case "id" -> "Ada permintaan penghapusan data orang tua yang hampir atau sudah lewat batas waktu";
                case "ms" -> "Ada permintaan pemadaman data ibu bapa yang hampir atau telah melepasi tarikh akhir";
                case "zh" -> "有家长的数据删除请求即将或已经超过处理期限";
                case "fr" -> "Une demande de suppression de données d'un parent approche ou dépasse son délai";
                case "es" -> "Una solicitud de eliminación de datos de una familia está por vencer o ya venció";
                default -> "A parent's data deletion request is due or overdue";
            };
            case AI_HANDOFF -> switch (safe(lang)) {
                case "vi" -> "Khách chat AI cần tư vấn trực tiếp";
                case "th" -> "ลูกค้าจากแชท AI ต้องการคุยกับเจ้าหน้าที่";
                case "id" -> "Pengunjung chat AI ingin bicara dengan staf";
                case "ms" -> "Pelawat sembang AI mahu bercakap dengan kakitangan";
                case "zh" -> "AI 聊天访客需要人工咨询";
                default -> "AI chat visitor needs a human";
            };
            case PAYSLIP_READY -> switch (safe(lang)) {
                case "vi" -> "Phiếu lương của bạn đã có";
                case "th" -> "สลิปเงินเดือนของคุณพร้อมแล้ว";
                case "id" -> "Slip gaji Anda sudah tersedia";
                case "ms" -> "Slip gaji anda sudah tersedia";
                case "zh" -> "您的工资单已生成";
                case "fr" -> "Votre bulletin de paie est disponible";
                case "es" -> "Tu recibo de nómina está disponible";
                default -> "Your payslip is ready";
            };
            case PAYROLL_LOCKED -> switch (safe(lang)) {
                case "vi" -> "Kỳ lương đã khoá, chờ bạn duyệt chi";
                case "th" -> "งวดเงินเดือนถูกล็อกแล้ว รอการอนุมัติจ่าย";
                case "id" -> "Periode gaji dikunci, menunggu persetujuan Anda";
                case "ms" -> "Tempoh gaji dikunci, menunggu kelulusan anda";
                case "zh" -> "薪资周期已锁定，等待您审批";
                case "fr" -> "Période de paie verrouillée, en attente de votre approbation";
                case "es" -> "Periodo de nómina bloqueado, pendiente de tu aprobación";
                default -> "Payroll period locked, awaiting your approval";
            };
            case PAYROLL_APPROVED -> switch (safe(lang)) {
                case "vi" -> "Kỳ lương đã được duyệt chi";
                case "th" -> "งวดเงินเดือนได้รับอนุมัติจ่ายแล้ว";
                case "id" -> "Periode gaji telah disetujui untuk dibayar";
                case "ms" -> "Tempoh gaji telah diluluskan untuk bayaran";
                case "zh" -> "薪资周期已审批，可以发放";
                case "fr" -> "Période de paie approuvée pour paiement";
                case "es" -> "Periodo de nómina aprobado para pago";
                default -> "Payroll period approved for payout";
            };
            case CHURN_RISK_READY -> switch (safe(lang)) {
                case "vi" -> "Có học viên cần được quan tâm";
                case "th" -> "มีนักเรียนที่ควรได้รับการดูแล";
                case "id" -> "Ada siswa yang perlu diperhatikan";
                case "ms" -> "Ada pelajar yang memerlukan perhatian";
                case "zh" -> "有学生需要关注";
                case "fr" -> "Des élèves nécessitent une attention";
                case "es" -> "Hay estudiantes que requieren atención";
                default -> "Students need attention";
            };
            case SATISFACTION_ALERT -> switch (safe(lang)) {
                case "vi" -> "Phản hồi cần được xử lý trong ngày";
                case "th" -> "ความคิดเห็นที่ต้องดำเนินการภายในวันนี้";
                case "id" -> "Umpan balik perlu ditangani hari ini";
                case "ms" -> "Maklum balas perlu ditangani hari ini";
                case "zh" -> "反馈需要今天处理";
                case "fr" -> "Un avis doit être traité aujourd'hui";
                case "es" -> "Un comentario requiere atención hoy";
                default -> "Feedback needs attention today";
            };
            case EXECUTIVE_WEEKLY_SUMMARY -> switch (safe(lang)) {
                case "vi" -> "Tóm tắt tuần của trung tâm";
                case "th" -> "สรุปรายสัปดาห์ของศูนย์";
                case "id" -> "Ringkasan mingguan pusat";
                case "ms" -> "Ringkasan mingguan pusat";
                case "zh" -> "中心每周摘要";
                case "fr" -> "Résumé hebdomadaire du centre";
                case "es" -> "Resumen semanal del centro";
                default -> "Center weekly summary";
            };
            case REGISTRATION_SUBMITTED -> switch (safe(lang)) {
                case "vi" -> "Có đơn đăng ký lớp mới";
                case "th" -> "มีคำขอลงทะเบียนเรียนใหม่";
                case "id" -> "Ada permintaan pendaftaran kelas baru";
                case "ms" -> "Ada permohonan pendaftaran kelas baharu";
                case "zh" -> "有新的报名申请";
                case "fr" -> "Nouvelle demande d'inscription";
                case "es" -> "Nueva solicitud de inscripción";
                default -> "New class registration request";
            };
            case PAYMENT_UNAPPLIED -> switch (safe(lang)) {
                case "vi" -> "Có khoản tiền đã nhận nhưng chưa áp được vào đơn";
                case "th" -> "มีเงินที่ได้รับแล้วแต่ยังจับคู่กับคำสั่งซื้อไม่ได้";
                case "id" -> "Ada pembayaran diterima yang belum bisa dicocokkan ke pesanan";
                case "ms" -> "Ada bayaran diterima yang belum dapat dipadankan dengan pesanan";
                case "zh" -> "有一笔已收款项无法匹配到订单";
                case "fr" -> "Un paiement reçu n'a pas pu être rattaché à une commande";
                case "es" -> "Se recibió un pago que no pudo asociarse a un pedido";
                default -> "A payment was received but could not be matched to an order";
            };
            case FREEZE_ENDING -> switch (safe(lang)) {
                case "vi" -> "Bảo lưu sắp hết hạn, cần liên hệ phụ huynh";
                case "th" -> "การสงวนสิทธิ์ใกล้หมดอายุ ต้องติดต่อผู้ปกครอง";
                case "id" -> "Masa cuti hampir berakhir, hubungi orang tua";
                case "ms" -> "Tempoh tangguh hampir tamat, hubungi ibu bapa";
                case "zh" -> "保留学籍即将到期，请联系家长";
                case "fr" -> "Le congé arrive à échéance, contactez les parents";
                case "es" -> "La reserva de plaza vence pronto, contacte a la familia";
                default -> "A hold is ending soon, contact the parent";
            };
            case CLASS_END_REVIEW -> switch (safe(lang)) {
                case "vi" -> "Có lớp đã kết thúc, cần chốt kết quả cuối khoá";
                case "th" -> "มีชั้นเรียนที่สิ้นสุดแล้ว ต้องยืนยันผลปลายคอร์ส";
                case "id" -> "Ada kelas yang telah berakhir, hasil akhir kursus perlu dikonfirmasi";
                case "ms" -> "Ada kelas yang telah tamat, keputusan akhir kursus perlu disahkan";
                case "zh" -> "有班级已结束，请确认结业结果";
                case "fr" -> "Une classe est terminée, les résultats de fin de cours sont à confirmer";
                case "es" -> "Hay una clase terminada, hay que confirmar los resultados finales";
                default -> "A class has ended, confirm the end-of-course results";
            };
            case RENEWAL_FOLLOW_UP -> switch (safe(lang)) {
                case "vi" -> "Phụ huynh muốn học tiếp, cần gọi lại để chốt";
                case "th" -> "ผู้ปกครองสนใจเรียนต่อ ต้องโทรติดตามเพื่อยืนยัน";
                case "id" -> "Orang tua ingin melanjutkan, hubungi kembali untuk memastikan";
                case "ms" -> "Ibu bapa mahu menyambung, hubungi semula untuk mengesahkan";
                case "zh" -> "家长有意续读，请回电确认";
                case "fr" -> "Des parents veulent continuer, rappelez-les pour confirmer";
                case "es" -> "Una familia quiere continuar, llámela para confirmar";
                default -> "A parent wants to continue, call back to confirm";
            };
            case GUARANTEE_DUE -> switch (safe(lang)) {
                case "vi" -> "Cam kết đầu ra sắp hết hạn nộp kết quả, cần ghi nhận";
                case "th" -> "การรับประกันผลลัพธ์ใกล้ครบกำหนดส่งผล ต้องบันทึกผลลัพธ์";
                case "id" -> "Jaminan hasil hampir melewati batas pengiriman hasil, perlu dicatat";
                case "ms" -> "Jaminan hasil hampir tamat tempoh penghantaran keputusan, perlu direkodkan";
                case "zh" -> "结果保障即将到提交期限，请登记成绩";
                case "fr" -> "Une garantie de résultat approche de sa date limite, enregistrez le résultat";
                case "es" -> "Una garantía de resultados se acerca a su plazo, registre el resultado";
                default -> "An outcome guarantee is near its result deadline, record the result";
            };
            case REPORT_PART_ASSIGNED -> switch (safe(lang)) {
                case "vi" -> "Bạn được giao chấm một môn trong học bạ kỳ";
                case "th" -> "คุณได้รับมอบหมายให้ประเมินรายวิชาในรายงานผลการเรียนประจำภาคเรียน";
                case "id" -> "Anda ditugaskan menilai satu mata pelajaran di rapor periode";
                case "ms" -> "Anda ditugaskan menilai satu subjek dalam laporan tempoh";
                case "zh" -> "您被指派评定学期成绩单中的一门科目";
                case "fr" -> "Vous devez noter une matière du bulletin de la période";
                case "es" -> "Se le asignó calificar una materia del boletín del periodo";
                default -> "You were assigned to grade a subject in the term report card";
            };
            case REPORT_RETURNED -> switch (safe(lang)) {
                case "vi" -> "Học bạ kỳ bị trả lại, cần sửa";
                case "th" -> "รายงานผลการเรียนถูกส่งกลับ ต้องแก้ไข";
                case "id" -> "Rapor periode dikembalikan, perlu diperbaiki";
                case "ms" -> "Laporan tempoh dipulangkan, perlu dibetulkan";
                case "zh" -> "学期成绩单已被退回，需要修改";
                case "fr" -> "Le bulletin de la période est renvoyé, à corriger";
                case "es" -> "El boletín del periodo fue devuelto, debe corregirse";
                default -> "The term report card was returned and needs changes";
            };
            case POINT_STOCK_LOW -> switch (safe(lang)) {
                case "vi" -> "Món sắp hết hàng ở quầy điểm";
                case "th" -> "สินค้าที่เคาน์เตอร์แต้มใกล้หมด";
                case "id" -> "Stok item di konter poin hampir habis";
                case "ms" -> "Stok item di kaunter mata hampir habis";
                case "zh" -> "积分柜台商品库存不足";
                case "fr" -> "Un article du comptoir de points est presque épuisé";
                case "es" -> "Un artículo del mostrador de puntos se está agotando";
                default -> "A points-counter item is running low";
            };
            case POINT_VOID_REQUESTED -> switch (safe(lang)) {
                case "vi" -> "Có yêu cầu huỷ đơn điểm chờ duyệt";
                case "th" -> "มีคำขอยกเลิกออเดอร์แต้มรออนุมัติ";
                case "id" -> "Ada permintaan pembatalan pesanan poin menunggu persetujuan";
                case "ms" -> "Ada permintaan pembatalan pesanan mata menunggu kelulusan";
                case "zh" -> "有积分订单作废申请待审批";
                case "fr" -> "Une demande d'annulation de commande de points attend votre validation";
                case "es" -> "Hay una solicitud de anulación de pedido de puntos pendiente";
                default -> "A points order void request awaits approval";
            };
            case POINT_VOID_APPROVED -> switch (safe(lang)) {
                case "vi" -> "Yêu cầu huỷ đơn điểm đã được duyệt";
                case "th" -> "คำขอยกเลิกออเดอร์แต้มได้รับการอนุมัติ";
                case "id" -> "Permintaan pembatalan pesanan poin disetujui";
                case "ms" -> "Permintaan pembatalan pesanan mata diluluskan";
                case "zh" -> "积分订单作废申请已通过";
                case "fr" -> "Votre demande d'annulation de commande de points est approuvée";
                case "es" -> "Tu solicitud de anulación de pedido de puntos fue aprobada";
                default -> "Your points order void request was approved";
            };
            case PAY_ADVANCE_REQUESTED -> switch (safe(lang)) {
                case "vi" -> "Giáo viên xin nhận lương sớm";
                case "th" -> "ครูขอรับค่าจ้างล่วงหน้า";
                case "id" -> "Guru meminta gaji lebih awal";
                case "ms" -> "Guru memohon gaji lebih awal";
                case "zh" -> "教师申请提前领取工资";
                case "fr" -> "Un enseignant demande à être payé en avance";
                case "es" -> "Un profesor solicita cobrar por adelantado";
                default -> "A teacher asked to be paid early";
            };
            case POINT_VOID_REJECTED -> switch (safe(lang)) {
                case "vi" -> "Yêu cầu huỷ đơn điểm bị từ chối";
                case "th" -> "คำขอยกเลิกออเดอร์แต้มถูกปฏิเสธ";
                case "id" -> "Permintaan pembatalan pesanan poin ditolak";
                case "ms" -> "Permintaan pembatalan pesanan mata ditolak";
                case "zh" -> "积分订单作废申请被拒绝";
                case "fr" -> "Votre demande d'annulation de commande de points est refusée";
                case "es" -> "Tu solicitud de anulación de pedido de puntos fue rechazada";
                default -> "Your points order void request was rejected";
            };
            case TRANSLATION_REJECTED -> switch (safe(lang)) {
                case "vi" -> "Bản dịch bị từ chối";
                case "th" -> "คำแปลถูกปฏิเสธ";
                case "id" -> "Terjemahan ditolak";
                case "ms" -> "Terjemahan ditolak";
                case "zh" -> "译文已被拒绝";
                case "fr" -> "Une traduction a été refusée";
                case "es" -> "Una traducción fue rechazada";
                default -> "A translation was rejected";
            };
            case SESSION_BALANCE_MISMATCH -> switch (safe(lang)) {
                case "vi" -> "Số buổi trên thẻ lệch với sổ buổi học, cần kiểm tra";
                case "th" -> "จำนวนคาบบนบัตรไม่ตรงกับสมุดบันทึกคาบเรียน ต้องตรวจสอบ";
                case "id" -> "Sisa sesi pada kartu tidak cocok dengan buku sesi, perlu diperiksa";
                case "ms" -> "Baki sesi pada kad tidak sepadan dengan lejar sesi, perlu disemak";
                case "zh" -> "卡上剩余课时与课时账簿不一致，请核查";
                case "fr" -> "Le solde de séances d'une carte ne correspond pas au registre, à vérifier";
                case "es" -> "El saldo de sesiones de una tarjeta no coincide con el registro, revisar";
                default -> "A pass's remaining sessions do not match the session ledger, please check";
            };
        };
    }

    /** Tên phụ huynh có thể rỗng (form public chỉ bắt buộc mỗi tên). */
    public String fallbackSubject(String lang) {
        return switch (safe(lang)) {
            case "vi" -> "Một phụ huynh mới";
            case "th" -> "ผู้ปกครองรายใหม่";
            case "id" -> "Orang tua baru";
            case "ms" -> "Ibu bapa baharu";
            case "zh" -> "一位新家长";
            default -> "A new parent";
        };
    }

    private static String safe(String lang) {
        return lang == null ? "" : lang.trim().toLowerCase();
    }
}
