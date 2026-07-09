package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.Message;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Đo việc trả lời tin nhắn của một staff.
 *
 * <p>WHY tồn tại: bảng xếp hạng cũ chỉ liệt kê SALES, vì mọi chỉ số đều rút ra từ
 * phễu lead. Lễ tân và học vụ không sở hữu lead nào — họ vô hình, dù công việc của
 * họ (trả lời phụ huynh) là thứ phụ huynh cảm nhận rõ nhất. Chỉ số của họ nằm ở
 * {@code messages}, không phải {@code leads}.</p>
 */
@Service
@RequiredArgsConstructor
public class StaffCommsMetricsService {

    private final MessageRepository messageRepository;

    /**
     * @param messagesSent    số tin staff đã gửi trong kỳ.
     * @param avgReplyMinutes TB thời gian phụ huynh chờ được trả lời. Null = trong kỳ
     *                        không có lượt nào cần trả lời.
     * @param slaBreaches     số lượt trả lời chậm hơn ngưỡng.
     * @param awaitingReply   số luồng phụ huynh nhắn xong mà chưa ai đáp, tính đến hết
     *                        kỳ. Đây là con số duy nhất đo phụ huynh đang bị bỏ rơi.
     */
    public record CommsMetrics(
            long messagesSent,
            Integer avgReplyMinutes,
            int slaBreaches,
            int awaitingReply
    ) {
        public static CommsMetrics empty() {
            return new CommsMetrics(0, null, 0, 0);
        }
    }

    /**
     * Đi tuần tự từng luồng 1-1: phụ huynh nhắn thì bấm giờ, staff đáp thì dừng giờ.
     *
     * <p>Chỉ tính mốc chờ ĐẦU TIÊN của mỗi lượt. Phụ huynh nhắn ba tin liên tiếp rồi
     * staff đáp một lần thì đó là MỘT lượt chờ, tính từ tin đầu — không phải ba lượt,
     * và cũng không phải tính từ tin cuối (như thế staff càng để lâu, số càng đẹp).</p>
     *
     * <p>Tin đang chờ từ trước kỳ bị bỏ qua: cửa sổ truy vấn cắt ở {@code from}, nên
     * lượt chờ bắc cầu qua đầu tháng không có mốc bắt đầu. Chấp nhận sai lệch nhỏ hơn
     * là kéo cả lịch sử về để làm tròn một con số trung bình.</p>
     */
    @Transactional(readOnly = true)
    public CommsMetrics compute(Integer staffUserId, LocalDateTime from, LocalDateTime to, int slaMinutes) {
        if (staffUserId == null) return CommsMetrics.empty();

        List<Message> messages = messageRepository.findDirectMessagesInWindow(staffUserId, from, to);
        if (messages.isEmpty()) return CommsMetrics.empty();

        long sent = messages.stream().filter(m -> staffUserId.equals(m.getSenderId())).count();

        // Mốc bắt đầu chờ của từng luồng (khoá = user bên kia). Vắng mặt = không ai đang chờ.
        Map<Integer, LocalDateTime> waitingSince = new HashMap<>();
        List<Long> latencies = new ArrayList<>();

        for (Message m : messages) {
            if (m.getSentAt() == null) continue;
            boolean fromStaff = staffUserId.equals(m.getSenderId());
            Integer counterpart = fromStaff ? m.getReceiverId() : m.getSenderId();
            if (counterpart == null) continue;

            if (fromStaff) {
                LocalDateTime since = waitingSince.remove(counterpart);
                if (since != null && !m.getSentAt().isBefore(since)) {
                    latencies.add(ChronoUnit.MINUTES.between(since, m.getSentAt()));
                }
            } else {
                // putIfAbsent: giữ mốc của tin đầu tiên trong chuỗi tin chưa được đáp.
                waitingSince.putIfAbsent(counterpart, m.getSentAt());
            }
        }

        Integer avg = latencies.isEmpty()
                ? null
                : (int) Math.round(latencies.stream().mapToLong(Long::longValue).average().orElse(0));
        int breaches = (int) latencies.stream().filter(l -> l > slaMinutes).count();

        return new CommsMetrics(sent, avg, breaches, waitingSince.size());
    }

    /** Dồn nhiều staff về một phép đo — chủ trường xem KPI của cả node. */
    @Transactional(readOnly = true)
    public CommsMetrics computeAll(List<Integer> staffUserIds, LocalDateTime from, LocalDateTime to, int slaMinutes) {
        List<CommsMetrics> each = staffUserIds.stream()
                .filter(Objects::nonNull)
                .map(uid -> compute(uid, from, to, slaMinutes))
                .toList();
        if (each.isEmpty()) return CommsMetrics.empty();

        long sent = each.stream().mapToLong(CommsMetrics::messagesSent).sum();
        int breaches = each.stream().mapToInt(CommsMetrics::slaBreaches).sum();
        int awaiting = each.stream().mapToInt(CommsMetrics::awaitingReply).sum();

        // TB của các TB, có trọng số bằng nhau — đủ cho một dòng tổng quan. Muốn chính
        // xác tuyệt đối thì phải giữ lại từng latency, và không đáng cho một con số.
        List<Integer> avgs = each.stream().map(CommsMetrics::avgReplyMinutes).filter(Objects::nonNull).toList();
        Integer avg = avgs.isEmpty()
                ? null
                : (int) Math.round(avgs.stream().mapToInt(Integer::intValue).average().orElse(0));

        return new CommsMetrics(sent, avg, breaches, awaiting);
    }
}
