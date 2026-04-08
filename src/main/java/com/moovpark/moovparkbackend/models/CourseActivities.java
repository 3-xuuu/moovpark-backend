package com.moovpark.moovparkbackend.models;

import java.util.List;
import java.util.Map;

/**
 * Value Object — Activities structure stored as JSONB in Course.
 * <p>
 * WHY: .NET stored this as raw JSON string in Course.Content column.
 * Java refactors to a typed record + JSONB column for proper indexing/querying.
 * <p>
 * Structure:
 * <pre>
 * {
 *   "courseTitle": "Math 101",
 *   "columns": ["Activity", "Duration", "Notes"],
 *   "rows": [
 *     {"Activity": "Warm-up", "Duration": "10m", "Notes": "..."},
 *     ...
 *   ]
 * }
 * </pre>
 */
public record CourseActivities(
        String courseTitle,
        List<String> columns,
        List<Map<String, String>> rows
) {}
