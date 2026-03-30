package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.*;
import com.moovpark.moovparkbackend.models.enums.ScheduleStatus;
import com.moovpark.moovparkbackend.repositories.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public interface ScheduleService {
    boolean hasConflict(Integer teacherId, Integer classId,
                               LocalDate date, LocalTime startTime, LocalTime endTime);
    ClassSchedule createSchedule(Integer teacherId, Integer classId,
                                        Integer partnerId, LocalDate date,
                                        LocalTime startTime, LocalTime endTime);
    List<ClassSchedule> createWeeklySchedule(CreateWeeklyRequest request);
    List<Lesson> getLessonsByCourse(Integer courseId);
    List<ClassSchedule> getSchedulesByPartner(Integer partnerId,
                                                      LocalDate from, LocalDate to);

}
