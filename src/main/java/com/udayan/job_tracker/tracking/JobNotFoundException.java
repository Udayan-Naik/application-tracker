package com.udayan.job_tracker.tracking;

import java.util.UUID;

public class JobNotFoundException extends RuntimeException {

    public JobNotFoundException(UUID id) {
        super("No job with id " + id);
    }
}
