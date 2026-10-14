package com.moovpark.moovparkbackend.models;

import com.moovpark.moovparkbackend.models.enums.EnrollmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Nhật ký bất biến của ghi danh: mỗi lần học viên vào / rút / vào lại một lớp là một dòng (V45).
 *
 * <p>WHY bảng riêng: {@link StudentClass} chỉ có một dòng mỗi cặp (học viên, lớp) nên rút rồi vào lại thì dấu vết lần
 * trước mất. Câu hỏi "học viên này đã từng học lớp X, nghỉ ngày nào, vì sao" trả lời từ đây.</p>
 */
@Entity
@Table(name = "enrollment_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnrollmentEvent {

    public static final String ENROLLED = "ENROLLED";
    public static final String WITHDRAWN = "WITHDRAWN";
    /** Vào lại lớp đã từng rút (đăng ký lại, trả tiền). */
    public static final String RE_ENROLLED = "RE_ENROLLED";
    /** Hoàn tác rút nhầm từ màn học viên. */
    public static final String RESTORED = "RESTORED";
    /** Bảo lưu (V51). */
    public static final String FROZEN = "FROZEN";
    /** Quay lại lớp sau bảo lưu. */
    public static final String UNFROZEN = "UNFROZEN";
    /** Chuyển sang lớp khác: dòng của lớp cũ ghi sự kiện này thay cho WITHDRAWN. */
    public static final String TRANSFERRED = "TRANSFERRED";
    /** Chốt kết quả cuối khoá (V63); trạng thái ghi danh không đổi. */
    public static final String COMPLETED = "COMPLETED";
    public static final String NOT_COMPLETED = "NOT_COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "student_id", nullable = false)
    private Integer studentId;

    @Column(name = "class_id", nullable = false)
    private Integer classId;

    @Column(name = "event_type", nullable = false, length = 24)
    private String eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 16)
    private EnrollmentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 16)
    private EnrollmentStatus toStatus;

    @Column(length = 500)
    private String reason;

    @Column(name = "actor_user_id")
    private Integer actorUserId;

    @Column(name = "registration_request_id")
    private Integer registrationRequestId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
