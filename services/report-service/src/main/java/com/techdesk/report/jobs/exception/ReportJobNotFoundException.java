package com.techdesk.report.jobs.exception;

import java.util.UUID;

public class ReportJobNotFoundException extends RuntimeException {
    public ReportJobNotFoundException(UUID id) {
        super("Report job not found: " + id);
    }
}
