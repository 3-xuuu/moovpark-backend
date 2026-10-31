package com.moovpark.moovparkbackend.services.crm;

import com.moovpark.moovparkbackend.models.enums.CrmTemplateKind;
import com.moovpark.moovparkbackend.models.enums.CrmTemplateLayout;

import java.util.List;

/**
 * Bộ mẫu khởi đầu của MoovPark: 4 thư 1-1 cho sales và 3 bản tin cho marketing, mỗi mẫu có bản tiếng Việt và tiếng Anh.
 * Đây là khung và biến để marketing sửa lời; không phải nội dung cuối cùng. Mỗi mẫu có {@code groupKey} chung giữa các
 * bản ngôn ngữ, và cài đặt là idempotent theo (groupKey, locale): bấm nhiều lần không tạo trùng.
 */
final class CrmStarterTemplates {

    private CrmStarterTemplates() {}

    private static final String SITE = "https://moovpark.com";

    record Spec(String groupKey, String locale, String name, CrmTemplateKind kind, CrmTemplateLayout layout, String subject,
                String body, String preheader, String ctaLabel, String ctaUrl) {}

    private static Spec letter(String group, String locale, String name, String subject, String body) {
        return new Spec(group, locale, name, CrmTemplateKind.ONE_TO_ONE, CrmTemplateLayout.LETTER, subject, body, null, null, null);
    }

    private static Spec news(String group, String locale, String name, String subject, String preheader, String body,
                             String cta) {
        return new Spec(group, locale, name, CrmTemplateKind.CAMPAIGN, CrmTemplateLayout.NEWSLETTER, subject, body, preheader, cta, SITE);
    }

    static final List<Spec> ALL = List.of(
            letter("intro", "vi", "Giới thiệu MoovPark (vi)", "MoovPark dành cho {{center_name|trung tâm của bạn}}",
                    "Chào {{contact_name|anh/chị}},\n\n"
                            + "Mình là {{sender_name|đại diện MoovPark}} bên MoovPark. Mình liên hệ vì {{center_name|trung tâm của bạn}} "
                            + "có thể dùng MoovPark để quản lý lớp học, điểm danh và trao đổi với phụ huynh trên cùng một nền tảng.\n\n"
                            + "Mình có thể dành 20 phút giới thiệu nhanh vào tuần này không? Anh/chị cứ trả lời thư này để chọn giờ phù hợp."),
            letter("intro", "en", "MoovPark introduction (en)", "MoovPark for {{center_name|your center}}",
                    "Hi {{contact_name|there}},\n\n"
                            + "I'm {{sender_name|from the MoovPark team}} at MoovPark. I'm reaching out because {{center_name|your center}} "
                            + "could use MoovPark to manage classes, attendance and parent communication on one platform.\n\n"
                            + "Do you have 20 minutes this week for a quick walkthrough? Just reply to this email with a time that suits you."),
            letter("demo-invite", "vi", "Mời demo 20 phút (vi)", "Mời {{center_name|anh/chị}} xem demo MoovPark 20 phút",
                    "Chào {{contact_name|anh/chị}},\n\n"
                            + "Mình muốn mời {{center_name|anh/chị}} một buổi demo 20 phút. Trong buổi này mình sẽ cho xem:\n\n"
                            + "1. Cách xếp lớp và điểm danh\n2. Cách báo học phí và nhắc phụ huynh\n3. Báo cáo cho chủ trung tâm\n\n"
                            + "Anh/chị rảnh khung giờ nào trong tuần này? Mình sẽ gửi link họp ngay khi anh/chị trả lời."),
            letter("demo-invite", "en", "20-minute demo invite (en)", "A 20-minute MoovPark demo for {{center_name|your team}}",
                    "Hi {{contact_name|there}},\n\n"
                            + "I'd like to invite {{center_name|you}} to a 20-minute demo. We'll cover:\n\n"
                            + "1. Class scheduling and attendance\n2. Fee reminders for parents\n3. Reporting for center owners\n\n"
                            + "Which time works for you this week? I'll send the meeting link as soon as you reply."),
            letter("post-demo", "vi", "Follow-up sau demo (vi)", "Cảm ơn {{contact_name|anh/chị}} đã dành thời gian hôm nay",
                    "Chào {{contact_name|anh/chị}},\n\n"
                            + "Cảm ơn anh/chị đã xem demo MoovPark cùng mình. Mình tóm tắt lại những điểm đã trao đổi và bước tiếp theo:\n\n"
                            + "1. Mình gửi báo giá phù hợp với quy mô của {{center_name|trung tâm}}\n2. Anh/chị xem lại và hỏi thêm nếu cần\n"
                            + "3. Hai bên chốt lịch bắt đầu dùng thử\n\nAnh/chị cần mình làm rõ phần nào, cứ trả lời thư này nhé."),
            letter("post-demo", "en", "Post-demo follow-up (en)", "Thanks for your time today, {{contact_name|there}}",
                    "Hi {{contact_name|there}},\n\n"
                            + "Thank you for joining the MoovPark demo. Here is a recap and the next steps:\n\n"
                            + "1. I'll send a quote sized for {{center_name|your center}}\n2. You review it and ask anything that is unclear\n"
                            + "3. We agree on a start date for the trial\n\nReply to this email if you want me to clarify anything."),
            letter("renewal", "vi", "Nhắc gia hạn (vi)", "Gói MoovPark của {{center_name|anh/chị}} sắp đến hạn",
                    "Chào {{contact_name|anh/chị}},\n\n"
                            + "Gói MoovPark của {{center_name|anh/chị}} sắp đến hạn gia hạn. Để việc dùng không bị gián đoạn, "
                            + "anh/chị cho mình biết có muốn gia hạn theo gói hiện tại hay đổi gói nhé.\n\n"
                            + "Mình sẽ chuẩn bị báo giá ngay khi nhận được phản hồi."),
            letter("renewal", "en", "Renewal reminder (en)", "Your MoovPark plan for {{center_name|your center}} is due soon",
                    "Hi {{contact_name|there}},\n\n"
                            + "The MoovPark plan for {{center_name|your center}} is coming up for renewal. To keep things running without a gap, "
                            + "please let me know whether you want to renew the current plan or change it.\n\n"
                            + "I'll prepare the quote as soon as I hear back."),
            news("monthly", "vi", "Bản tin tháng (vi)", "Có gì mới ở MoovPark tháng này", "Ba cập nhật đáng chú ý cho trung tâm của bạn",
                    "# Có gì mới tháng này\n\nChào {{contact_name|anh/chị}}, đây là ba điều đáng chú ý:\n\n"
                            + "1. **Điểm danh nhanh hơn**: điểm danh cả lớp chỉ với một lần chạm.\n"
                            + "2. **Nhắc học phí tự động**: phụ huynh nhận nhắc đúng hạn.\n"
                            + "3. **Báo cáo tuần**: tổng quan lớp học gửi thẳng vào hộp thư của chủ trung tâm.\n\n"
                            + "> Cần hỗ trợ bật tính năng nào, cứ trả lời thư này.",
                    "Xem chi tiết"),
            news("monthly", "en", "Monthly newsletter (en)", "What's new at MoovPark this month", "Three updates worth a look",
                    "# What's new this month\n\nHi {{contact_name|there}}, here are three things worth knowing:\n\n"
                            + "1. **Faster attendance**: mark a whole class in one tap.\n"
                            + "2. **Automatic fee reminders**: parents get reminded on time.\n"
                            + "3. **Weekly report**: a class overview lands in the owner's inbox.\n\n"
                            + "> Need help turning a feature on? Just reply to this email.",
                    "See details"),
            news("event", "vi", "Mời sự kiện/webinar (vi)", "Mời {{contact_name|anh/chị}} tham dự webinar của MoovPark",
                    "Đăng ký giữ chỗ, số lượng có hạn",
                    "# Webinar: vận hành trung tâm hiệu quả hơn\n\nChào {{contact_name|anh/chị}}, MoovPark mời anh/chị tham dự buổi chia sẻ trực tuyến.\n\n"
                            + "> [event] **Thời gian:** (điền ngày giờ)\n>\n> **Hình thức:** trực tuyến, có phần hỏi đáp\n\n"
                            + "Anh/chị sẽ nhận được:\n\n1. Cách tiết kiệm thời gian cho việc quản lý lớp\n2. Ví dụ từ các trung tâm đang dùng MoovPark\n"
                            + "3. Giải đáp trực tiếp từ đội ngũ MoovPark",
                    "Đăng ký tham dự"),
            news("event", "en", "Event / webinar invite (en)", "You're invited: a MoovPark webinar for {{contact_name|you}}",
                    "Reserve your seat, places are limited",
                    "# Webinar: run your center more efficiently\n\nHi {{contact_name|there}}, MoovPark invites you to an online session.\n\n"
                            + "> [event] **When:** (fill in date and time)\n>\n> **Format:** online, with Q&A\n\n"
                            + "You will get:\n\n1. Ways to save time on class management\n2. Examples from centers already using MoovPark\n"
                            + "3. Live answers from the MoovPark team",
                    "Register now"),
            news("welcome", "vi", "Chào mừng khách mới (vi)", "Chào mừng {{center_name|anh/chị}} đến với MoovPark",
                    "Ba bước để bắt đầu", "# Chào mừng đến với MoovPark\n\nChào {{contact_name|anh/chị}}, rất vui được đồng hành cùng {{center_name|trung tâm của bạn}}.\n\n"
                            + "1. Tạo lớp đầu tiên\n2. Thêm học viên và phụ huynh\n3. Thử điểm danh buổi học tới\n\n"
                            + "> Cần mình hướng dẫn trực tiếp? Trả lời thư này, đội ngũ MoovPark sẽ hỗ trợ.",
                    "Bắt đầu ngay"),
            news("welcome", "en", "Welcome new customer (en)", "Welcome to MoovPark, {{center_name|friend}}",
                    "Three steps to get started", "# Welcome to MoovPark\n\nHi {{contact_name|there}}, we're glad to support {{center_name|your center}}.\n\n"
                            + "1. Create your first class\n2. Add students and parents\n3. Try attendance in your next session\n\n"
                            + "> Want a hands-on walkthrough? Reply to this email and the MoovPark team will help.",
                    "Get started"));
}
