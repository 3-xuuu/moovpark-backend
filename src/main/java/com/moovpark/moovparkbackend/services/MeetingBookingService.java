package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Investment;
import com.moovpark.moovparkbackend.models.MeetingBooking;
import com.moovpark.moovparkbackend.models.User;
import com.moovpark.moovparkbackend.repositories.InvestmentRepository;
import com.moovpark.moovparkbackend.repositories.MeetingBookingRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * MeetingBookingService — đặt lịch hẹn họp investor ↔ MoovPark qua HybeLive.
 *
 * <h3>Luồng đặt lịch:</h3>
 * <ol>
 *   <li>Persist booking (PENDING) để có id.</li>
 *   <li>Reserve phòng HybeLive ({@code POST /api/sessions}) với
 *       {@code sub = "moovpark:booking:<id>"} — lấy code + deep link.</li>
 *   <li>Gửi 2 email: (a) thông báo admin nội bộ, (b) xác nhận cho investor kèm
 *       mã phòng / link join.</li>
 * </ol>
 *
 * <p><b>WHY reserve phòng ở bước riêng (sau persist):</b> cần id booking để
 * namespace sub phòng. Nếu reserve lỗi (HybeLive down) thì booking VẪN lưu được
 * (code = null) → admin xử lý tay, không mất yêu cầu của khách.</p>
 *
 * <p><b>WHY không gọi {@code HybeLiveController}:</b> controller đó gate
 * {@code TEACHER}. Investor không phải teacher → gọi thẳng
 * {@link HybeLiveSessionClient} (không role-gated, chỉ cần signing key server).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MeetingBookingService {

    private final MeetingBookingRepository bookingRepository;
    private final InvestmentRepository investmentRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;

    /** Email nội bộ nhận thông báo có người đặt lịch (CC / fallback khi chưa gán sales). */
    @Value("${app.booking.notify-email:trantandatt03@gmail.com}")
    private String notifyEmail;

    /** Base URL portal investor — build link join trong email "phòng đã mở". */
    @Value("${app.portal.url:https://portal.moovpark.com}")
    private String portalUrl;

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /**
     * Tạo booking + reserve phòng + gửi mail.
     *
     * @param investmentId id hồ sơ investor (null nếu khách ẩn danh)
     * @param fullName     tên người đặt
     * @param email        email người đặt (nhận mail xác nhận + dùng để investor xem lại)
     * @param phone        điện thoại (optional)
     * @param scheduledAt  thời điểm hẹn
     * @param durationMin  thời lượng (phút)
     * @param note         nội dung / agenda
     */
    @Transactional
    public MeetingBooking createBooking(Integer investmentId, String fullName, String email,
                                        String phone, LocalDateTime scheduledAt,
                                        int durationMin, String note) {

        MeetingBooking booking = MeetingBooking.builder()
                .investmentId(investmentId)
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .scheduledAt(scheduledAt)
                .durationMinutes(durationMin > 0 ? durationMin : 30)
                .note(note)
                .status("PENDING")
                .build();
        booking = bookingRepository.save(booking); // có id

        // KHÔNG reserve phòng lúc đặt: lịch hẹn có thể 7 ngày sau mới họp → phòng
        // reserve trước sẽ để không / hết hạn vô nghĩa. Phòng sinh lúc admin Start
        // (markLive). Lúc đặt chỉ persist + gửi mail xác nhận.
        sendBookingEmails(booking);
        return booking;
    }

    /** Đổi trạng thái booking (admin). Trả null nếu không tìm thấy. */
    @Transactional
    public MeetingBooking updateStatus(Integer id, String status) {
        return bookingRepository.findById(id).map(b -> {
            b.setStatus(status);
            return bookingRepository.save(b);
        }).orElse(null);
    }

    /**
     * Admin đã Start phòng (host) → gắn code HybeLive vào booking, set status LIVE,
     * và gửi mail "phòng đã mở" kèm link join cho investor (vì lúc họp có thể họ
     * KHÔNG đang mở portal — đặt từ 7 ngày trước).
     *
     * @param id        booking id
     * @param code      mã phòng HybeLive admin vừa tạo (SignalR CreateSession trả về)
     * @param deepLink  deep link app (optional)
     * @return booking đã cập nhật, null nếu không tìm thấy
     */
    @Transactional
    public MeetingBooking markLive(Integer id, String code, String deepLink) {
        return bookingRepository.findById(id).map(b -> {
            b.setHybeliveCode(code);
            b.setHybeliveDeepLink(deepLink);
            b.setStatus("LIVE");
            MeetingBooking saved = bookingRepository.save(b);
            sendLiveEmail(saved);
            return saved;
        }).orElse(null);
    }

    // ──────────────────── SALES PHỤ TRÁCH ────────────────────

    /**
     * Email của sales đang phụ trách hồ sơ investor đứng sau booking, null nếu chưa gán.
     *
     * <p><b>WHY resolve trong service (không nhận qua tham số):</b> {@link #markLive}
     * chỉ có booking id — controller admin không biết investor nào. Đặt ở đây thì cả
     * lúc đặt lịch lẫn lúc mở phòng đều dùng chung một đường, không lệch nhau.</p>
     *
     * <p>Thứ tự khớp {@code PortalSuccessManagerController}: chỉ đi theo
     * {@code assignedSalesId} — SuccessManager cũ là danh thiếp, không có mailbox
     * vận hành nên không dùng làm địa chỉ nhận thông báo nội bộ.</p>
     */
    private String resolveSalesEmail(MeetingBooking b) {
        if (b.getInvestmentId() == null) return null;
        Investment investor = investmentRepository.findById(b.getInvestmentId()).orElse(null);
        if (investor == null || investor.getAssignedSalesId() == null) return null;
        User sales = userRepository.findById(Math.toIntExact(investor.getAssignedSalesId())).orElse(null);
        if (sales == null) return null;
        String mail = sales.getEmail();
        return (mail != null && !mail.isBlank()) ? mail : null;
    }

    // ──────────────────── EMAIL ────────────────────

    /** Lúc ĐẶT lịch — thông báo sales phụ trách (CC admin) + xác nhận investor. */
    private void sendBookingEmails(MeetingBooking b) {
        String when = b.getScheduledAt() != null ? b.getScheduledAt().format(FMT) : "—";

        // (a) Thông báo nội bộ — ai đặt, khi nào, để chủ động Start đúng giờ.
        // Ưu tiên sales đang phụ trách; admin luôn nhận bản sao để không mất dấu
        // yêu cầu khi sales nghỉ / chưa gán ai.
        String salesEmail = resolveSalesEmail(b);
        String ownerLine = salesEmail != null
                ? "<p style=\"color:#4f46e5\"><b>This investor is assigned to you.</b></p>"
                : "<p style=\"color:#b45309\"><b>No sales owner assigned to this profile yet.</b></p>";
        String adminHtml = """
                <h2>New meeting booking from the Investor Portal</h2>
                %s
                <p><b>Booked by:</b> %s (%s%s)</p>
                <p><b>Scheduled:</b> %s — %d minutes</p>
                <p><b>Note:</b><br/>%s</p>
                <hr/><p style="color:#888">Booking #%d • Go to Admin → Meeting Bookings and hit Start at the scheduled time to open the room.</p>
                """.formatted(
                ownerLine,
                esc(b.getFullName()), esc(b.getEmail()),
                b.getPhone() != null ? " • " + esc(b.getPhone()) : "",
                when, b.getDurationMinutes(),
                b.getNote() != null ? esc(b.getNote()) : "—",
                b.getId());
        String subject = "📅 New meeting booking #" + b.getId() + " — " + b.getFullName();
        // EmailService không có API CC → gửi 2 lượt (fire-and-forget, @Async).
        if (salesEmail != null) emailService.sendEmail(salesEmail, subject, adminHtml);
        emailService.sendEmail(notifyEmail, subject, adminHtml);

        // (b) Xác nhận cho investor — chưa có link join (phòng mở lúc đến giờ).
        String userHtml = """
                <h2>Your meeting is booked</h2>
                <p>Hi %s,</p>
                <p>We have received your meeting request:</p>
                <p><b>Scheduled:</b> %s (%d minutes)</p>
                <p>At the scheduled time, the MoovPark team will open the room and you will receive
                an email <b>with the join link</b>. You can also track this booking in the Portal.</p>
                <p>Best regards,<br/>MoovPark Team</p>
                """.formatted(esc(b.getFullName()), when, b.getDurationMinutes());
        emailService.sendEmail(b.getEmail(), "Your MoovPark meeting is confirmed", userHtml);
    }

    /** Lúc admin START phòng — gửi link join cho investor (có thể họ không đang ở Portal). */
    private void sendLiveEmail(MeetingBooking b) {
        // Link đưa investor vào trang join của portal, mang theo code phòng.
        String joinUrl = portalUrl + "/meeting?code=" + (b.getHybeliveCode() != null ? b.getHybeliveCode() : "");
        String html = """
                <h2>Your meeting room is open 🎥</h2>
                <p>Hi %s,</p>
                <p>The MoovPark team is ready for your meeting. Click to join:</p>
                <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Join now</a></p>
                <p>Or open the Portal and enter room code: <b>%s</b></p>
                <p>Best regards,<br/>MoovPark Team</p>
                """.formatted(esc(b.getFullName()), joinUrl, esc(b.getHybeliveCode()));
        emailService.sendEmail(b.getEmail(), "🎥 Your MoovPark meeting room is open — join now", html);

        // Sales phụ trách nhận bản sao: phòng mở rồi thì họ vào cùng khách được ngay,
        // không phải chờ admin báo tay.
        String salesEmail = resolveSalesEmail(b);
        if (salesEmail != null) {
            String salesHtml = """
                    <h2>Meeting room is open 🎥</h2>
                    <p><b>%s</b> (%s) is assigned to you — the room has just been opened.</p>
                    <p><a href="%s" style="display:inline-block;padding:12px 24px;background:#4f46e5;color:#fff;border-radius:8px;text-decoration:none;font-weight:bold">Enter room</a></p>
                    <p>Room code: <b>%s</b> • Booking #%d</p>
                    """.formatted(esc(b.getFullName()), esc(b.getEmail()), joinUrl,
                    esc(b.getHybeliveCode()), b.getId());
            emailService.sendEmail(salesEmail,
                    "🎥 Meeting room #" + b.getId() + " is open — " + b.getFullName(), salesHtml);
        }
    }

    /** Escape tối thiểu để chèn vào HTML email an toàn. */
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
