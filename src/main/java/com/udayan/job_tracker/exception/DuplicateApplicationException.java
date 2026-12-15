package com.udayan.job_tracker.exception;

public class DuplicateApplicationException extends RuntimeException {

    public DuplicateApplicationException(String label) {
        super("Already logged: " + label);
    }
}
