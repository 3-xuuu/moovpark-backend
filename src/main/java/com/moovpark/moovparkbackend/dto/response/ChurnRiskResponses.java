package com.moovpark.moovparkbackend.dto.response;

import java.time.LocalDate;
import java.util.List;

public final class ChurnRiskResponses {

    private ChurnRiskResponses() {}

    public record Dashboard(
            LocalDate asOf,
            int assessedStudents,
            int flaggedStudents,
            List<StudentRisk> students
    ) {}

    public record StudentRisk(
            Integer studentId,
            String studentName,
            int score,
            String level,
            List<RiskSignal> signals
    ) {}

    public record RiskSignal(
            String code,
            int points,
            double currentValue,
            Double baselineValue,
            long occurrences,
            LocalDate evidenceDate
    ) {}
}
