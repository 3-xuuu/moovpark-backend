package com.moovpark.moovparkbackend.models;

import java.util.List;
import java.util.Map;

public record CourseActivities(
        String courseTitle,
        List<String> columns,
        List<Map<String, String>> rows
) {}
