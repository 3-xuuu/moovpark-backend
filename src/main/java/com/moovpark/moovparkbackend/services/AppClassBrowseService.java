package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.dto.response.AppClassResponses.OpenClass;

import java.util.List;

/**
 * Danh sach lop dang mo cho phu huynh tu chon tren app (docs/TUITION_PLAN.md Pha 3).
 * Xem javadoc {@code AppClassBrowseServiceImpl} de biet vi sao tach khoi ClassService.
 */
public interface AppClassBrowseService {

    /**
     * @param studentId hoc vien can xem lop. Nguoi goi PHAI xac thuc hoc vien nay
     *                  thuoc ve phu huynh dang dang nhap TRUOC khi goi (xem
     *                  {@code AppIdentityGuard.requireChild}) — service nay khong
     *                  tu kiem tra quyen so huu.
     */
    List<OpenClass> listOpenClassesForStudent(Integer studentId);
}
