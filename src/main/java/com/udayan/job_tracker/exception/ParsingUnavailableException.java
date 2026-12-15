package com.udayan.job_tracker.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/** The AI parser couldn't run: Ollama is down, too slow, or returned something unreadable. */
@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class ParsingUnavailableException extends RuntimeException {

    public ParsingUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public ParsingUnavailableException(String message) {
        super(message);
    }
}
