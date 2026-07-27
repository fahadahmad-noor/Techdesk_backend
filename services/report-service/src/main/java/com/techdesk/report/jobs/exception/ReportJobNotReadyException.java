package com.techdesk.report.jobs.exception;

import java.util.UUID;

/** Thrown when a caller requests the result of a job that is still RUNNING or has FAILED. */
public class ReportJobNotReadyException extends RuntimeException {
    private final String status;

    public ReportJobNotReadyException(UUID id, String status) {
        super("Report job " + id + " is not READY (status=" + status + ")");
        this.status = status;
    }

    public String getStatus() {
        return status;
    }
}
