package com.example.week9.exception;

import com.example.week9.model.TaskStatus;

public class StatusTransitionException extends RuntimeException {
    public StatusTransitionException(TaskStatus from, TaskStatus to) {
        super("Cannot change task status from " + from + " to " + to);
    }
}