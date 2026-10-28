package com.moovpark.moovparkbackend.models.enums;

/** Loại ghi chú của sales. CALL và ZALO do nhân viên ghi tay vì CRM chỉ tự theo dõi được email. */
public enum CrmNoteType {
    NOTE,
    CALL,
    ZALO,
    MEETING
}
