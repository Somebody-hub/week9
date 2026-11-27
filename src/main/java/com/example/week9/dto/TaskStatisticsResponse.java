package com.example.week9.dto;

import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;

import java.util.Map;

public record TaskStatisticsResponse(
        Map<TaskStatus, Long> byStatus,
        Map<TaskPriority, Long> byPriority
) {
}
