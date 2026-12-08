package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.repositories.CrmFormSubmissionRepository;
import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Thư của form sự kiện (Phase F2): xác nhận, vào danh sách chờ, được đôn lên, huỷ, nhắc trước giờ.
 *
 * <p>WHY đi qua SMTP {@link EmailService} thay vì outbox CRM: thư xác nhận cần đính kèm file {@code .ics}, mà outbox CRM chưa
 * đính kèm được; thư cũng là thư giao dịch (người ta vừa đăng ký), không phải chiến dịch nên không cần huỷ đăng ký.</p>
 *
 * <p>WHY gửi sau commit: thư không được nói tới một vé chưa lưu (giao dịch lùi thì khách nhận thư về vé không tồn tại). Lỗi
 * gửi chỉ ghi log và để {@code confirmation_sent_at} trống, staff thấy và bấm "Gửi lại vé".</p>
 *
 * <p>Chữ hệ thống dịch sẵn 8 ngôn ngữ theo {@code form.locale}; ngôn ngữ lạ rơi về tiếng Anh. Giờ hiện theo múi giờ sự kiện.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CrmFormMailer {

    public enum Kind { REGISTERED, WAITLISTED, PROMOTED, CANCELLED, REMINDER }

    /** Ảnh chụp mọi thứ thư cần, dựng lúc còn trong giao dịch để afterCommit không đụng vào thực thể đã tách khỏi phiên. */
    public record Ticket(Integer formId, String slug, String title, String locale, OffsetDateTime startsAt, OffsetDateTime endsAt,
                         String timezone, String location, String onlineUrl, Long submissionId, String token, String code,
                         String toEmail, String name, CrmFormTheme.Theme theme) {
        /** Thương hiệu của sự kiện cho khung thư; null khi form không đặt giao diện riêng. */
        EmailLayout.Brand brand() {
            return theme == null || theme.isEmpty() ? null
                    : new EmailLayout.Brand(theme.logoUrl(), theme.accentColor(), theme.backgroundColor(), theme.footerText(), title);
        }
    }

    private final EmailService emailService;
    private final CrmFormConfig config;
    private final CrmFormSubmissionRepository submissions;

    // Chỉ số chuỗi: xem T[] bên dưới.
    private static final int REG_SUBJECT = 0, REG_INTRO = 1, WAIT_SUBJECT = 2, WAIT_INTRO = 3, PROMO_SUBJECT = 4, PROMO_INTRO = 5,
            CANCEL_SUBJECT = 6, CANCEL_INTRO = 7, REM_SUBJECT = 8, REM_INTRO = 9, WHEN = 10, WHERE = 11, ONLINE = 12, CODE = 13,
            VIEW_TICKET = 14, ADD_CAL = 15, ICS_NOTE = 16, CANCEL_HINT = 17, HELLO = 18;

    private static final Map<String, String[]> T = Map.of(
            "en", new String[]{"You're registered: %s", "Thank you for registering. Your seat is confirmed.",
                    "You're on the waitlist: %s", "The event is full for now. You are on the waitlist and we will email you as soon as a seat opens.",
                    "A seat opened up: %s", "A seat became available and you are now registered.",
                    "Registration cancelled: %s", "Your registration has been cancelled.",
                    "Reminder: %s", "The event starts soon.",
                    "When", "Where", "Online link", "Ticket code", "View ticket and QR code", "Add to Google Calendar",
                    "A calendar file (.ics) is attached to this email.",
                    "Can't make it? Open your ticket and cancel so someone else can take your seat.", "Hello %s,"},
            "vi", new String[]{"Bạn đã đăng ký: %s", "Cảm ơn bạn đã đăng ký. Chỗ của bạn đã được giữ.",
                    "Bạn đang trong danh sách chờ: %s", "Sự kiện hiện đã đủ chỗ. Bạn đang trong danh sách chờ, khi có chỗ trống chúng tôi sẽ gửi thư báo ngay.",
                    "Bạn đã có chỗ: %s", "Có chỗ trống và bạn đã được xếp vào danh sách tham dự.",
                    "Đã huỷ đăng ký: %s", "Đăng ký của bạn đã được huỷ.",
                    "Nhắc lịch: %s", "Sự kiện sắp diễn ra.",
                    "Thời gian", "Địa điểm", "Link tham dự online", "Mã vé", "Xem vé và mã QR", "Thêm vào Google Calendar",
                    "Tệp lịch (.ics) đính kèm thư này.",
                    "Không đi được? Mở vé và bấm huỷ để nhường chỗ cho người khác.", "Chào %s,"},
            "zh", new String[]{"报名成功：%s", "感谢您的报名，您的座位已确认。",
                    "您已进入候补名单：%s", "活动目前已满员。您在候补名单中，一旦有空位我们会立即发邮件通知您。",
                    "您已获得名额：%s", "有空位释放，您已成功报名。",
                    "报名已取消：%s", "您的报名已取消。",
                    "活动提醒：%s", "活动即将开始。",
                    "时间", "地点", "线上链接", "票号", "查看电子票和二维码", "添加到 Google 日历",
                    "本邮件附有日历文件（.ics）。",
                    "无法参加？请打开电子票并取消，把名额让给其他人。", "%s，您好，"},
            "th", new String[]{"ลงทะเบียนสำเร็จ: %s", "ขอบคุณที่ลงทะเบียน ที่นั่งของคุณได้รับการยืนยันแล้ว",
                    "คุณอยู่ในรายชื่อสำรอง: %s", "ขณะนี้กิจกรรมเต็มแล้ว คุณอยู่ในรายชื่อสำรอง หากมีที่ว่างเราจะแจ้งทางอีเมลทันที",
                    "คุณได้ที่นั่งแล้ว: %s", "มีที่นั่งว่างและคุณได้รับการลงทะเบียนแล้ว",
                    "ยกเลิกการลงทะเบียนแล้ว: %s", "การลงทะเบียนของคุณถูกยกเลิกแล้ว",
                    "แจ้งเตือน: %s", "กิจกรรมใกล้จะเริ่มแล้ว",
                    "เวลา", "สถานที่", "ลิงก์ออนไลน์", "รหัสตั๋ว", "ดูตั๋วและคิวอาร์โค้ด", "เพิ่มใน Google Calendar",
                    "แนบไฟล์ปฏิทิน (.ics) มากับอีเมลนี้",
                    "มาไม่ได้? เปิดตั๋วแล้วกดยกเลิกเพื่อเปิดที่นั่งให้ผู้อื่น", "สวัสดี %s"},
            "id", new String[]{"Pendaftaran berhasil: %s", "Terima kasih telah mendaftar. Kursi Anda sudah dikonfirmasi.",
                    "Anda masuk daftar tunggu: %s", "Acara saat ini penuh. Anda masuk daftar tunggu dan kami akan mengirim email begitu ada kursi kosong.",
                    "Kursi tersedia untuk Anda: %s", "Ada kursi kosong dan Anda kini terdaftar.",
                    "Pendaftaran dibatalkan: %s", "Pendaftaran Anda telah dibatalkan.",
                    "Pengingat: %s", "Acara akan segera dimulai.",
                    "Waktu", "Lokasi", "Tautan online", "Kode tiket", "Lihat tiket dan kode QR", "Tambahkan ke Google Calendar",
                    "File kalender (.ics) terlampir pada email ini.",
                    "Tidak bisa hadir? Buka tiket dan batalkan agar kursi bisa dipakai orang lain.", "Halo %s,"},
            "ms", new String[]{"Pendaftaran berjaya: %s", "Terima kasih kerana mendaftar. Tempat duduk anda telah disahkan.",
                    "Anda dalam senarai menunggu: %s", "Acara ini penuh buat masa ini. Anda dalam senarai menunggu dan kami akan menghantar e-mel sebaik sahaja ada tempat kosong.",
                    "Tempat tersedia untuk anda: %s", "Tempat kosong tersedia dan anda kini berdaftar.",
                    "Pendaftaran dibatalkan: %s", "Pendaftaran anda telah dibatalkan.",
                    "Peringatan: %s", "Acara akan bermula tidak lama lagi.",
                    "Masa", "Lokasi", "Pautan dalam talian", "Kod tiket", "Lihat tiket dan kod QR", "Tambah ke Google Calendar",
                    "Fail kalendar (.ics) dilampirkan pada e-mel ini.",
                    "Tidak dapat hadir? Buka tiket dan batalkan supaya orang lain boleh mengambil tempat anda.", "Hai %s,"},
            "fr", new String[]{"Inscription confirmée : %s", "Merci pour votre inscription. Votre place est confirmée.",
                    "Vous êtes sur liste d'attente : %s", "L'événement est complet pour le moment. Vous êtes sur liste d'attente et nous vous écrirons dès qu'une place se libère.",
                    "Une place s'est libérée : %s", "Une place s'est libérée et vous êtes maintenant inscrit(e).",
                    "Inscription annulée : %s", "Votre inscription a été annulée.",
                    "Rappel : %s", "L'événement commence bientôt.",
                    "Date et heure", "Lieu", "Lien en ligne", "Code du billet", "Voir le billet et le code QR", "Ajouter à Google Agenda",
                    "Un fichier d'agenda (.ics) est joint à cet e-mail.",
                    "Vous ne pouvez pas venir ? Ouvrez votre billet et annulez pour libérer votre place.", "Bonjour %s,"},
            "es", new String[]{"Inscripción confirmada: %s", "Gracias por inscribirte. Tu plaza está confirmada.",
                    "Estás en la lista de espera: %s", "El evento está completo por ahora. Estás en la lista de espera y te escribiremos en cuanto se libere una plaza.",
                    "Se liberó una plaza: %s", "Se liberó una plaza y ya estás inscrito/a.",
                    "Inscripción cancelada: %s", "Tu inscripción ha sido cancelada.",
                    "Recordatorio: %s", "El evento empieza pronto.",
                    "Fecha y hora", "Lugar", "Enlace en línea", "Código de entrada", "Ver entrada y código QR", "Añadir a Google Calendar",
                    "Se adjunta un archivo de calendario (.ics) a este correo.",
                    "¿No puedes asistir? Abre tu entrada y cancela para liberar tu plaza.", "Hola %s,"});

    private static String[] texts(String locale) {
        return T.getOrDefault(locale == null ? "en" : locale.toLowerCase(Locale.ROOT), T.get("en"));
    }

    /** Link tới trang vé công khai của một vé. */
    public String ticketUrl(String slug, String token) {
        return config.publicUrl(slug) + "/t/" + token;
    }

    /** Gửi (sau commit nếu đang trong giao dịch). Không ném lỗi: thư hỏng không được làm hỏng đăng ký. */
    public void send(Kind kind, Ticket t) {
        if (t.toEmail() == null || t.toEmail().isBlank()) return;
        Runnable job = () -> deliver(kind, t);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    job.run();
                }
            });
        } else {
            job.run();
        }
    }

    private void deliver(Kind kind, Ticket t) {
        try {
            String[] x = texts(t.locale());
            String subject = String.format(x[switch (kind) {
                case REGISTERED -> REG_SUBJECT;
                case WAITLISTED -> WAIT_SUBJECT;
                case PROMOTED -> PROMO_SUBJECT;
                case CANCELLED -> CANCEL_SUBJECT;
                case REMINDER -> REM_SUBJECT;
            }], t.title());
            String intro = x[switch (kind) {
                case REGISTERED -> REG_INTRO;
                case WAITLISTED -> WAIT_INTRO;
                case PROMOTED -> PROMO_INTRO;
                case CANCELLED -> CANCEL_INTRO;
                case REMINDER -> REM_INTRO;
            }];
            boolean seated = kind == Kind.REGISTERED || kind == Kind.PROMOTED || kind == Kind.REMINDER;
            String details = details(kind, t, x, seated);
            String html = EmailLayout.wrap(EmailLayout.esc(t.title()), body(kind, t, x, intro, details, seated), t.brand());
            if (seated) {
                byte[] ics = CrmIcsBuilder.build("crm-form-" + t.formId() + "-" + t.submissionId() + "@moovpark.com", t.title(),
                        null, t.location(), t.startsAt(), t.endsAt(),
                        ticketUrl(t.slug(), t.token()), OffsetDateTime.now());
                emailService.sendEmailWithAttachment(t.toEmail(), subject, html, "event.ics", ics, "text/calendar; charset=UTF-8; method=PUBLISH");
            } else {
                emailService.sendEmail(t.toEmail(), subject, html);
            }
            if (kind == Kind.REGISTERED || kind == Kind.WAITLISTED || kind == Kind.PROMOTED) {
                submissions.markConfirmationSent(t.submissionId(), LocalDateTime.now());
            }
        } catch (RuntimeException ex) {
            log.warn("[CRM-FORM] gửi thư sự kiện {} lỗi: {}", kind, ex.getClass().getSimpleName());
        }
    }

    private String body(Kind kind, Ticket t, String[] x, String intro, String details, boolean seated) {
        StringBuilder sb = new StringBuilder();
        String name = t.name() == null || t.name().isBlank() ? "" : t.name();
        if (!name.isEmpty()) sb.append(EmailLayout.p(EmailLayout.esc(String.format(x[HELLO], name))));
        sb.append(EmailLayout.p(EmailLayout.esc(intro)));
        sb.append(details);
        if (kind != Kind.CANCELLED) {
            sb.append(EmailLayout.button(EmailLayout.esc(ticketUrl(t.slug(), t.token())), EmailLayout.esc(x[VIEW_TICKET]),
                    t.theme() == null ? null : t.theme().accentColor()));
        }
        if (seated) {
            String cal = CrmIcsBuilder.googleCalendarUrl(t.title(), null, t.location(), t.startsAt(), t.endsAt());
            sb.append(EmailLayout.small("<a href=\"" + EmailLayout.esc(cal) + "\">" + EmailLayout.esc(x[ADD_CAL]) + "</a><br>"
                    + EmailLayout.esc(x[ICS_NOTE])));
        }
        if (kind == Kind.REGISTERED || kind == Kind.PROMOTED || kind == Kind.WAITLISTED) {
            sb.append(EmailLayout.small(EmailLayout.esc(x[CANCEL_HINT])));
        }
        return sb.toString();
    }

    private String details(Kind kind, Ticket t, String[] x, boolean seated) {
        List<String> rows = new ArrayList<>();
        rows.add(EmailLayout.esc(x[WHEN]));
        rows.add(EmailLayout.esc(formatWhen(t.startsAt(), t.endsAt(), t.timezone(), t.locale())));
        if (t.location() != null && !t.location().isBlank()) {
            rows.add(EmailLayout.esc(x[WHERE]));
            rows.add(EmailLayout.esc(t.location()));
        }
        // Link họp online chỉ gửi cho người đã có chỗ: người chờ hoặc đã huỷ không cần và không nên có.
        if (seated && t.onlineUrl() != null && !t.onlineUrl().isBlank()) {
            rows.add(EmailLayout.esc(x[ONLINE]));
            rows.add("<a href=\"" + EmailLayout.esc(t.onlineUrl()) + "\">" + EmailLayout.esc(t.onlineUrl()) + "</a>");
        }
        if (kind != Kind.CANCELLED && t.code() != null) {
            rows.add(EmailLayout.esc(x[CODE]));
            rows.add(EmailLayout.esc(t.code()));
        }
        return EmailLayout.table(rows.toArray(new String[0]));
    }

    /** Giờ bắt đầu (và kết thúc) theo múi giờ sự kiện, kèm tên múi giờ để người ở nước khác không đọc nhầm. */
    static String formatWhen(OffsetDateTime start, OffsetDateTime end, String timezone, String locale) {
        ZoneId zone = ZoneId.of(timezone);
        Locale loc = Locale.forLanguageTag(locale == null ? "en" : locale);
        DateTimeFormatter full = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT).withLocale(loc);
        String from = start.atZoneSameInstant(zone).format(full);
        if (end == null) return from + " (" + timezone + ")";
        var s = start.atZoneSameInstant(zone);
        var e = end.atZoneSameInstant(zone);
        String to = s.toLocalDate().equals(e.toLocalDate())
                ? e.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(loc))
                : e.format(full);
        return from + " – " + to + " (" + timezone + ")";
    }
}
