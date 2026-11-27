package com.example.week9.projection;

import com.example.week9.model.TaskStatus;

public interface StatusCount {
    TaskStatus getStatus();
    long getTotal();
}
