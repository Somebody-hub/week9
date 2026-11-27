package com.example.week9.exception;

public class TaskNotFoundException extends RuntimeException {
    public TaskNotFoundException(Long message) {
        super(message.toString());
    }
}
