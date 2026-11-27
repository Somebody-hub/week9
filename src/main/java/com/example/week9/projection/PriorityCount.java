package com.example.week9.projection;

import com.example.week9.model.TaskPriority;

public interface PriorityCount {
    TaskPriority getPriority();
    long getTotal();
}
