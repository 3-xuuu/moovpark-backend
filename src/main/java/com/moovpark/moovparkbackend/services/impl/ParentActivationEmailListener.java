package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.services.EmailService;
import com.moovpark.moovparkbackend.services.ParentActivationIssuedEvent;
import com.moovpark.moovparkbackend.utils.EmailLayout;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Gửi link kích hoạt cho phụ huynh vừa được tạo hộ (import Excel / convert lead).
 *
 * <p>AFTER_COMMIT + @Async (mirror JobApplicationEmailListener): tài khoản chỉ có
 * thật khi transaction import commit; gửi sớm mà rollback → link chết. Async để
 * import 500 phụ huynh không đứng chờ 500 lượt SMTP.
 *
 * <p>Nội dung Anh + Việt trong cùng mail: luồng này chủ yếu VN nhưng không biết
 * ngôn ngữ phụ huynh lúc import.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ParentActivationEmailListener {

    private final EmailService emailService;

    @Value("${app.family.url:https://family.moovpark.com}")
    private String familyUrl;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onIssued(ParentActivationIssuedEvent event) {
        if (event.email() == null || event.email().isBlank()) return;
        // WHY "/?token=" (không phải "/activate"): family-web là 1 route [locale] duy nhất, màn hình
        // điều hướng bằng stack nội bộ; middleware next-intl redirect "/" → "/{locale}" giữ query,
        // còn "/activate" sẽ 404. AppShell bắt ?token= lúc load và mở màn kích hoạt.
        String link = familyUrl + "/?token=" + URLEncoder.encode(event.rawCode(), StandardCharsets.UTF_8);
        String name = event.fullName() == null || event.fullName().isBlank() ? "" : " " + event.fullName();
        String body = EmailLayout.p("Hello" + name + ",")
                + EmailLayout.p("The learning center has created a MoovPark family account for you. "
                        + "Click the button below to set your password and activate the account.")
                + EmailLayout.p("Trung tâm đã tạo tài khoản MoovPark cho phụ huynh. "
                        + "Bấm nút bên dưới để đặt mật khẩu và kích hoạt tài khoản.")
                + EmailLayout.button(link, "Activate my account / Kích hoạt tài khoản")
                + EmailLayout.small("This link expires in 72 hours. If you did not expect this email, you can ignore it."
                        + "<br/>Link hết hạn sau 72 giờ. Nếu không mong đợi email này, bạn có thể bỏ qua.");
        try {
            emailService.sendEmail(event.email(), "Activate your MoovPark family account",
                    EmailLayout.wrap("Activate your account", body));
        } catch (Exception e) {
            log.warn("Activation email failed: userId={} reason={}", event.userId(), e.getMessage());
        }
    }
}
