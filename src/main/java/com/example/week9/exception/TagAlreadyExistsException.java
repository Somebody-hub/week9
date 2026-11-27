package com.example.week9.exception;

public class TagAlreadyExistsException extends RuntimeException {
    public TagAlreadyExistsException(String message) {
        super("Tag " + message + " already exists for this task");
    }
}
