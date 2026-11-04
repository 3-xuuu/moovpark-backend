package com.moovpark.moovparkbackend.dto.response;

import com.moovpark.moovparkbackend.models.enums.CrmNoteType;
import com.moovpark.moovparkbackend.models.enums.CrmTaskSource;
import com.moovpark.moovparkbackend.models.enums.CrmTaskType;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Phản hồi của các màn hằng ngày (Hôm nay, Hộp thư, việc, log nhanh) của Phase 2. */
public final class CrmDailyResponses {

    private CrmDailyResponses() {
    }

    /** Một dòng việc kèm tên khách, để danh sách không phải gọi thêm từng khách. */
    public record TaskRow(Integer id, Integer contactId, String centerName, String contactName, String title, LocalDateTime dueAt,
                          CrmTaskType type, CrmTaskSource source, Integer assigneeUserId, LocalDateTime doneAt) {
    }

    /** Một mục trong "Hôm nay": việc, hoặc lịch hẹn liên hệ lại của khách chưa có việc nào mở. */
    public record AgendaItem(String kind, Integer id, Integer contactId, String centerName, String contactName, String title,
                             LocalDateTime dueAt, CrmTaskType type, Integer assigneeUserId,
                             /** Phase C: SLA phản hồi của khách. */
                             String slaStatus, LocalDateTime slaDueAt) {
    }

    public record PendingLead(Integer contactId, String centerName, String country, LocalDateTime acceptExpiresAt) {
    }

    /**
     * {@code today} và ranh giới ngày tính theo múi giờ {@code zone} của người xem. Mỗi nhóm bị chặn 200 dòng:
     * {@code truncated} bật khi còn nữa, để màn hình nói "còn nữa" thay vì im lặng cắt.
     */
    public record Agenda(String zone, LocalDate today, List<AgendaItem> overdue, List<AgendaItem> dueToday,
                         List<AgendaItem> upcoming, List<PendingLead> pendingLeads, boolean truncated) {
    }

    /** Các con số của thanh đầu trang và badge menu, lấy bằng MỘT câu SQL. */
    public record Summary(long overdue, long dueToday, long leadsPending, long inboxOpen, long inboxUnread,
                          long notificationsUnread, long pendingQuotes) {
    }

    public record ActivityResult(Integer noteId, CrmNoteType type, LocalDateTime occurredAt, TaskRow nextStep, boolean replayed) {
    }

    public record RelatedItem(String kind, Integer id, String title, LocalDateTime at) {
    }

    public record Related(List<RelatedItem> openTasks, List<RelatedItem> recentNotes, List<RelatedItem> recentMessages) {
    }

    public record DuplicateMatch(Integer contactId, String centerName, String contactName, String emailMasked, String matchedOn,
                                 Integer ownerUserId) {
    }
}
