package com.example.week9.dto;

import com.example.week9.model.TaskPriority;
import com.example.week9.model.TaskStatus;

import java.util.Set;

public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskPriority priority,
        TaskStatus status,
        Set<String> tags) {
}
