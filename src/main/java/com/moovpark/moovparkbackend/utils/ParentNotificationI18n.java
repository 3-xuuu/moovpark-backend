package com.moovpark.moovparkbackend.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Catalog dịch cho các thông báo đẩy GỬI THẲNG TỚI PHỤ HUYNH (duyệt đơn, học phí
 * cần trả, nạp buổi, xác nhận chuyển khoản).
 *
 * <p>Cùng phong cách {@link PayrollI18n} / {@code SchoolReportI18n}: bảng hằng Java,
 * key type-safe qua enum, greppable, KHÔNG dùng MessageSource — thông báo được bắn từ
 * service (đôi khi trong listener/job) nên không có request scope để lấy locale, và
 * nội dung còn được PERSIST vào bảng notification nên phải chốt ngôn ngữ ngay lúc gửi.</p>
 *
 * <p><b>WHY phải có file này:</b> bảy chuỗi thông báo trước đây viết cứng tiếng Việt
 * ngay trong service. Từ khi luồng tự phục vụ mở cho phụ huynh và center quốc tế nối
 * được Stripe, phụ huynh Singapore/Pháp nhận push tiếng Việt — họ không đọc được, và
 * không có cách nào sửa ngoài đổi code.</p>
 *
 * <p>Ngôn ngữ lấy theo TENANT (xem {@code TenantLanguageService.uiLangFor}), không
 * theo từng phụ huynh: hệ chưa lưu ngôn ngữ ưa dùng của phụ huynh. Khi nào có cột đó
 * thì chỉ cần đổi chỗ truyền {@code lang} vào đây, catalog không phải sửa.</p>
 */
public final class ParentNotificationI18n {

    private ParentNotificationI18n() {}

    /**
     * Fallback khi lang không có bảng dịch — cùng lý do như {@link PayrollI18n}: rơi về
     * tiếng Anh tệ ít hơn rơi về tiếng Việt cho người không nói tiếng Việt.
     */
    private static final String FALLBACK = "en";

    public enum Key {
        /** Staff duyệt đơn đăng ký. */
        REG_APPROVED_TITLE, REG_APPROVED_BODY,
        /** Có khoản học phí chờ trả (đơn đăng ký hoặc phiếu thu). {0}=lớp, {1}=số tiền. */
        TUITION_DUE_TITLE, TUITION_DUE_BODY,
        /** Staff duyệt yêu cầu nạp buổi. {0}=số buổi, {1}=số tiền. */
        TOPUP_APPROVED_TITLE, TOPUP_APPROVED_BODY,
        TOPUP_REJECTED_TITLE,
        /** Staff đối chiếu ảnh chuyển khoản. */
        TRANSFER_CONFIRMED_TITLE, TRANSFER_CONFIRMED_BODY,
        TRANSFER_REJECTED_TITLE,
        /** Ví điểm W2: nạp điểm xong. {0}=số điểm cộng, {1}=tên đơn vị, {2}=tổng số dư, {3}=tên đơn vị. */
        POINTS_TOPUP_DONE_TITLE, POINTS_TOPUP_DONE_BODY,
        /** Ví điểm W3: trừ điểm tại quầy. {0}=số điểm, {1}=đơn vị, {2}=tên quầy, {3}=số dư, {4}=đơn vị. */
        POINTS_SPENT_TITLE, POINTS_SPENT_BODY,
        /** Ví điểm W5: điểm thưởng sắp hết hạn. {0}=số điểm, {1}=đơn vị, {2}=ngày hết hạn sớm nhất. */
        POINTS_BONUS_EXPIRING_TITLE, POINTS_BONUS_EXPIRING_BODY,
        /** Ví điểm W5b: quầy huỷ đơn. {0}=mã đơn, {1}=số điểm hoàn, {2}=đơn vị, {3}=số dư, {4}=đơn vị. */
        POINTS_VOIDED_TITLE, POINTS_VOIDED_BODY,
        /** W10: thay đổi ví do nhân viên / đóng ví. */
        POINTS_TOPUP_VOIDED_TITLE, POINTS_TOPUP_VOIDED_BODY,
        POINTS_ADJUSTED_TITLE, POINTS_ADJUSTED_BODY,
        POINTS_WALLET_LOCKED_TITLE, POINTS_WALLET_LOCKED_BODY,
        POINTS_WALLET_UNLOCKED_TITLE, POINTS_WALLET_UNLOCKED_BODY,
        POINTS_REFUNDED_TITLE, POINTS_REFUNDED_BODY,
        /** Ví điểm W6: thưởng học tập. ATTENDANCE: {0}=tên bé, {1}=tháng, {2}=điểm, {3}=đơn vị. HOMEWORK: {0}=tên bé, {1}=điểm, {2}=đơn vị. */
        POINTS_REWARD_TITLE, POINTS_REWARD_ATTENDANCE_BODY, POINTS_REWARD_HOMEWORK_BODY,
        /** W6: SCORE {0}=tên bé, {1}=điểm chấm, {2}=điểm thưởng, {3}=đơn vị. TEACHER {0}=bé, {1}=giáo viên, {2}=điểm, {3}=đơn vị, {4}=lý do. */
        POINTS_REWARD_SCORE_BODY, POINTS_REWARD_TEACHER_BODY,
        /** REPORT {0}=tên bé, {1}=% báo cáo, {2}=điểm thưởng, {3}=đơn vị. */
        POINTS_REWARD_REPORT_BODY,
        /** §7.17: điểm phúc lợi tháng của giáo viên. {0}=số điểm, {1}=đơn vị, {2}=tháng (MM/yyyy). */
        POINTS_STAFF_ALLOWANCE_TITLE, POINTS_STAFF_ALLOWANCE_BODY,
        /** Khảo sát cuối khóa (AI Insights §6.2 mục 6). {0}=tên lớp. */
        COURSE_SURVEY_TITLE, COURSE_SURVEY_BODY,
        /** Đơn bị từ chối. {0}=lớp, {1}=lý do trung tâm ghi. */
        REG_REJECTED_TITLE, REG_REJECTED_BODY,
        /** Đơn bị trung tâm huỷ (chờ tiền hoặc đã vào lớp). {0}=lớp, {1}=lý do. */
        REG_CANCELLED_TITLE, REG_CANCELLED_BODY,
        /** Đã thu đủ tiền, học viên vào lớp. {0}=lớp. */
        REG_ENROLLED_TITLE, REG_ENROLLED_BODY,
        /** Quá hạn giữ chỗ chưa trả tiền, chỗ đã nhả. {0}=lớp. */
        REG_EXPIRED_TITLE, REG_EXPIRED_BODY,
        /** Lớp đầy, đơn vào hàng chờ. {0}=lớp. */
        REG_WAITLISTED_TITLE, REG_WAITLISTED_BODY,
        /** Có chỗ trống, mời nhận. {0}=lớp, {1}=số giờ giữ chỗ. */
        REG_SEAT_OFFERED_TITLE, REG_SEAT_OFFERED_BODY,
        /** Không nhận chỗ kịp. {0}=lớp. */
        REG_OFFER_LAPSED_TITLE, REG_OFFER_LAPSED_BODY,
        /** Trung tâm huỷ lớp đã vào học. CLASS_CANCELLED_BODY {0}=lớp, {1}=lý do; _CREDIT_BODY thêm {2}=tín dụng học phí. */
        CLASS_CANCELLED_TITLE, CLASS_CANCELLED_BODY, CLASS_CANCELLED_CREDIT_BODY,
        /** Bảo lưu sắp hết hạn. {0}=lớp, {1}=ngày hết hạn. */
        FREEZE_ENDING_TITLE, FREEZE_ENDING_BODY,
        /** Bảo lưu. {0}=lớp, {1}=hạn bảo lưu, {2}=số buổi còn được giữ. */
        ENROLLMENT_FROZEN_TITLE, ENROLLMENT_FROZEN_BODY,
        /** Chuyển lớp. {0}=lớp cũ, {1}=lớp mới, {2}=số buổi chuyển sang. */
        ENROLLMENT_TRANSFERRED_TITLE, ENROLLMENT_TRANSFERRED_BODY,
        /** Bé được đón về (A9-01). {0}=tên bé, {1}=người đón, {2}=quan hệ, {3}=giờ. _UNLISTED: người đón ngoài danh sách. */
        PICKUP_RECORDED_TITLE, PICKUP_RECORDED_BODY, PICKUP_UNLISTED_TITLE, PICKUP_UNLISTED_BODY,
        /** Rút lớp. {0}=lớp, {1}=số buổi đã học, {2}=tổng số buổi; _CREDIT thêm {3}=số tiền. */
        ENROLLMENT_EXIT_TITLE, ENROLLMENT_EXIT_NO_REFUND_BODY, ENROLLMENT_EXIT_CREDIT_BODY, ENROLLMENT_EXIT_REFUNDED_BODY,
        /** Quyền học bù. {0}=lớp, {1}=ngày buổi nghỉ / bị huỷ, {2}=hạn dùng. */
        MAKEUP_GRANTED_TITLE, MAKEUP_GRANTED_BODY,
        /** Nhân viên đặt học bù hộ. {0}=lớp học bù, {1}=ngày, {2}=giờ. */
        MAKEUP_BOOKED_TITLE, MAKEUP_BOOKED_BODY,
        /** Quyền học bù sắp hết hạn mà chưa đặt. {0}=lớp, {1}=hạn dùng. */
        MAKEUP_EXPIRING_TITLE, MAKEUP_EXPIRING_BODY,
        /** Thay đổi buổi học do trung tâm (A6-02). CHANGED: {0}=lớp, {1}=ngày cũ, {2}=ngày mới, {3}=giờ bắt đầu, {4}=giờ kết thúc. */
        SCHEDULE_CHANGED_TITLE, SCHEDULE_CHANGED_BODY,
        /** Huỷ buổi. {0}=lớp, {1}=ngày; _MAKEUP thêm {2}=ngày buổi bù cả lớp, {3}=giờ. */
        SCHEDULE_CANCELLED_TITLE, SCHEDULE_CANCELLED_BODY, SCHEDULE_CANCELLED_MAKEUP_BODY,
        /** Giáo viên được giao / không còn phụ trách buổi. {0}=lớp, {1}=ngày, {2}=giờ. */
        SCHEDULE_TEACHER_ASSIGNED_BODY, SCHEDULE_TEACHER_REMOVED_BODY,
        /** Điểm danh buổi học (TC-B-12). {0}=tên bé, {1}=lớp, {2}=ngày. */
        ATTENDANCE_TITLE, ATTENDANCE_PRESENT_BODY, ATTENDANCE_ABSENT_BODY, ATTENDANCE_LATE_BODY,
        /** Đơn xin nghỉ (TC-B-14). {0}=tên bé, {1}=lớp, {2}=ngày; _REJECTED thêm {3}=lý do. */
        LEAVE_APPROVED_TITLE, LEAVE_APPROVED_BODY, LEAVE_REJECTED_TITLE, LEAVE_REJECTED_BODY,
        /** Lớp liên tục còn ít buổi. {0}=lớp, {1}=số buổi còn lại. */
        LOW_BALANCE_TITLE, LOW_BALANCE_BODY,
        /** Học nợ buổi (A3-01). Phụ huynh: {0}=số buổi nợ, {1}=lớp, {2}=nợ tối đa. Lễ tân: {0}=tên bé, {1}=lớp, {2}=số buổi nợ. */
        SESSION_DEBT_TITLE, SESSION_DEBT_BODY, SESSION_DEBT_STAFF_TITLE, SESSION_DEBT_STAFF_BODY,
        /** Phụ huynh chọn hoàn tiền khi lớp bị hủy — báo trung tâm. {0}=tên bé, {1}=lớp, {2}=số tiền cần hoàn. */
        CANCELLATION_REFUND_STAFF_TITLE, CANCELLATION_REFUND_STAFF_BODY,
        /** Chốt kết quả cuối khoá. {0}=lớp. */
        COURSE_RESULT_TITLE, COURSE_COMPLETED_BODY, COURSE_NOT_COMPLETED_BODY,
        /** Đề nghị tái tục. {0}=lớp mới, {1}=hạn giữ chỗ; _EXPIRED: {0}=lớp mới. */
        RENEWAL_OFFER_TITLE, RENEWAL_OFFER_BODY, RENEWAL_OFFER_EXPIRED_BODY,
        /** Chứng chỉ đã cấp. {0}=lớp / khoá, {1}=mã tra cứu. */
        CERTIFICATE_ISSUED_TITLE, CERTIFICATE_ISSUED_BODY,
        /**
         * Email cho LEAD (phụ huynh chưa có tài khoản) về kiểm tra đầu vào / học thử — xác nhận lúc đặt và nhắc trước giờ.
         * Học thử: {0}=lớp, {1}=ngày, {2}=giờ, {3}=trung tâm. Kiểm tra đầu vào: {0}=ngày, {1}=giờ, {2}=trung tâm.
         */
        ADMISSION_TRIAL_BOOKED_TITLE, ADMISSION_TRIAL_BOOKED_BODY, ADMISSION_TRIAL_REMINDER_TITLE, ADMISSION_TRIAL_REMINDER_BODY,
        ADMISSION_TEST_BOOKED_TITLE, ADMISSION_TEST_BOOKED_BODY, ADMISSION_TEST_REMINDER_TITLE, ADMISSION_TEST_REMINDER_BODY,
        /**
         * Cam kết đầu ra (L4). {0}=lớp; OPENED: {1}=hạn nộp kết quả; RETAKE: {1}=hạn dùng quyền học lại; DEADLINE: {1}=hạn nộp.
         */
        GUARANTEE_TITLE, GUARANTEE_OPENED_BODY, GUARANTEE_ACHIEVED_BODY, GUARANTEE_RETAKE_BODY,
        GUARANTEE_NOT_ELIGIBLE_BODY, GUARANTEE_DEADLINE_BODY,
        /** Nhắc xác nhận "Đã xem" học bạ (trung tâm bật REQUIRED). {0}=tên bé, {1}=kỳ. */
        REPORT_ACK_TITLE, REPORT_ACK_BODY
    }

    private static final Map<Key, String> VI = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);
    private static final Map<Key, String> ZH = new EnumMap<>(Key.class);
    private static final Map<Key, String> TH = new EnumMap<>(Key.class);
    private static final Map<Key, String> ID = new EnumMap<>(Key.class);
    private static final Map<Key, String> MS = new EnumMap<>(Key.class);
    private static final Map<Key, String> FR = new EnumMap<>(Key.class);
    private static final Map<Key, String> ES = new EnumMap<>(Key.class);

    private static final Map<String, Map<Key, String>> BY_LANG = Map.of(
            "vi", VI, "en", EN, "zh", ZH, "th", TH,
            "id", ID, "ms", MS, "fr", FR, "es", ES);

    private static void reg(Key k, String vi, String en, String zh, String th,
                            String id, String ms, String fr, String es) {
        VI.put(k, vi); EN.put(k, en); ZH.put(k, zh); TH.put(k, th);
        ID.put(k, id); MS.put(k, ms); FR.put(k, fr); ES.put(k, es);
    }

    static {
        reg(Key.RENEWAL_OFFER_TITLE,
                "Đề nghị học tiếp",
                "Invitation to continue",
                "续读邀请",
                "คำเชิญเรียนต่อ",
                "Undangan melanjutkan belajar",
                "Jemputan untuk menyambung belajar",
                "Invitation à poursuivre",
                "Invitación para continuar");
        reg(Key.RENEWAL_OFFER_BODY,
                "Trung tâm giữ chỗ cho bé ở lớp %s đến hết ngày %s. Mở ứng dụng để xác nhận đăng ký.",
                "The centre is holding a seat for your child in %s until %s. Open the app to confirm the registration.",
                "中心已为孩子在 %s 保留名额至 %s。请打开应用确认报名。",
                "ศูนย์กันที่นั่งให้บุตรหลานในชั้นเรียน %s ถึงวันที่ %s เปิดแอปเพื่อยืนยันการสมัคร",
                "Pusat menahan satu kursi untuk anak Anda di kelas %s sampai %s. Buka aplikasi untuk mengonfirmasi pendaftaran.",
                "Pusat menahan satu tempat untuk anak anda di kelas %s sehingga %s. Buka aplikasi untuk mengesahkan pendaftaran.",
                "Le centre réserve une place à votre enfant en %s jusqu’au %s. Ouvrez l’application pour confirmer l’inscription.",
                "El centro reserva una plaza para su hijo en %s hasta el %s. Abra la aplicación para confirmar la inscripción.");
        reg(Key.RENEWAL_OFFER_EXPIRED_BODY,
                "Chỗ giữ cho bé ở lớp %s đã hết hạn. Liên hệ trung tâm nếu bé vẫn muốn học tiếp.",
                "The seat held for your child in %s has expired. Contact the centre if your child still wants to continue.",
                "为孩子在 %s 保留的名额已过期。如仍想续读，请联系中心。",
                "ที่นั่งที่กันไว้ให้บุตรหลานในชั้นเรียน %s หมดอายุแล้ว หากยังต้องการเรียนต่อ กรุณาติดต่อศูนย์",
                "Kursus yang ditahan untuk anak Anda di kelas %s telah kedaluwarsa. Hubungi pusat jika anak masih ingin melanjutkan.",
                "Tempat yang ditahan untuk anak anda di kelas %s telah tamat tempoh. Hubungi pusat jika anak masih mahu menyambung.",
                "La place réservée à votre enfant en %s a expiré. Contactez le centre si votre enfant souhaite poursuivre.",
                "La plaza reservada para su hijo en %s ha caducado. Contacte con el centro si su hijo aún quiere continuar.");
        reg(Key.COURSE_RESULT_TITLE,
                "Kết quả khoá học",
                "Course result",
                "课程结果",
                "ผลการเรียนคอร์ส",
                "Hasil kursus",
                "Keputusan kursus",
                "Résultat du cours",
                "Resultado del curso");
        reg(Key.COURSE_COMPLETED_BODY,
                "Bé đã hoàn thành khoá học %s. Chúc mừng gia đình!",
                "Your child has completed the course %s. Congratulations!",
                "孩子已完成课程 %s。恭喜！",
                "บุตรหลานเรียนจบคอร์ส %s แล้ว ขอแสดงความยินดี!",
                "Anak Anda telah menyelesaikan kursus %s. Selamat!",
                "Anak anda telah menamatkan kursus %s. Tahniah!",
                "Votre enfant a terminé le cours %s. Félicitations !",
                "Su hijo ha completado el curso %s. ¡Felicidades!");
        reg(Key.COURSE_NOT_COMPLETED_BODY,
                "Khoá học %s đã kết thúc nhưng bé chưa đủ điều kiện hoàn thành. Vui lòng liên hệ trung tâm để được tư vấn bước tiếp theo.",
                "The course %s has ended but your child has not met the completion requirements. Please contact the centre to discuss next steps.",
                "课程 %s 已结束，但孩子尚未达到结业条件。请联系中心了解后续安排。",
                "คอร์ส %s สิ้นสุดแล้ว แต่บุตรหลานยังไม่ผ่านเกณฑ์การเรียนจบ กรุณาติดต่อศูนย์เพื่อปรึกษาขั้นตอนต่อไป",
                "Kursus %s telah berakhir tetapi anak Anda belum memenuhi syarat penyelesaian. Hubungi pusat untuk membahas langkah berikutnya.",
                "Kursus %s telah tamat tetapi anak anda belum memenuhi syarat penyelesaian. Hubungi pusat untuk membincangkan langkah seterusnya.",
                "Le cours %s est terminé mais votre enfant n’a pas atteint les critères de réussite. Contactez le centre pour discuter de la suite.",
                "El curso %s ha terminado pero su hijo no ha cumplido los requisitos de finalización. Contacte con el centro para ver los siguientes pasos.");
        reg(Key.CERTIFICATE_ISSUED_TITLE,
                "Chứng chỉ mới",
                "New certificate",
                "新证书",
                "ใบประกาศนียบัตรใหม่",
                "Sertifikat baru",
                "Sijil baharu",
                "Nouveau certificat",
                "Nuevo certificado");
        reg(Key.CERTIFICATE_ISSUED_BODY,
                "Bé đã được cấp chứng chỉ %s. Mã tra cứu: %s.",
                "Your child has received a certificate for %s. Verification code: %s.",
                "孩子已获得 %s 的证书。验证码：%s。",
                "บุตรหลานได้รับใบประกาศนียบัตร %s รหัสตรวจสอบ: %s",
                "Anak Anda menerima sertifikat %s. Kode verifikasi: %s.",
                "Anak anda menerima sijil %s. Kod pengesahan: %s.",
                "Votre enfant a reçu un certificat pour %s. Code de vérification : %s.",
                "Su hijo ha recibido un certificado de %s. Código de verificación: %s.");
        reg(Key.COURSE_SURVEY_TITLE,
                "Chia sẻ cảm nhận về khóa học",
                "Tell us about the course",
                "分享您对课程的感受",
                "บอกเราเกี่ยวกับคอร์สเรียน",
                "Ceritakan pendapat Anda tentang kursus",
                "Kongsi pendapat anda tentang kursus",
                "Donnez votre avis sur le cours",
                "Cuéntanos tu opinión del curso");
        reg(Key.COURSE_SURVEY_BODY,
                "Lớp %s vừa kết thúc. 3 câu hỏi ngắn, chưa tới 1 phút.",
                "Class %s has just finished. Three quick questions, under a minute.",
                "%s 班已结课。3 个简短问题，不到 1 分钟。",
                "คลาส %s เพิ่งจบลง ตอบ 3 คำถามสั้น ๆ ไม่ถึง 1 นาที",
                "Kelas %s baru saja selesai. Tiga pertanyaan singkat, kurang dari 1 menit.",
                "Kelas %s baru sahaja tamat. Tiga soalan ringkas, kurang daripada 1 minit.",
                "La classe %s vient de se terminer. Trois questions rapides, moins d'une minute.",
                "La clase %s acaba de terminar. Tres preguntas rápidas, menos de un minuto.");
        reg(Key.REG_APPROVED_TITLE,
                "Đơn đăng ký đã được duyệt",
                "Registration approved",
                "报名已通过",
                "ใบสมัครได้รับการอนุมัติแล้ว",
                "Pendaftaran disetujui",
                "Pendaftaran diluluskan",
                "Inscription validée",
                "Inscripción aprobada");
        reg(Key.REG_APPROVED_BODY,
                "Lớp %s đã nhận đăng ký. Trung tâm sẽ gửi học phí ngay sau đây.",
                "Class %s has accepted the registration. The centre will send the tuition shortly.",
                "%s 班已接受报名，中心稍后会发送学费信息。",
                "ชั้นเรียน %s รับสมัครแล้ว ทางศูนย์จะแจ้งค่าเล่าเรียนให้ทราบเร็ว ๆ นี้",
                "Kelas %s telah menerima pendaftaran. Pusat akan mengirim biaya segera.",
                "Kelas %s telah menerima pendaftaran. Pusat akan menghantar yuran sebentar lagi.",
                "La classe %s a accepté l'inscription. Le centre enverra les frais sous peu.",
                "La clase %s ha aceptado la inscripción. El centro enviará la matrícula en breve.");

        reg(Key.REG_REJECTED_TITLE,
                "Đơn đăng ký chưa được nhận",
                "Registration not accepted",
                "报名未被接受",
                "ใบสมัครไม่ได้รับการอนุมัติ",
                "Pendaftaran tidak diterima",
                "Pendaftaran tidak diterima",
                "Inscription refusée",
                "Inscripción no aceptada");
        reg(Key.REG_REJECTED_BODY,
                "Lớp %s không nhận đơn đăng ký. Lý do: %s",
                "Class %s could not accept the registration. Reason: %s",
                "%s 班无法接受报名。原因：%s",
                "ชั้นเรียน %s ไม่สามารถรับสมัครได้ เหตุผล: %s",
                "Kelas %s tidak dapat menerima pendaftaran. Alasan: %s",
                "Kelas %s tidak dapat menerima pendaftaran. Sebab: %s",
                "La classe %s n'a pas pu accepter l'inscription. Motif : %s",
                "La clase %s no pudo aceptar la inscripción. Motivo: %s");
        reg(Key.REG_CANCELLED_TITLE,
                "Đăng ký đã được huỷ",
                "Registration cancelled",
                "报名已取消",
                "ยกเลิกการลงทะเบียนแล้ว",
                "Pendaftaran dibatalkan",
                "Pendaftaran dibatalkan",
                "Inscription annulée",
                "Inscripción cancelada");
        reg(Key.REG_CANCELLED_BODY,
                "Đăng ký lớp %s đã được trung tâm huỷ. Lý do: %s",
                "The registration for class %s was cancelled by the centre. Reason: %s",
                "%s 班的报名已被中心取消。原因：%s",
                "ศูนย์ยกเลิกการลงทะเบียนชั้นเรียน %s เหตุผล: %s",
                "Pendaftaran kelas %s dibatalkan oleh pusat. Alasan: %s",
                "Pendaftaran kelas %s dibatalkan oleh pusat. Sebab: %s",
                "L'inscription à la classe %s a été annulée par le centre. Motif : %s",
                "La inscripción a la clase %s fue cancelada por el centro. Motivo: %s");
        reg(Key.CLASS_CANCELLED_TITLE,
                "Lớp học đã bị huỷ",
                "Class cancelled",
                "班级已取消",
                "ชั้นเรียนถูกยกเลิก",
                "Kelas dibatalkan",
                "Kelas dibatalkan",
                "Classe annulée",
                "Clase cancelada");
        reg(Key.CLASS_CANCELLED_BODY,
                "Trung tâm đã huỷ lớp %s. Lý do: %s. Nếu còn buổi đã đóng tiền, hãy mở trang chủ của ứng dụng để chọn chuyển lớp hoặc hoàn tiền.",
                "The centre has cancelled class %s. Reason: %s. If any paid sessions remain, open the app's home screen to choose a class transfer or a refund.",
                "中心已取消 %s 班。原因：%s。如仍有已付费课时，请在应用首页选择转班或退款。",
                "ศูนย์ยกเลิกชั้นเรียน %s เหตุผล: %s. หากยังมีคาบที่ชำระเงินแล้ว โปรดเปิดหน้าแรกของแอปเพื่อเลือกย้ายชั้นเรียนหรือขอคืนเงิน",
                "Pusat membatalkan kelas %s. Alasan: %s. Jika masih ada sesi berbayar, buka layar beranda aplikasi untuk memilih pindah kelas atau pengembalian dana.",
                "Pusat telah membatalkan kelas %s. Sebab: %s. Jika masih ada sesi berbayar, buka skrin utama aplikasi untuk memilih pindah kelas atau bayaran balik.",
                "Le centre a annulé la classe %s. Motif : %s. S'il reste des séances payées, ouvrez l'accueil de l'application pour choisir un changement de classe ou un remboursement.",
                "El centro ha cancelado la clase %s. Motivo: %s. Si quedan sesiones pagadas, abre el inicio de la app para elegir un cambio de clase o un reembolso.");
        reg(Key.CLASS_CANCELLED_CREDIT_BODY,
                "Trung tâm đã huỷ lớp %s. Lý do: %s. Học phí các buổi chưa học (%s) đã được cộng vào sổ tín dụng học phí của học viên.",
                "The centre has cancelled class %s. Reason: %s. The tuition for the sessions not attended (%s) has been added to your child’s tuition credit balance.",
                "中心已取消 %s 班。原因：%s。未上课时的学费（%s）已转入孩子的学费余额。",
                "ศูนย์ยกเลิกชั้นเรียน %s เหตุผล: %s ค่าเล่าเรียนของคาบที่ยังไม่ได้เรียน (%s) ถูกเพิ่มเข้าเครดิตค่าเล่าเรียนของบุตรหลานแล้ว",
                "Pusat membatalkan kelas %s. Alasan: %s. Biaya sesi yang belum diikuti (%s) telah ditambahkan ke saldo kredit biaya pendidikan anak Anda.",
                "Pusat telah membatalkan kelas %s. Sebab: %s. Yuran sesi yang belum dihadiri (%s) telah ditambah ke baki kredit yuran anak anda.",
                "Le centre a annulé la classe %s. Motif : %s. Les frais des séances non suivies (%s) ont été ajoutés à votre crédit de scolarité.",
                "El centro ha cancelado la clase %s. Motivo: %s. La matrícula de las sesiones no cursadas (%s) se ha añadido a su saldo de crédito de matrícula.");
        reg(Key.FREEZE_ENDING_TITLE,
                "Bảo lưu sắp hết hạn",
                "Your hold is ending soon",
                "保留学籍即将到期",
                "การสงวนสิทธิ์ใกล้หมดอายุ",
                "Masa cuti hampir berakhir",
                "Tempoh tangguh hampir tamat",
                "Votre congé arrive à échéance",
                "Su reserva vence pronto");
        reg(Key.FREEZE_ENDING_BODY,
                "Bảo lưu lớp %s sẽ hết hạn vào %s. Vui lòng liên hệ trung tâm để quay lại lớp hoặc chọn lớp khác.",
                "The hold on class %s ends on %s. Please contact the centre to rejoin the class or choose another one.",
                "%s 班的保留将于 %s 到期。请联系中心回到班级或选择其他班级。",
                "การสงวนสิทธิ์ชั้นเรียน %s จะสิ้นสุดวันที่ %s กรุณาติดต่อศูนย์เพื่อกลับเข้าเรียนหรือเลือกชั้นเรียนอื่น",
                "Masa cuti kelas %s berakhir pada %s. Hubungi pusat untuk kembali ke kelas atau memilih kelas lain.",
                "Tempoh tangguh kelas %s tamat pada %s. Sila hubungi pusat untuk kembali ke kelas atau memilih kelas lain.",
                "Le congé pour la classe %s se termine le %s. Contactez le centre pour reprendre la classe ou en choisir une autre.",
                "La reserva de la clase %s termina el %s. Contacte con el centro para volver a la clase o elegir otra.");
        reg(Key.ENROLLMENT_FROZEN_TITLE,
                "Đã bảo lưu",
                "Hold confirmed",
                "已办理保留",
                "สงวนสิทธิ์เรียบร้อย",
                "Cuti disetujui",
                "Tangguh disahkan",
                "Congé confirmé",
                "Reserva confirmada");
        reg(Key.ENROLLMENT_FROZEN_BODY,
                "Bé đã được bảo lưu lớp %s đến %s. Còn %s buổi được giữ lại.",
                "Your child's place in class %s is on hold until %s. %s remaining sessions are kept.",
                "孩子在 %s 班的学籍已保留至 %s，剩余 %s 节课将继续保留。",
                "ลูกของคุณสงวนสิทธิ์ชั้นเรียน %s ถึงวันที่ %s และเก็บคาบเรียนที่เหลือ %s คาบไว้",
                "Anak Anda cuti dari kelas %s hingga %s. Sisa %s sesi tetap disimpan.",
                "Anak anda ditangguhkan daripada kelas %s hingga %s. Baki %s sesi dikekalkan.",
                "Votre enfant est en congé de la classe %s jusqu'au %s. Les %s séances restantes sont conservées.",
                "Su hijo/a tiene la plaza de la clase %s en reserva hasta el %s. Se conservan las %s sesiones restantes.");
        reg(Key.ENROLLMENT_TRANSFERRED_TITLE,
                "Đã chuyển lớp",
                "Class changed",
                "已转班",
                "ย้ายชั้นเรียนแล้ว",
                "Pindah kelas",
                "Pertukaran kelas",
                "Changement de classe",
                "Cambio de clase");
        reg(Key.ENROLLMENT_TRANSFERRED_BODY,
                "Bé đã được chuyển từ lớp %s sang lớp %s, mang theo %s buổi còn lại.",
                "Your child has moved from class %s to class %s, with %s remaining sessions.",
                "孩子已从 %s 班转到 %s 班，剩余 %s 节课一并转入。",
                "ลูกของคุณย้ายจากชั้นเรียน %s ไปชั้นเรียน %s พร้อมคาบเรียนที่เหลือ %s คาบ",
                "Anak Anda pindah dari kelas %s ke kelas %s dengan sisa %s sesi.",
                "Anak anda telah berpindah dari kelas %s ke kelas %s bersama baki %s sesi.",
                "Votre enfant est passé de la classe %s à la classe %s avec %s séances restantes.",
                "Su hijo/a ha pasado de la clase %s a la clase %s con %s sesiones restantes.");
        reg(Key.PICKUP_RECORDED_TITLE,
                "Bé đã được đón về",
                "Your child was picked up",
                "孩子已被接走",
                "รับลูกของคุณกลับแล้ว",
                "Anak Anda sudah dijemput",
                "Anak anda telah diambil",
                "Votre enfant a été récupéré",
                "Su hijo/a ha sido recogido/a");
        reg(Key.PICKUP_RECORDED_BODY,
                "%1$s đã được %2$s (%3$s) đón về lúc %4$s.",
                "%1$s was picked up by %2$s (%3$s) at %4$s.",
                "%1$s 于 %4$s 被 %2$s（%3$s）接走。",
                "%2$s (%3$s) รับ %1$s กลับเมื่อเวลา %4$s",
                "%1$s dijemput oleh %2$s (%3$s) pukul %4$s.",
                "%1$s diambil oleh %2$s (%3$s) pada %4$s.",
                "%1$s a été récupéré(e) par %2$s (%3$s) à %4$s.",
                "%1$s fue recogido/a por %2$s (%3$s) a las %4$s.");
        reg(Key.PICKUP_UNLISTED_TITLE,
                "Cảnh báo: người đón không có trong danh sách",
                "Alert: pickup by someone not on your list",
                "提醒：接送人不在名单中",
                "แจ้งเตือน: ผู้รับไม่อยู่ในรายชื่อที่อนุญาต",
                "Peringatan: penjemput tidak ada dalam daftar",
                "Amaran: pengambil tiada dalam senarai",
                "Alerte : personne absente de la liste",
                "Alerta: recogida por alguien que no está en la lista");
        reg(Key.PICKUP_UNLISTED_BODY,
                "%1$s được %2$s (%3$s) đón về lúc %4$s. Người này KHÔNG có trong danh sách người được đón. Hãy liên hệ trung tâm nếu bạn không biết người này.",
                "%1$s was picked up by %2$s (%3$s) at %4$s. This person is NOT on the approved pickup list. Contact the school if you do not know them.",
                "%1$s 于 %4$s 被 %2$s（%3$s）接走。此人不在授权接送名单中。如不认识，请联系学校。",
                "%2$s (%3$s) รับ %1$s กลับเมื่อเวลา %4$s บุคคลนี้ไม่อยู่ในรายชื่อผู้ได้รับอนุญาต โปรดติดต่อศูนย์หากไม่รู้จัก",
                "%1$s dijemput oleh %2$s (%3$s) pukul %4$s. Orang ini TIDAK ada dalam daftar penjemput. Hubungi pusat jika Anda tidak mengenalnya.",
                "%1$s diambil oleh %2$s (%3$s) pada %4$s. Individu ini TIDAK ada dalam senarai pengambil. Sila hubungi pusat jika anda tidak mengenalinya.",
                "%1$s a été récupéré(e) par %2$s (%3$s) à %4$s. Cette personne n'est PAS sur la liste autorisée. Contactez l'école si vous ne la connaissez pas.",
                "%1$s fue recogido/a por %2$s (%3$s) a las %4$s. Esta persona NO está en la lista autorizada. Contacte con el centro si no la conoce.");
        reg(Key.ENROLLMENT_EXIT_TITLE,
                "Đã rút khỏi lớp",
                "Left the class",
                "已退出班级",
                "ออกจากชั้นเรียนแล้ว",
                "Keluar dari kelas",
                "Keluar dari kelas",
                "Sortie de la classe",
                "Baja de la clase");
        reg(Key.ENROLLMENT_EXIT_NO_REFUND_BODY,
                "Bé đã rút khỏi lớp %s. Đã học %s/%s buổi; không hoàn học phí.",
                "Your child has left class %s after attending %s of %s sessions. No tuition is refunded.",
                "孩子已退出 %s 班，已上 %s/%s 节课，学费不予退还。",
                "ลูกของคุณออกจากชั้นเรียน %s เรียนไปแล้ว %s/%s คาบ ไม่คืนค่าเล่าเรียน",
                "Anak Anda keluar dari kelas %s setelah mengikuti %s dari %s sesi. Biaya tidak dikembalikan.",
                "Anak anda telah keluar dari kelas %s selepas menghadiri %s daripada %s sesi. Yuran tidak dikembalikan.",
                "Votre enfant a quitté la classe %s après %s séances sur %s. Aucun remboursement.",
                "Su hijo/a ha dejado la clase %s tras asistir a %s de %s sesiones. No se reembolsa la matrícula.");
        reg(Key.ENROLLMENT_EXIT_CREDIT_BODY,
                "Bé đã rút khỏi lớp %s. Đã học %s/%s buổi. Học phí các buổi chưa học (%s) đã được cộng vào sổ tín dụng học phí của học viên.",
                "Your child has left class %s after attending %s of %s sessions. The tuition for the sessions not attended (%s) has been added to your child’s tuition credit balance.",
                "孩子已退出 %s 班，已上 %s/%s 节课。未上课时的学费（%s）已转入孩子的学费余额。",
                "ลูกของคุณออกจากชั้นเรียน %s เรียนไปแล้ว %s/%s คาบ ค่าเล่าเรียนของคาบที่ยังไม่ได้เรียน (%s) ถูกเพิ่มเข้าเครดิตค่าเล่าเรียนของบุตรหลานแล้ว",
                "Anak Anda keluar dari kelas %s setelah mengikuti %s dari %s sesi. Biaya sesi yang belum diikuti (%s) telah ditambahkan ke saldo kredit biaya pendidikan anak Anda.",
                "Anak anda telah keluar dari kelas %s selepas menghadiri %s daripada %s sesi. Yuran sesi yang belum dihadiri (%s) telah ditambah ke baki kredit yuran anak anda.",
                "Votre enfant a quitté la classe %s après %s séances sur %s. Les frais des séances non suivies (%s) ont été ajoutés à votre crédit de scolarité.",
                "Su hijo/a ha dejado la clase %s tras asistir a %s de %s sesiones. La matrícula de las sesiones no cursadas (%s) se ha añadido a su saldo de crédito de matrícula.");
        reg(Key.ENROLLMENT_EXIT_REFUNDED_BODY,
                "Bé đã rút khỏi lớp %s. Đã học %s/%s buổi. Trung tâm đã ghi nhận hoàn học phí cho bạn.",
                "Your child has left class %s after attending %s of %s sessions. The centre has recorded a tuition refund for you.",
                "孩子已退出 %s 班，已上 %s/%s 节课。中心已记录为您退还学费。",
                "ลูกของคุณออกจากชั้นเรียน %s เรียนไปแล้ว %s/%s คาบ ศูนย์บันทึกการคืนเงินค่าเล่าเรียนให้คุณแล้ว",
                "Anak Anda keluar dari kelas %s setelah mengikuti %s dari %s sesi. Pusat telah mencatat pengembalian biaya untuk Anda.",
                "Anak anda telah keluar dari kelas %s selepas menghadiri %s daripada %s sesi. Pusat telah merekodkan bayaran balik yuran untuk anda.",
                "Votre enfant a quitté la classe %s après %s séances sur %s. Le centre a enregistré un remboursement des frais.",
                "Su hijo/a ha dejado la clase %s tras asistir a %s de %s sesiones. El centro ha registrado un reembolso de la matrícula.");
        reg(Key.MAKEUP_GRANTED_TITLE,
                "Bé được học bù",
                "Makeup class available",
                "孩子可以补课",
                "ลูกของคุณมีสิทธิ์เรียนชดเชย",
                "Anak Anda berhak kelas pengganti",
                "Anak anda berhak kelas ganti",
                "Cours de rattrapage disponible",
                "Clase de recuperación disponible");
        reg(Key.MAKEUP_GRANTED_BODY,
                "Bé có một buổi học bù cho buổi lớp %s ngày %s. Đặt buổi học bù trước ngày %s.",
                "Your child can make up the %s session of %s. Please book a makeup session by %s.",
                "孩子可以补上 %s 班 %s 的课程。请在 %s 前预约补课。",
                "ลูกของคุณเรียนชดเชยคาบของชั้นเรียน %s วันที่ %s ได้ กรุณาจองคาบชดเชยภายในวันที่ %s",
                "Anak Anda dapat mengganti sesi kelas %s tanggal %s. Silakan pesan sesi pengganti sebelum %s.",
                "Anak anda boleh menggantikan sesi kelas %s pada %s. Sila tempah sesi ganti sebelum %s.",
                "Votre enfant peut rattraper la séance de la classe %s du %s. Réservez une séance de rattrapage avant le %s.",
                "Su hijo/a puede recuperar la sesión de la clase %s del %s. Reserve una sesión de recuperación antes del %s.");
        reg(Key.MAKEUP_BOOKED_TITLE,
                "Đã đặt buổi học bù",
                "Makeup session booked",
                "已预约补课",
                "จองคาบชดเชยแล้ว",
                "Sesi pengganti dipesan",
                "Sesi ganti ditempah",
                "Séance de rattrapage réservée",
                "Sesión de recuperación reservada");
        reg(Key.MAKEUP_BOOKED_BODY,
                "Bé được xếp học bù ở lớp %s vào ngày %s lúc %s.",
                "Your child is booked for a makeup session in class %s on %s at %s.",
                "孩子已预约在 %s 班 %s %s 补课。",
                "ลูกของคุณได้รับการจองคาบชดเชยที่ชั้นเรียน %s วันที่ %s เวลา %s",
                "Anak Anda dijadwalkan sesi pengganti di kelas %s pada %s pukul %s.",
                "Anak anda ditempah sesi ganti di kelas %s pada %s jam %s.",
                "Votre enfant est inscrit à une séance de rattrapage dans la classe %s le %s à %s.",
                "Su hijo/a tiene una sesión de recuperación en la clase %s el %s a las %s.");
        reg(Key.MAKEUP_EXPIRING_TITLE,
                "Buổi học bù sắp hết hạn",
                "Makeup session expires soon",
                "补课权益即将到期",
                "สิทธิ์เรียนชดเชยใกล้หมดอายุ",
                "Hak sesi pengganti segera berakhir",
                "Hak sesi ganti hampir tamat",
                "Le droit de rattrapage expire bientôt",
                "La recuperación está por vencer");
        reg(Key.MAKEUP_EXPIRING_BODY,
                "Bé còn một buổi học bù của lớp %s chưa đặt, hạn dùng đến ngày %s. Vui lòng đặt lịch trước hạn.",
                "Your child still has an unbooked makeup session for class %s, valid until %s. Please book it before then.",
                "孩子还有一次 %s 班的补课尚未预约，有效期至 %s。请在到期前预约。",
                "ลูกของคุณยังมีสิทธิ์เรียนชดเชยของชั้นเรียน %s ที่ยังไม่ได้จอง ใช้ได้ถึงวันที่ %s กรุณาจองก่อนหมดอายุ",
                "Anak Anda masih memiliki sesi pengganti kelas %s yang belum dipesan, berlaku sampai %s. Mohon pesan sebelum batas waktu.",
                "Anak anda masih mempunyai sesi ganti kelas %s yang belum ditempah, sah sehingga %s. Sila tempah sebelum tarikh itu.",
                "Votre enfant a encore une séance de rattrapage de la classe %s non réservée, valable jusqu'au %s. Merci de la réserver avant cette date.",
                "Su hijo/a aún tiene una sesión de recuperación de la clase %s sin reservar, válida hasta el %s. Resérvela antes de esa fecha.");
        reg(Key.LOW_BALANCE_TITLE,
                "Sắp hết buổi học",
                "Sessions running low",
                "课时即将用完",
                "คาบเรียนใกล้หมด",
                "Sesi hampir habis",
                "Sesi hampir habis",
                "Il reste peu de séances",
                "Quedan pocas sesiones");
        reg(Key.LOW_BALANCE_BODY,
                "Lớp %s của bé chỉ còn %s buổi. Hãy nạp thêm buổi để bé học liên tục.",
                "Your child has only %2$s session(s) left in class %1$s. Top up so lessons can continue without a break.",
                "孩子在 %s 班只剩 %s 节课，请及时续费以免中断。",
                "ชั้นเรียน %s ของลูกคุณเหลืออีกเพียง %s คาบ กรุณาเติมคาบเพื่อให้เรียนต่อเนื่อง",
                "Kelas %s anak Anda tinggal %s sesi. Silakan isi ulang agar belajar tidak terputus.",
                "Kelas %s anak anda tinggal %s sesi. Sila tambah sesi supaya pembelajaran tidak terhenti.",
                "Il ne reste que %2$s séance(s) à votre enfant dans la classe %1$s. Rechargez pour continuer sans interruption.",
                "A su hijo/a solo le quedan %2$s sesión(es) en la clase %1$s. Recargue para seguir sin interrupciones.");
        reg(Key.SESSION_DEBT_TITLE,
                "Bé đang học nợ buổi",
                "Your child is attending on credit",
                "孩子正在欠课学习",
                "ลูกของคุณเรียนติดค้างคาบ",
                "Anak Anda belajar dengan sesi tertunggak",
                "Anak anda belajar dengan sesi tertunggak",
                "Votre enfant suit des cours à crédit",
                "Su hijo/a asiste a clase con sesiones pendientes");
        reg(Key.SESSION_DEBT_BODY,
                "Bé đang nợ %s buổi của lớp %s (tối đa %s buổi). Hãy nạp thêm buổi để bé tiếp tục học; số buổi nạp sẽ trừ vào phần nợ trước.",
                "Your child owes %1$s session(s) in class %2$s (limit %3$s). Please top up so lessons can continue; the sessions you add settle the debt first.",
                "孩子在 %2$s 班欠 %1$s 节课（上限 %3$s 节）。请续费以继续上课，新增课时将先抵扣欠课。",
                "ลูกของคุณติดค้าง %1$s คาบในชั้นเรียน %2$s (สูงสุด %3$s คาบ) กรุณาเติมคาบเพื่อเรียนต่อ คาบที่เติมจะหักยอดค้างก่อน",
                "Anak Anda menunggak %1$s sesi di kelas %2$s (batas %3$s). Silakan isi ulang agar belajar berlanjut; sesi yang ditambahkan melunasi tunggakan terlebih dahulu.",
                "Anak anda menunggak %1$s sesi di kelas %2$s (had %3$s). Sila tambah sesi supaya pembelajaran diteruskan; sesi tambahan akan menyelesaikan tunggakan dahulu.",
                "Votre enfant doit %1$s séance(s) dans la classe %2$s (limite %3$s). Rechargez pour continuer ; les séances ajoutées règlent d'abord la dette.",
                "Su hijo/a debe %1$s sesión(es) en la clase %2$s (límite %3$s). Recargue para continuar; las sesiones añadidas saldan primero la deuda.");
        reg(Key.CANCELLATION_REFUND_STAFF_TITLE,
                "Phụ huynh chọn hoàn tiền",
                "Guardian chose a refund",
                "家长选择退款",
                "ผู้ปกครองเลือกขอคืนเงิน",
                "Wali memilih pengembalian dana",
                "Penjaga memilih bayaran balik",
                "Le parent demande un remboursement",
                "La familia eligió un reembolso");
        reg(Key.CANCELLATION_REFUND_STAFF_BODY,
                "Phụ huynh của %1$s chọn hoàn tiền cho lớp %2$s bị hủy: %3$s. Kế toán hoặc chủ trung tâm cần hoàn khoản này rồi ghi nhận minh chứng.",
                "The guardian of %1$s chose a refund for the cancelled class %2$s: %3$s. Accounting or the owner needs to refund it and record the evidence.",
                "%1$s 的家长为已取消的 %2$s 班选择退款：%3$s。请财务或负责人退款并登记凭证。",
                "ผู้ปกครองของ %1$s เลือกขอคืนเงินสำหรับชั้นเรียน %2$s ที่ถูกยกเลิก: %3$s ฝ่ายบัญชีหรือเจ้าของต้องคืนเงินและบันทึกหลักฐาน",
                "Wali %1$s memilih pengembalian dana untuk kelas %2$s yang dibatalkan: %3$s. Akuntansi atau pemilik perlu mengembalikannya dan mencatat bukti.",
                "Penjaga %1$s memilih bayaran balik untuk kelas %2$s yang dibatalkan: %3$s. Perakaunan atau pemilik perlu membayar balik dan merekod bukti.",
                "Le parent de %1$s demande le remboursement de la classe annulée %2$s : %3$s. La comptabilité ou le propriétaire doit rembourser et enregistrer la preuve.",
                "La familia de %1$s eligió el reembolso de la clase cancelada %2$s: %3$s. Contabilidad o el propietario debe reembolsarlo y registrar el comprobante.");
        reg(Key.SESSION_DEBT_STAFF_TITLE,
                "Học viên học nợ buổi",
                "Student attending on credit",
                "学员欠课学习",
                "นักเรียนเรียนติดค้างคาบ",
                "Siswa belajar dengan sesi tertunggak",
                "Pelajar belajar dengan sesi tertunggak",
                "Élève en cours à crédit",
                "Alumno con sesiones pendientes");
        reg(Key.SESSION_DEBT_STAFF_BODY,
                "%1$s đang nợ %3$s buổi lớp %2$s (đã dùng hết buổi đã đóng). Liên hệ phụ huynh để nạp thêm.",
                "%1$s owes %3$s session(s) in class %2$s (paid sessions used up). Contact the parent to top up.",
                "%1$s 在 %2$s 班欠 %3$s 节课（已付课时用完）。请联系家长续费。",
                "%1$s ติดค้าง %3$s คาบในชั้นเรียน %2$s (ใช้คาบที่ชำระครบแล้ว) กรุณาติดต่อผู้ปกครองเพื่อเติมคาบ",
                "%1$s menunggak %3$s sesi di kelas %2$s (sesi yang dibayar sudah habis). Hubungi orang tua untuk mengisi ulang.",
                "%1$s menunggak %3$s sesi di kelas %2$s (sesi berbayar telah habis). Hubungi ibu bapa untuk menambah sesi.",
                "%1$s doit %3$s séance(s) dans la classe %2$s (séances payées épuisées). Contactez le parent pour recharger.",
                "%1$s debe %3$s sesión(es) en la clase %2$s (sesiones pagadas agotadas). Contacte a la familia para recargar.");
        reg(Key.SCHEDULE_CHANGED_TITLE,
                "Lịch học thay đổi",
                "Class schedule changed",
                "课程时间有变动",
                "ตารางเรียนเปลี่ยนแปลง",
                "Jadwal kelas berubah",
                "Jadual kelas berubah",
                "Horaire modifié",
                "Horario modificado");
        reg(Key.SCHEDULE_CHANGED_BODY,
                "Buổi học lớp %1$s ngày %2$s nay diễn ra ngày %3$s lúc %4$s–%5$s. Vui lòng sắp xếp theo giờ mới.",
                "The session of class %1$s on %2$s now takes place on %3$s at %4$s–%5$s. Please adjust your plans.",
                "%1$s 班 %2$s 的课程改在 %3$s %4$s–%5$s 进行，请按新时间安排。",
                "คาบเรียนชั้น %1$s วันที่ %2$s เปลี่ยนเป็นวันที่ %3$s เวลา %4$s–%5$s กรุณาจัดเวลาตามนี้",
                "Sesi kelas %1$s tanggal %2$s kini berlangsung pada %3$s pukul %4$s–%5$s. Mohon sesuaikan jadwal Anda.",
                "Sesi kelas %1$s pada %2$s kini berlangsung pada %3$s jam %4$s–%5$s. Sila sesuaikan jadual anda.",
                "La séance de la classe %1$s du %2$s a désormais lieu le %3$s de %4$s à %5$s. Merci de vous organiser en conséquence.",
                "La sesión de la clase %1$s del %2$s ahora es el %3$s de %4$s a %5$s. Ajuste su organización.");
        reg(Key.SCHEDULE_CANCELLED_TITLE,
                "Buổi học bị huỷ",
                "Class session cancelled",
                "课程已取消",
                "ยกเลิกคาบเรียน",
                "Sesi kelas dibatalkan",
                "Sesi kelas dibatalkan",
                "Séance annulée",
                "Sesión cancelada");
        reg(Key.SCHEDULE_CANCELLED_BODY,
                "Buổi học lớp %1$s ngày %2$s đã bị huỷ. Trung tâm sẽ báo lịch học bù.",
                "The session of class %1$s on %2$s has been cancelled. The center will announce a makeup.",
                "%1$s 班 %2$s 的课程已取消，中心将通知补课安排。",
                "คาบเรียนชั้น %1$s วันที่ %2$s ถูกยกเลิก ศูนย์จะแจ้งตารางเรียนชดเชย",
                "Sesi kelas %1$s tanggal %2$s dibatalkan. Pusat akan mengumumkan sesi pengganti.",
                "Sesi kelas %1$s pada %2$s dibatalkan. Pusat akan mengumumkan sesi ganti.",
                "La séance de la classe %1$s du %2$s est annulée. Le centre annoncera un rattrapage.",
                "La sesión de la clase %1$s del %2$s ha sido cancelada. El centro anunciará una recuperación.");
        reg(Key.SCHEDULE_CANCELLED_MAKEUP_BODY,
                "Buổi học lớp %1$s ngày %2$s đã bị huỷ. Cả lớp học bù vào ngày %3$s lúc %4$s.",
                "The session of class %1$s on %2$s has been cancelled. The whole class makes it up on %3$s at %4$s.",
                "%1$s 班 %2$s 的课程已取消，全班将于 %3$s %4$s 补课。",
                "คาบเรียนชั้น %1$s วันที่ %2$s ถูกยกเลิก ทั้งชั้นเรียนชดเชยวันที่ %3$s เวลา %4$s",
                "Sesi kelas %1$s tanggal %2$s dibatalkan. Seluruh kelas mengganti pada %3$s pukul %4$s.",
                "Sesi kelas %1$s pada %2$s dibatalkan. Seluruh kelas akan menggantikannya pada %3$s jam %4$s.",
                "La séance de la classe %1$s du %2$s est annulée. Toute la classe la rattrape le %3$s à %4$s.",
                "La sesión de la clase %1$s del %2$s ha sido cancelada. Toda la clase la recupera el %3$s a las %4$s.");
        reg(Key.SCHEDULE_TEACHER_ASSIGNED_BODY,
                "Bạn được phân công dạy lớp %1$s ngày %2$s lúc %3$s.",
                "You have been assigned to teach class %1$s on %2$s at %3$s.",
                "您被安排于 %2$s %3$s 教授 %1$s 班。",
                "คุณได้รับมอบหมายให้สอนชั้น %1$s วันที่ %2$s เวลา %3$s",
                "Anda ditugaskan mengajar kelas %1$s pada %2$s pukul %3$s.",
                "Anda ditugaskan mengajar kelas %1$s pada %2$s jam %3$s.",
                "Vous êtes affecté(e) à la classe %1$s le %2$s à %3$s.",
                "Se le ha asignado la clase %1$s el %2$s a las %3$s.");
        reg(Key.SCHEDULE_TEACHER_REMOVED_BODY,
                "Bạn không còn phụ trách buổi lớp %1$s ngày %2$s lúc %3$s.",
                "You are no longer in charge of the session of class %1$s on %2$s at %3$s.",
                "您不再负责 %1$s 班 %2$s %3$s 的课程。",
                "คุณไม่ได้รับผิดชอบคาบเรียนชั้น %1$s วันที่ %2$s เวลา %3$s อีกต่อไป",
                "Anda tidak lagi bertugas pada sesi kelas %1$s tanggal %2$s pukul %3$s.",
                "Anda tidak lagi bertanggungjawab ke atas sesi kelas %1$s pada %2$s jam %3$s.",
                "Vous n'êtes plus responsable de la séance de la classe %1$s du %2$s à %3$s.",
                "Ya no está a cargo de la sesión de la clase %1$s del %2$s a las %3$s.");
        reg(Key.ATTENDANCE_TITLE,
                "Điểm danh buổi học",
                "Class attendance",
                "课堂考勤",
                "เช็กชื่อเข้าเรียน",
                "Kehadiran kelas",
                "Kehadiran kelas",
                "Présence au cours",
                "Asistencia a clase");
        reg(Key.ATTENDANCE_PRESENT_BODY,
                "%1$s có mặt ở lớp %2$s ngày %3$s.",
                "%1$s attended class %2$s on %3$s.",
                "%1$s 已出席 %2$s 班 %3$s 的课。",
                "%1$s เข้าเรียนชั้น %2$s วันที่ %3$s",
                "%1$s hadir di kelas %2$s tanggal %3$s.",
                "%1$s hadir di kelas %2$s pada %3$s.",
                "%1$s était présent(e) au cours %2$s le %3$s.",
                "%1$s asistió a la clase %2$s el %3$s.");
        reg(Key.ATTENDANCE_ABSENT_BODY,
                "%1$s vắng mặt ở lớp %2$s ngày %3$s.",
                "%1$s was absent from class %2$s on %3$s.",
                "%1$s 缺席了 %2$s 班 %3$s 的课。",
                "%1$s ขาดเรียนชั้น %2$s วันที่ %3$s",
                "%1$s tidak hadir di kelas %2$s tanggal %3$s.",
                "%1$s tidak hadir di kelas %2$s pada %3$s.",
                "%1$s était absent(e) du cours %2$s le %3$s.",
                "%1$s faltó a la clase %2$s el %3$s.");
        reg(Key.ATTENDANCE_LATE_BODY,
                "%1$s đến muộn ở lớp %2$s ngày %3$s.",
                "%1$s arrived late to class %2$s on %3$s.",
                "%1$s 迟到了 %2$s 班 %3$s 的课。",
                "%1$s มาสายชั้น %2$s วันที่ %3$s",
                "%1$s terlambat ke kelas %2$s tanggal %3$s.",
                "%1$s lewat ke kelas %2$s pada %3$s.",
                "%1$s est arrivé(e) en retard au cours %2$s le %3$s.",
                "%1$s llegó tarde a la clase %2$s el %3$s.");
        reg(Key.LEAVE_APPROVED_TITLE,
                "Đơn xin nghỉ đã được duyệt",
                "Leave request approved",
                "请假申请已批准",
                "อนุมัติคำขอลาแล้ว",
                "Permintaan izin disetujui",
                "Permohonan cuti diluluskan",
                "Demande d'absence approuvée",
                "Solicitud de ausencia aprobada");
        reg(Key.LEAVE_APPROVED_BODY,
                "%1$s được nghỉ lớp %2$s ngày %3$s.",
                "%1$s is excused from class %2$s on %3$s.",
                "%1$s 已获准缺席 %2$s 班 %3$s 的课。",
                "%1$s ได้รับอนุญาตให้ขาดชั้น %2$s วันที่ %3$s",
                "%1$s diizinkan tidak hadir di kelas %2$s tanggal %3$s.",
                "%1$s dibenarkan tidak hadir ke kelas %2$s pada %3$s.",
                "%1$s est dispensé(e) du cours %2$s le %3$s.",
                "%1$s tiene permiso para faltar a la clase %2$s el %3$s.");
        reg(Key.LEAVE_REJECTED_TITLE,
                "Đơn xin nghỉ bị từ chối",
                "Leave request rejected",
                "请假申请被拒绝",
                "คำขอลาถูกปฏิเสธ",
                "Permintaan izin ditolak",
                "Permohonan cuti ditolak",
                "Demande d'absence refusée",
                "Solicitud de ausencia rechazada");
        reg(Key.LEAVE_REJECTED_BODY,
                "Đơn xin nghỉ lớp %2$s ngày %3$s của %1$s bị từ chối. Lý do: %4$s",
                "%1$s's leave request for class %2$s on %3$s was rejected. Reason: %4$s",
                "%1$s 的 %2$s 班 %3$s 请假申请被拒绝。原因：%4$s",
                "คำขอลาชั้น %2$s วันที่ %3$s ของ %1$s ถูกปฏิเสธ เหตุผล: %4$s",
                "Permintaan izin %1$s untuk kelas %2$s tanggal %3$s ditolak. Alasan: %4$s",
                "Permohonan cuti %1$s untuk kelas %2$s pada %3$s ditolak. Sebab: %4$s",
                "La demande d'absence de %1$s pour le cours %2$s le %3$s a été refusée. Motif : %4$s",
                "La solicitud de ausencia de %1$s para la clase %2$s el %3$s fue rechazada. Motivo: %4$s");
        reg(Key.ADMISSION_TRIAL_BOOKED_TITLE,
                "Đã đặt học thử",
                "Trial class booked",
                "已预约试听",
                "จองเรียนทดลองแล้ว",
                "Kelas percobaan dipesan",
                "Kelas percubaan ditempah",
                "Cours d'essai réservé",
                "Clase de prueba reservada");
        reg(Key.ADMISSION_TRIAL_BOOKED_BODY,
                "Bé đã được đặt học thử lớp %s vào ngày %s lúc %s tại %s. Nếu cần đổi lịch, vui lòng liên hệ trung tâm.",
                "Your child is booked for a trial of %s on %s at %s at %s. If you need to change it, please contact the center.",
                "您的孩子已预约 %s 班的试听课，时间：%s %s，地点：%s。如需改期，请联系中心。",
                "ลูกของคุณจองเรียนทดลองชั้นเรียน %s วันที่ %s เวลา %s ที่ %s หากต้องการเปลี่ยนเวลา กรุณาติดต่อศูนย์",
                "Anak Anda terdaftar untuk kelas percobaan %s pada %s pukul %s di %s. Jika perlu mengubah jadwal, silakan hubungi pusat.",
                "Anak anda telah ditempah untuk kelas percubaan %s pada %s jam %s di %s. Jika perlu menukar jadual, sila hubungi pusat.",
                "Votre enfant est inscrit à un cours d'essai de %s le %s à %s, %s. Pour modifier la réservation, contactez le centre.",
                "Su hijo/a tiene reservada una clase de prueba de %s el %s a las %s en %s. Si necesita cambiarla, contacte con el centro.");
        reg(Key.ADMISSION_TRIAL_REMINDER_TITLE,
                "Nhắc lịch học thử",
                "Trial class reminder",
                "试听课提醒",
                "เตือนเรียนทดลอง",
                "Pengingat kelas percobaan",
                "Peringatan kelas percubaan",
                "Rappel du cours d'essai",
                "Recordatorio de la clase de prueba");
        reg(Key.ADMISSION_TRIAL_REMINDER_BODY,
                "Bé có buổi học thử lớp %s vào ngày %s lúc %s tại %s. Hẹn gặp bé!",
                "Your child has a trial of %s on %s at %s at %s. See you there!",
                "您的孩子将参加 %s 班的试听课，时间：%s %s，地点：%s。期待见到孩子！",
                "ลูกของคุณมีเรียนทดลองชั้นเรียน %s วันที่ %s เวลา %s ที่ %s แล้วพบกัน!",
                "Anak Anda memiliki kelas percobaan %s pada %s pukul %s di %s. Sampai jumpa!",
                "Anak anda ada kelas percubaan %s pada %s jam %s di %s. Jumpa nanti!",
                "Votre enfant a un cours d'essai de %s le %s à %s, %s. À bientôt !",
                "Su hijo/a tiene una clase de prueba de %s el %s a las %s en %s. ¡Le esperamos!");
        reg(Key.ADMISSION_TEST_BOOKED_TITLE,
                "Đã đặt lịch kiểm tra đầu vào",
                "Placement test scheduled",
                "已预约分班测试",
                "นัดทดสอบวัดระดับแล้ว",
                "Tes penempatan dijadwalkan",
                "Ujian penempatan dijadualkan",
                "Test de niveau planifié",
                "Prueba de nivel programada");
        reg(Key.ADMISSION_TEST_BOOKED_BODY,
                "Bé có lịch kiểm tra đầu vào vào ngày %s lúc %s tại %s. Nếu cần đổi lịch, vui lòng liên hệ trung tâm.",
                "Your child's placement test is on %s at %s at %s. If you need to change it, please contact the center.",
                "您的孩子的分班测试时间：%s %s，地点：%s。如需改期，请联系中心。",
                "ลูกของคุณมีนัดทดสอบวัดระดับวันที่ %s เวลา %s ที่ %s หากต้องการเปลี่ยนเวลา กรุณาติดต่อศูนย์",
                "Tes penempatan anak Anda pada %s pukul %s di %s. Jika perlu mengubah jadwal, silakan hubungi pusat.",
                "Ujian penempatan anak anda pada %s jam %s di %s. Jika perlu menukar jadual, sila hubungi pusat.",
                "Le test de niveau de votre enfant a lieu le %s à %s, %s. Pour modifier le rendez-vous, contactez le centre.",
                "La prueba de nivel de su hijo/a es el %s a las %s en %s. Si necesita cambiarla, contacte con el centro.");
        reg(Key.ADMISSION_TEST_REMINDER_TITLE,
                "Nhắc lịch kiểm tra đầu vào",
                "Placement test reminder",
                "分班测试提醒",
                "เตือนทดสอบวัดระดับ",
                "Pengingat tes penempatan",
                "Peringatan ujian penempatan",
                "Rappel du test de niveau",
                "Recordatorio de la prueba de nivel");
        reg(Key.ADMISSION_TEST_REMINDER_BODY,
                "Bé có buổi kiểm tra đầu vào vào ngày %s lúc %s tại %s. Hẹn gặp bé!",
                "Your child has a placement test on %s at %s at %s. See you there!",
                "您的孩子将于 %s %s 参加分班测试，地点：%s。期待见到孩子！",
                "ลูกของคุณมีนัดทดสอบวัดระดับวันที่ %s เวลา %s ที่ %s แล้วพบกัน!",
                "Anak Anda memiliki tes penempatan pada %s pukul %s di %s. Sampai jumpa!",
                "Anak anda ada ujian penempatan pada %s jam %s di %s. Jumpa nanti!",
                "Votre enfant passe un test de niveau le %s à %s, %s. À bientôt !",
                "Su hijo/a tiene una prueba de nivel el %s a las %s en %s. ¡Le esperamos!");
        reg(Key.REG_ENROLLED_TITLE,
                "Đã vào lớp",
                "Enrolment confirmed",
                "已成功入班",
                "เข้าเรียนเรียบร้อยแล้ว",
                "Pendaftaran terkonfirmasi",
                "Pendaftaran disahkan",
                "Inscription confirmée",
                "Inscripción confirmada");
        reg(Key.REG_ENROLLED_BODY,
                "Đã nhận học phí. Bé đã được xếp vào lớp %s.",
                "Payment received. Your child is now enrolled in class %s.",
                "已收到学费，孩子已加入 %s 班。",
                "ได้รับค่าเล่าเรียนแล้ว ลูกของคุณเข้าเรียนในชั้นเรียน %s เรียบร้อย",
                "Pembayaran diterima. Anak Anda telah terdaftar di kelas %s.",
                "Bayaran diterima. Anak anda telah didaftarkan dalam kelas %s.",
                "Paiement reçu. Votre enfant est inscrit dans la classe %s.",
                "Pago recibido. Su hijo/a ya está inscrito/a en la clase %s.");

        reg(Key.REG_EXPIRED_TITLE,
                "Giữ chỗ đã hết hạn",
                "Your seat hold has expired",
                "占位已过期",
                "หมดเวลาการจองที่นั่งแล้ว",
                "Penahanan kursi telah berakhir",
                "Penahanan tempat telah tamat",
                "Votre réservation de place a expiré",
                "La reserva de plaza ha caducado");
        reg(Key.REG_EXPIRED_BODY,
                "Chỗ ở lớp %s chưa được thanh toán trong thời hạn giữ chỗ nên đã được nhả. Liên hệ trung tâm nếu muốn đăng ký lại.",
                "The seat in class %s was not paid for within the hold period and has been released. Contact the centre to register again.",
                "%s 班的名额在保留期内未付款，已被释放。如需重新报名请联系中心。",
                "ที่นั่งในชั้นเรียน %s ไม่ได้ชำระเงินภายในเวลาที่จอง จึงถูกปล่อยแล้ว ติดต่อศูนย์หากต้องการสมัครใหม่",
                "Kursi di kelas %s tidak dibayar dalam masa penahanan sehingga dilepas. Hubungi pusat jika ingin mendaftar lagi.",
                "Tempat di kelas %s tidak dibayar dalam tempoh penahanan dan telah dilepaskan. Hubungi pusat jika mahu mendaftar semula.",
                "La place dans la classe %s n'a pas été réglée pendant la durée de réservation et a été libérée. Contactez le centre pour vous réinscrire.",
                "La plaza en la clase %s no se pagó durante el plazo de reserva y se ha liberado. Contacte con el centro para volver a inscribirse.");

        reg(Key.REG_WAITLISTED_TITLE,
                "Đã vào danh sách chờ",
                "You are on the waitlist",
                "已加入候补名单",
                "อยู่ในรายชื่อรอแล้ว",
                "Anda masuk daftar tunggu",
                "Anda berada dalam senarai menunggu",
                "Vous êtes sur la liste d'attente",
                "Está en la lista de espera");
        reg(Key.REG_WAITLISTED_BODY,
                "Lớp %s hiện đã đủ chỗ. Chúng tôi sẽ báo ngay khi có chỗ trống.",
                "Class %s is currently full. We will tell you as soon as a seat opens up.",
                "%s 班目前已满员，有空位时我们会立即通知您。",
                "ชั้นเรียน %s เต็มในขณะนี้ เราจะแจ้งทันทีเมื่อมีที่ว่าง",
                "Kelas %s saat ini penuh. Kami akan memberi tahu begitu ada kursi kosong.",
                "Kelas %s kini penuh. Kami akan memaklumkan sebaik sahaja ada tempat kosong.",
                "La classe %s est complète. Nous vous préviendrons dès qu'une place se libère.",
                "La clase %s está completa. Le avisaremos en cuanto se libere una plaza.");
        reg(Key.REG_SEAT_OFFERED_TITLE,
                "Có chỗ trống cho bé!",
                "A seat is available!",
                "有空位了！",
                "มีที่ว่างแล้ว!",
                "Kursi tersedia!",
                "Tempat tersedia!",
                "Une place est disponible !",
                "¡Hay una plaza disponible!");
        reg(Key.REG_SEAT_OFFERED_BODY,
                "Lớp %s vừa có chỗ trống. Vui lòng nhận chỗ trong %s giờ tới, quá hạn chỗ sẽ chuyển cho người kế tiếp.",
                "A seat opened up in class %s. Please accept it within %s hours, otherwise it goes to the next family.",
                "%s 班有空位了。请在 %s 小时内确认，逾期名额将让给下一位。",
                "ชั้นเรียน %s มีที่ว่างแล้ว กรุณายืนยันภายใน %s ชั่วโมง มิฉะนั้นสิทธิ์จะส่งต่อให้ผู้ถัดไป",
                "Ada kursi kosong di kelas %s. Mohon terima dalam %s jam, jika tidak akan diberikan ke keluarga berikutnya.",
                "Ada tempat kosong di kelas %s. Sila terima dalam %s jam, jika tidak ia akan diberikan kepada keluarga seterusnya.",
                "Une place s'est libérée dans la classe %s. Merci de l'accepter dans les %s heures, sinon elle ira à la famille suivante.",
                "Se ha liberado una plaza en la clase %s. Acéptela en las próximas %s horas; si no, pasará a la siguiente familia.");
        reg(Key.REG_OFFER_LAPSED_TITLE,
                "Lời mời nhận chỗ đã hết hạn",
                "The seat offer has expired",
                "名额邀请已过期",
                "คำเชิญรับที่นั่งหมดอายุแล้ว",
                "Tawaran kursi telah kedaluwarsa",
                "Tawaran tempat telah tamat",
                "L'offre de place a expiré",
                "La oferta de plaza ha caducado");
        reg(Key.REG_OFFER_LAPSED_BODY,
                "Chỗ ở lớp %s chưa được nhận kịp nên đã chuyển cho người kế tiếp. Liên hệ trung tâm nếu muốn đăng ký lại.",
                "The seat in class %s was not accepted in time and has gone to the next family. Contact the centre to register again.",
                "%s 班的名额未及时确认，已让给下一位。如需重新报名请联系中心。",
                "ที่นั่งในชั้นเรียน %s ไม่ได้รับการยืนยันทันเวลา จึงส่งต่อให้ผู้ถัดไป ติดต่อศูนย์หากต้องการสมัครใหม่",
                "Kursi di kelas %s tidak diterima tepat waktu dan diberikan ke keluarga berikutnya. Hubungi pusat jika ingin mendaftar lagi.",
                "Tempat di kelas %s tidak diterima tepat pada masanya dan diberikan kepada keluarga seterusnya. Hubungi pusat jika mahu mendaftar semula.",
                "La place dans la classe %s n'a pas été acceptée à temps et est passée à la famille suivante. Contactez le centre pour vous réinscrire.",
                "La plaza en la clase %s no se aceptó a tiempo y ha pasado a la siguiente familia. Contacte con el centro para volver a inscribirse.");

        reg(Key.TUITION_DUE_TITLE,
                "Học phí cần thanh toán",
                "Tuition payment due",
                "待缴学费",
                "ค่าเล่าเรียนที่ต้องชำระ",
                "Biaya perlu dibayar",
                "Yuran perlu dibayar",
                "Frais de scolarité à régler",
                "Matrícula pendiente de pago");
        reg(Key.TUITION_DUE_BODY,
                "Lớp %s — %s. Mở app để thanh toán.",
                "Class %s — %s. Open the app to pay.",
                "%s 班 — %s。请打开应用付款。",
                "ชั้นเรียน %s — %s เปิดแอปเพื่อชำระเงิน",
                "Kelas %s — %s. Buka aplikasi untuk membayar.",
                "Kelas %s — %s. Buka aplikasi untuk membayar.",
                "Classe %s — %s. Ouvrez l'application pour payer.",
                "Clase %s — %s. Abre la aplicación para pagar.");

        reg(Key.TOPUP_APPROVED_TITLE,
                "Yêu cầu nạp buổi đã được duyệt",
                "Session top-up approved",
                "课时充值已通过",
                "คำขอเติมคาบเรียนได้รับการอนุมัติ",
                "Permintaan tambah sesi disetujui",
                "Permohonan tambah sesi diluluskan",
                "Recharge de séances validée",
                "Recarga de sesiones aprobada");
        reg(Key.TOPUP_APPROVED_BODY,
                "Nạp %d buổi — %s. Mở app để thanh toán.",
                "Top up %d sessions — %s. Open the app to pay.",
                "充值 %d 个课时 — %s。请打开应用付款。",
                "เติม %d คาบ — %s เปิดแอปเพื่อชำระเงิน",
                "Tambah %d sesi — %s. Buka aplikasi untuk membayar.",
                "Tambah %d sesi — %s. Buka aplikasi untuk membayar.",
                "Recharge de %d séances — %s. Ouvrez l'application pour payer.",
                "Recarga de %d sesiones — %s. Abre la aplicación para pagar.");
        reg(Key.TOPUP_REJECTED_TITLE,
                "Yêu cầu nạp buổi bị từ chối",
                "Session top-up declined",
                "课时充值被拒绝",
                "คำขอเติมคาบเรียนถูกปฏิเสธ",
                "Permintaan tambah sesi ditolak",
                "Permohonan tambah sesi ditolak",
                "Recharge de séances refusée",
                "Recarga de sesiones rechazada");

        reg(Key.TRANSFER_CONFIRMED_TITLE,
                "Đã xác nhận chuyển khoản",
                "Bank transfer confirmed",
                "已确认转账",
                "ยืนยันการโอนเงินแล้ว",
                "Transfer bank dikonfirmasi",
                "Pemindahan bank disahkan",
                "Virement confirmé",
                "Transferencia confirmada");
        reg(Key.TRANSFER_CONFIRMED_BODY,
                "Trung tâm đã nhận được khoản chuyển khoản của bạn.",
                "The centre has received your transfer.",
                "中心已收到您的转账。",
                "ทางศูนย์ได้รับเงินโอนของคุณแล้ว",
                "Pusat telah menerima transfer Anda.",
                "Pusat telah menerima pemindahan anda.",
                "Le centre a bien reçu votre virement.",
                "El centro ha recibido tu transferencia.");
        reg(Key.TRANSFER_REJECTED_TITLE,
                "Ảnh chuyển khoản bị từ chối",
                "Transfer receipt declined",
                "转账凭证被拒绝",
                "หลักฐานการโอนถูกปฏิเสธ",
                "Bukti transfer ditolak",
                "Bukti pemindahan ditolak",
                "Justificatif de virement refusé",
                "Comprobante de transferencia rechazado");
    }

    static {
        reg(Key.POINTS_TOPUP_DONE_TITLE,
                "Nạp điểm thành công",
                "Points topped up",
                "积分充值成功",
                "เติมพอยต์สำเร็จ",
                "Isi ulang poin berhasil",
                "Tambah nilai mata berjaya",
                "Points rechargés",
                "Puntos recargados");
        reg(Key.POINTS_TOPUP_DONE_BODY,
                "Đã cộng %d %s vào ví. Số dư: %d %s.",
                "%d %s added to your wallet. Balance: %d %s.",
                "已向钱包充入 %d %s。余额：%d %s。",
                "เพิ่ม %d %s เข้ากระเป๋าแล้ว ยอดคงเหลือ: %d %s",
                "%d %s ditambahkan ke dompet. Saldo: %d %s.",
                "%d %s ditambah ke dompet. Baki: %d %s.",
                "%d %s ajoutés à votre portefeuille. Solde : %d %s.",
                "Se añadieron %d %s a tu monedero. Saldo: %d %s.");
        reg(Key.POINTS_SPENT_TITLE,
                "Đã trừ điểm",
                "Points spent",
                "积分已扣除",
                "ตัดพอยต์แล้ว",
                "Poin terpakai",
                "Mata telah digunakan",
                "Points débités",
                "Puntos descontados");
        reg(Key.POINTS_SPENT_BODY,
                "Đã trừ %d %s tại %s. Còn %d %s.",
                "%d %s spent at %s. Remaining: %d %s.",
                "已在 %3$s 扣除 %1$d %2$s。剩余：%4$d %5$s。",
                "ใช้ %d %s ที่ %s คงเหลือ %d %s",
                "%d %s terpakai di %s. Sisa: %d %s.",
                "%d %s digunakan di %s. Baki: %d %s.",
                "%d %s débités à %s. Reste : %d %s.",
                "Se descontaron %d %s en %s. Quedan: %d %s.");
        reg(Key.POINTS_BONUS_EXPIRING_TITLE,
                "Điểm thưởng sắp hết hạn",
                "Bonus points expiring soon",
                "奖励积分即将过期",
                "แต้มโบนัสใกล้หมดอายุ",
                "Poin bonus segera kedaluwarsa",
                "Mata bonus hampir tamat tempoh",
                "Points bonus bientôt expirés",
                "Puntos de bonificación por caducar");
        reg(Key.POINTS_BONUS_EXPIRING_BODY,
                "%d %s thưởng sẽ hết hạn từ ngày %s. Dùng trước khi hết hạn nhé.",
                "%d bonus %s expire from %s. Use them before then.",
                "%d %s 奖励积分将于 %s 起过期，请尽快使用。",
                "โบนัส %d %s จะหมดอายุตั้งแต่ %s ใช้ก่อนหมดอายุนะ",
                "%d %s bonus akan kedaluwarsa mulai %s. Gunakan sebelum itu.",
                "%d %s bonus akan tamat tempoh mulai %s. Gunakan sebelum itu.",
                "%d %s bonus expirent à partir du %s. Utilisez-les avant.",
                "%d %s de bonificación caducan desde el %s. Úsalos antes.");
        reg(Key.POINTS_VOIDED_TITLE,
                "Đơn điểm đã huỷ",
                "Points order cancelled",
                "积分订单已取消",
                "ยกเลิกคำสั่งซื้อด้วยพอยต์แล้ว",
                "Pesanan poin dibatalkan",
                "Pesanan mata dibatalkan",
                "Commande en points annulée",
                "Pedido con puntos anulado");
        reg(Key.POINTS_VOIDED_BODY,
                "Đơn #%d đã huỷ, hoàn %d %s vào ví. Số dư: %d %s.",
                "Order #%d was cancelled and %d %s returned to your wallet. Balance: %d %s.",
                "订单 #%d 已取消，%d %s 已退回钱包。余额：%d %s。",
                "คำสั่งซื้อ #%d ถูกยกเลิก คืน %d %s เข้ากระเป๋าแล้ว ยอดคงเหลือ %d %s",
                "Pesanan #%d dibatalkan, %d %s dikembalikan ke dompet. Saldo: %d %s.",
                "Pesanan #%d dibatalkan, %d %s dikembalikan ke dompet. Baki: %d %s.",
                "Commande n°%d annulée, %d %s rendus à votre portefeuille. Solde : %d %s.",
                "Pedido #%d anulado, se devolvieron %d %s a tu monedero. Saldo: %d %s.");
        reg(Key.POINTS_TOPUP_VOIDED_TITLE,
                "Lần nạp điểm đã huỷ", "Points top-up cancelled", "积分充值已取消", "ยกเลิกการเติมพอยต์แล้ว",
                "Isi ulang poin dibatalkan", "Tambah nilai mata dibatalkan", "Recharge de points annulée", "Recarga de puntos cancelada");
        reg(Key.POINTS_TOPUP_VOIDED_BODY,
                "Lần nạp #%d đã bị huỷ. Số dư hiện tại: %d %s.", "Top-up #%d was cancelled. Current balance: %d %s.",
                "充值 #%d 已取消。当前余额：%d %s。", "การเติม #%d ถูกยกเลิก ยอดปัจจุบัน: %d %s",
                "Isi ulang #%d dibatalkan. Saldo saat ini: %d %s.", "Tambah nilai #%d dibatalkan. Baki semasa: %d %s.",
                "La recharge n°%d a été annulée. Solde actuel : %d %s.", "La recarga #%d fue cancelada. Saldo actual: %d %s.");
        reg(Key.POINTS_ADJUSTED_TITLE,
                "Ví điểm đã điều chỉnh", "Points wallet adjusted", "积分钱包已调整", "ปรับกระเป๋าพอยต์แล้ว",
                "Dompet poin disesuaikan", "Dompet mata diselaraskan", "Portefeuille de points ajusté", "Monedero de puntos ajustado");
        reg(Key.POINTS_ADJUSTED_BODY,
                "Điều chỉnh %s%d %s: %s. Số dư: %d %s.", "Adjustment %s%d %s: %s. Balance: %d %s.",
                "调整 %s%d %s：%s。余额：%d %s。", "ปรับ %s%d %s: %s ยอดคงเหลือ: %d %s",
                "Penyesuaian %s%d %s: %s. Saldo: %d %s.", "Pelarasan %s%d %s: %s. Baki: %d %s.",
                "Ajustement %s%d %s : %s. Solde : %d %s.", "Ajuste %s%d %s: %s. Saldo: %d %s.");
        reg(Key.POINTS_WALLET_LOCKED_TITLE,
                "Ví điểm đã khoá", "Points wallet locked", "积分钱包已锁定", "ล็อกกระเป๋าพอยต์แล้ว",
                "Dompet poin dikunci", "Dompet mata dikunci", "Portefeuille de points verrouillé", "Monedero de puntos bloqueado");
        reg(Key.POINTS_WALLET_LOCKED_BODY,
                "Ví điểm đã bị khoá: %s. Liên hệ quầy để được hỗ trợ.", "Your points wallet was locked: %s. Contact the counter for help.",
                "积分钱包已锁定：%s。请联系柜台。", "กระเป๋าพอยต์ถูกล็อก: %s โปรดติดต่อเคาน์เตอร์",
                "Dompet poin dikunci: %s. Hubungi konter untuk bantuan.", "Dompet mata dikunci: %s. Hubungi kaunter untuk bantuan.",
                "Votre portefeuille de points a été verrouillé : %s. Contactez le comptoir.", "Tu monedero de puntos fue bloqueado: %s. Contacta con el mostrador.");
        reg(Key.POINTS_WALLET_UNLOCKED_TITLE,
                "Ví điểm đã mở khoá", "Points wallet unlocked", "积分钱包已解锁", "ปลดล็อกกระเป๋าพอยต์แล้ว",
                "Dompet poin dibuka", "Dompet mata dibuka", "Portefeuille de points déverrouillé", "Monedero de puntos desbloqueado");
        reg(Key.POINTS_WALLET_UNLOCKED_BODY,
                "Ví điểm đã được mở khoá: %s.", "Your points wallet was unlocked: %s.", "积分钱包已解锁：%s。", "ปลดล็อกกระเป๋าพอยต์แล้ว: %s",
                "Dompet poin dibuka: %s.", "Dompet mata dibuka: %s.", "Votre portefeuille de points a été déverrouillé : %s.", "Tu monedero de puntos fue desbloqueado: %s.");
        reg(Key.POINTS_REFUNDED_TITLE,
                "Ví điểm đã đóng", "Points wallet closed", "积分钱包已关闭", "ปิดกระเป๋าพอยต์แล้ว",
                "Dompet poin ditutup", "Dompet mata ditutup", "Portefeuille de points fermé", "Monedero de puntos cerrado");
        reg(Key.POINTS_REFUNDED_BODY,
                "Đã đóng ví: hoàn %d %s nạp và huỷ %d %s thưởng.", "Wallet closed: %d paid %s refunded and %d bonus %s cancelled.",
                "钱包已关闭：退还 %d %s 充值积分，取消 %d %s 奖励积分。", "ปิดกระเป๋าแล้ว: คืน %d %s ที่เติมและยกเลิกโบนัส %d %s",
                "Dompet ditutup: %d %s berbayar dikembalikan dan %d %s bonus dibatalkan.", "Dompet ditutup: %d %s berbayar dipulangkan dan %d %s bonus dibatalkan.",
                "Portefeuille fermé : %d %s payés remboursés et %d %s bonus annulés.", "Monedero cerrado: %d %s pagados reembolsados y %d %s de bonificación cancelados.");
        reg(Key.POINTS_REWARD_TITLE,
                "Bé được thưởng điểm",
                "Your child earned bonus points",
                "孩子获得奖励积分",
                "ลูกได้รับแต้มโบนัส",
                "Anak mendapat poin bonus",
                "Anak mendapat mata bonus",
                "Votre enfant a gagné des points bonus",
                "Tu hijo ganó puntos de bonificación");
        reg(Key.POINTS_REWARD_ATTENDANCE_BODY,
                "%s đi học đủ tháng %s — được thưởng %d %s.",
                "%s attended every class in %s and earned %d %s.",
                "%s 在 %s 全勤，获得 %d %s 奖励。",
                "%s มาเรียนครบเดือน %s ได้รับ %d %s",
                "%s hadir penuh bulan %s dan mendapat %d %s.",
                "%s hadir penuh bulan %s dan mendapat %d %s.",
                "%s a été présent(e) à tous les cours en %s et gagne %d %s.",
                "%s asistió a todas las clases en %s y ganó %d %s.");
        reg(Key.POINTS_REWARD_HOMEWORK_BODY,
                "%s nộp bài đúng hạn — được thưởng %d %s.",
                "%s handed in homework on time and earned %d %s.",
                "%s 按时提交作业，获得 %d %s 奖励。",
                "%s ส่งการบ้านตรงเวลา ได้รับ %d %s",
                "%s mengumpulkan tugas tepat waktu dan mendapat %d %s.",
                "%s menghantar kerja rumah tepat pada masanya dan mendapat %d %s.",
                "%s a rendu ses devoirs à temps et gagne %d %s.",
                "%s entregó la tarea a tiempo y ganó %d %s.");
        reg(Key.POINTS_REWARD_SCORE_BODY,
                "%s được điểm %s — được thưởng %d %s.",
                "%s scored %s and earned %d %s.",
                "%s 获得 %s 的成绩，奖励 %d %s。",
                "%s ได้คะแนน %s ได้รับ %d %s",
                "%s mendapat nilai %s dan mendapat %d %s.",
                "%s mendapat markah %s dan mendapat %d %s.",
                "%s a obtenu %s et gagne %d %s.",
                "%s obtuvo %s y ganó %d %s.");
        reg(Key.POINTS_REWARD_TEACHER_BODY,
                "%s được giáo viên %s thưởng %d %s: %s",
                "%s got %3$d %4$s from teacher %2$s: %5$s",
                "%s 获得 %s 老师奖励的 %d %s：%s",
                "%s ได้รับ %3$d %4$s จากครู %2$s: %5$s",
                "%s mendapat %3$d %4$s dari guru %2$s: %5$s",
                "%s mendapat %3$d %4$s daripada guru %2$s: %5$s",
                "%s a reçu %3$d %4$s de l'enseignant %2$s : %5$s",
                "%s recibió %3$d %4$s del profesor %2$s: %5$s");
        reg(Key.POINTS_REWARD_REPORT_BODY,
                "Báo cáo học tập của %s đạt %s — được thưởng %d %s.",
                "%s's learning report reached %s and earned %d %s.",
                "%s 的学习报告达到 %s，奖励 %d %s。",
                "รายงานการเรียนของ %s ได้ %s ได้รับ %d %s",
                "Laporan belajar %s mencapai %s dan mendapat %d %s.",
                "Laporan pembelajaran %s mencapai %s dan mendapat %d %s.",
                "Le bilan de %s atteint %s et gagne %d %s.",
                "El informe de aprendizaje de %s alcanzó %s y ganó %d %s.");
        reg(Key.POINTS_STAFF_ALLOWANCE_TITLE,
                "Điểm phúc lợi tháng",
                "Monthly staff points",
                "每月员工积分",
                "คะแนนสวัสดิการประจำเดือน",
                "Poin bulanan staf",
                "Mata bulanan staf",
                "Points mensuels du personnel",
                "Puntos mensuales del personal");
        reg(Key.POINTS_STAFF_ALLOWANCE_BODY,
                "Bạn nhận %d %s phúc lợi tháng %s.",
                "You received %d %s of staff points for %s.",
                "您已收到 %3$s 月的 %1$d %2$s 员工积分。",
                "คุณได้รับ %d %s สวัสดิการเดือน %s",
                "Anda menerima %d %s poin staf untuk %s.",
                "Anda menerima %d %s mata staf untuk %s.",
                "Vous avez reçu %d %s de points du personnel pour %s.",
                "Recibiste %d %s de puntos del personal de %s.");
    }

    /** Chuỗi thuần, không tham số. */
    static {
        reg(Key.GUARANTEE_TITLE,
                "Cam kết đầu ra",
                "Outcome guarantee",
                "结果保障",
                "การรับประกันผลลัพธ์",
                "Jaminan hasil",
                "Jaminan hasil",
                "Garantie de résultat",
                "Garantía de resultados");
        reg(Key.GUARANTEE_OPENED_BODY,
                "Bé đã hoàn thành lớp %s. Để được xét cam kết đầu ra, hãy gửi kết quả cho trung tâm trước ngày %s.",
                "Your child has completed %s. To be covered by the outcome guarantee, send the result to the centre by %s.",
                "孩子已完成 %s 课程。如需适用结果保障，请在 %s 前向中心提交成绩。",
                "บุตรหลานเรียนจบ %s แล้ว หากต้องการใช้การรับประกันผลลัพธ์ กรุณาส่งผลสอบให้ศูนย์ภายในวันที่ %s",
                "Anak Anda telah menyelesaikan %s. Untuk mendapat jaminan hasil, kirim hasilnya ke pusat sebelum %s.",
                "Anak anda telah menamatkan %s. Untuk mendapat jaminan hasil, hantar keputusan kepada pusat sebelum %s.",
                "Votre enfant a terminé %s. Pour bénéficier de la garantie de résultat, transmettez le résultat au centre avant le %s.",
                "Su hijo ha completado %s. Para acogerse a la garantía de resultados, envíe el resultado al centro antes del %s.");
        reg(Key.GUARANTEE_ACHIEVED_BODY,
                "Chúc mừng! Bé đã đạt kết quả đầu ra sau lớp %s.",
                "Congratulations! Your child reached the target result after %s.",
                "恭喜！孩子在 %s 之后已达到目标成绩。",
                "ขอแสดงความยินดี! บุตรหลานทำผลลัพธ์ถึงเป้าหมายหลังเรียน %s",
                "Selamat! Anak Anda mencapai hasil target setelah %s.",
                "Tahniah! Anak anda mencapai keputusan sasaran selepas %s.",
                "Félicitations ! Votre enfant a atteint le résultat visé après %s.",
                "¡Enhorabuena! Su hijo alcanzó el resultado objetivo tras %s.");
        reg(Key.GUARANTEE_RETAKE_BODY,
                "Kết quả đầu ra của bé sau lớp %s chưa đạt. Trung tâm cấp quyền học lại miễn phí, dùng trước ngày %s.",
                "Your child's result after %s did not reach the target. The centre grants a free retake, to be used by %s.",
                "孩子在 %s 之后的成绩未达标。中心提供免费重读机会，请在 %s 前使用。",
                "ผลลัพธ์ของบุตรหลานหลังเรียน %s ยังไม่ถึงเป้าหมาย ศูนย์ให้สิทธิ์เรียนซ้ำฟรี ใช้ได้ภายในวันที่ %s",
                "Hasil anak Anda setelah %s belum mencapai target. Pusat memberikan hak belajar ulang gratis, gunakan sebelum %s.",
                "Keputusan anak anda selepas %s belum mencapai sasaran. Pusat memberikan hak belajar semula percuma, gunakan sebelum %s.",
                "Le résultat de votre enfant après %s n'a pas atteint l'objectif. Le centre accorde une reprise gratuite, à utiliser avant le %s.",
                "El resultado de su hijo tras %s no alcanzó el objetivo. El centro concede una repetición gratuita, que debe usarse antes del %s.");
        reg(Key.GUARANTEE_NOT_ELIGIBLE_BODY,
                "Bé chưa đủ điều kiện của cam kết đầu ra ở lớp %s nên chưa có quyền học lại miễn phí. Liên hệ trung tâm để biết chi tiết.",
                "Your child did not meet the conditions of the outcome guarantee for %s, so no free retake applies. Contact the centre for details.",
                "孩子未满足 %s 的结果保障条件，因此不适用免费重读。详情请联系中心。",
                "บุตรหลานยังไม่ผ่านเงื่อนไขการรับประกันผลลัพธ์ของ %s จึงยังไม่ได้สิทธิ์เรียนซ้ำฟรี ติดต่อศูนย์เพื่อสอบถามรายละเอียด",
                "Anak Anda belum memenuhi syarat jaminan hasil untuk %s sehingga belum berhak belajar ulang gratis. Hubungi pusat untuk detail.",
                "Anak anda belum memenuhi syarat jaminan hasil untuk %s, maka tiada hak belajar semula percuma. Hubungi pusat untuk butiran.",
                "Votre enfant n'a pas rempli les conditions de la garantie de résultat pour %s ; aucune reprise gratuite ne s'applique. Contactez le centre.",
                "Su hijo no cumplió las condiciones de la garantía de resultados de %s, por lo que no corresponde una repetición gratuita. Contacte con el centro.");
        reg(Key.GUARANTEE_DEADLINE_BODY,
                "Sắp hết hạn gửi kết quả đầu ra của lớp %s (hạn %s). Gửi sớm để không mất quyền lợi cam kết.",
                "The deadline to send the result for %s is near (%s). Send it soon so the guarantee does not lapse.",
                "%s 的成绩提交期限将至（%s）。请尽快提交，以免失去保障权益。",
                "ใกล้ครบกำหนดส่งผลลัพธ์ของ %s (กำหนด %s) กรุณาส่งโดยเร็วเพื่อไม่ให้สิทธิ์การรับประกันหมดอายุ",
                "Batas waktu mengirim hasil untuk %s hampir tiba (%s). Kirim segera agar jaminan tidak hangus.",
                "Tarikh akhir menghantar keputusan untuk %s hampir tiba (%s). Hantar segera supaya jaminan tidak luput.",
                "La date limite pour transmettre le résultat de %s approche (%s). Envoyez-le rapidement pour ne pas perdre la garantie.",
                "Se acerca el plazo para enviar el resultado de %s (%s). Envíelo pronto para no perder la garantía.");
    }

    static {
        reg(Key.REPORT_ACK_TITLE,
                "Học bạ cần xác nhận",
                "Report card to confirm",
                "成绩册待确认",
                "สมุดรายงานผลรอการยืนยัน",
                "Rapor perlu dikonfirmasi",
                "Laporan perlu disahkan",
                "Bulletin à confirmer",
                "Boletín por confirmar");
        reg(Key.REPORT_ACK_BODY,
                "Học bạ %s (%s) đã phát hành. Vui lòng mở ứng dụng, xem và bấm \"Đã xem\".",
                "The report card of %s (%s) has been released. Please open the app, read it and tap \"I have seen it\".",
                "%s（%s）的成绩册已发布。请打开应用查看并点击“我已查看”。",
                "สมุดรายงานผลของ %s (%s) เผยแพร่แล้ว โปรดเปิดแอป อ่าน และกด \"ฉันดูแล้ว\"",
                "Rapor %s (%s) sudah dirilis. Buka aplikasi, baca, lalu ketuk \"Sudah dilihat\".",
                "Laporan %s (%s) telah dikeluarkan. Sila buka aplikasi, baca dan tekan \"Sudah dilihat\".",
                "Le bulletin de %s (%s) est publié. Ouvrez l’application, lisez-le et appuyez sur « J’ai vu ».",
                "El boletín de %s (%s) se ha publicado. Abra la aplicación, léalo y pulse «Lo he visto».");
    }

    public static String t(String lang, Key key) {
        Map<Key, String> table = BY_LANG.get(normalize(lang));
        if (table == null) table = BY_LANG.get(FALLBACK);
        String value = table.get(key);
        // Thiếu bản dịch của MỘT key (soạn sót) không được làm rỗng cả thông báo.
        return value != null ? value : BY_LANG.get(FALLBACK).get(key);
    }

    /** Chuỗi có tham số — template dùng cú pháp {@code String.format}. */
    public static String t(String lang, Key key, Object... args) {
        return String.format(t(lang, key), args);
    }

    /**
     * Số tiền hiển thị cho phụ huynh.
     *
     * <p>WHY nằm ở đây chứ không phải trong service: trước đây có HAI bản
     * {@code formatMoney} riêng ({@code RegistrationServiceImpl},
     * {@code TuitionChargeServiceImpl}) và chúng đã lệch nhau — bản của
     * Registration làm tròn về số nguyên nên gói 120.50 SGD của center quốc tế bị
     * hiển thị sai. Một chỗ duy nhất thì không lệch được nữa.</p>
     *
     * <p><b>Không dùng {@code longValueExact()}:</b> hàm này chạy TRONG transaction
     * tạo payment intent, SAU khi link đã được tạo ở phía vendor. Một
     * {@code ArithmeticException} vì gói 120.50 SGD sẽ rollback cả transaction, mất bản
     * ghi intent trong khi link ngoài kia vẫn sống. Định dạng một dòng thông báo không
     * bao giờ được phép làm hỏng nghiệp vụ tiền.</p>
     *
     * <p>VND không có phần lẻ nên làm tròn về đơn vị và gắn hậu tố "đ" quen mắt;
     * mọi đồng tiền khác giữ nguyên phần lẻ và hiển thị mã ISO — an toàn cho cả
     * đồng tiền chưa từng gặp.</p>
     */
    public static String formatMoney(BigDecimal amount, String currencyCode, String lang) {
        if (amount == null) return "";
        Locale locale = localeOf(lang);
        if (currencyCode == null || "VND".equalsIgnoreCase(currencyCode)) {
            return NumberFormat.getInstance(locale)
                    .format(amount.setScale(0, RoundingMode.HALF_UP)) + "đ";
        }
        return NumberFormat.getInstance(locale).format(amount.stripTrailingZeros())
                + " " + currencyCode.toUpperCase();
    }

    private static Locale localeOf(String lang) {
        return switch (normalize(lang)) {
            case "vi" -> Locale.forLanguageTag("vi-VN");
            case "zh" -> Locale.forLanguageTag("zh-CN");
            case "th" -> Locale.forLanguageTag("th-TH");
            case "id" -> Locale.forLanguageTag("id-ID");
            case "ms" -> Locale.forLanguageTag("ms-MY");
            case "fr" -> Locale.forLanguageTag("fr-FR");
            case "es" -> Locale.forLanguageTag("es-ES");
            default -> Locale.US;
        };
    }

    private static String normalize(String lang) {
        return lang == null ? FALLBACK : lang.trim().toLowerCase();
    }
}
