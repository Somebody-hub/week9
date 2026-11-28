package com.example.week9.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

public enum TaskPriority {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3),
    CRITICAL("Critical", 4);

    private final String priorityTitle;
    private final int priorityWeight;

    TaskPriority(String priorityTitle, int priorityWeight) {
        this.priorityTitle = priorityTitle;
        this.priorityWeight = priorityWeight;
    }

    public String getPriorityTitle() {
        return this.priorityTitle;
    }

    public int getPriorityWeight() {
        return this.priorityWeight;
    }

    public static TaskPriority fromWeight(int weight) {
        for (TaskPriority p : values()) {
            if (p.priorityWeight == weight) return p;
        }
        throw new IllegalArgumentException("Unknown priority weight: " + weight);
    }

    @Converter(autoApply = true)
    public static class PriorityConverter implements AttributeConverter<TaskPriority, Integer> {
        @Override
        public Integer convertToDatabaseColumn(TaskPriority attribute) {
            return attribute == null ? null : attribute.getPriorityWeight();
        }

        @Override
        public TaskPriority convertToEntityAttribute(Integer dbData) {
            return dbData == null ? null : TaskPriority.fromWeight(dbData);
        }
    }
}
