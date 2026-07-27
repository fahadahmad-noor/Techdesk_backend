package com.techdesk.report.jobs.service;

import com.techdesk.report.jobs.dto.ReportJobStatusResponse;
import com.techdesk.report.jobs.entity.ReportJob;
import com.techdesk.report.jobs.exception.ReportJobNotFoundException;
import com.techdesk.report.jobs.exception.ReportJobNotReadyException;
import com.techdesk.report.jobs.repository.ReportJobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Transactional persistence for report jobs, kept separate from {@link ReportJobService} so its
 * {@code @Transactional} boundaries are honoured when called from the async thread (self-invocation
 * within one bean would bypass the proxy). Every method assumes TenantContext is already set.
 */
@Service
public class ReportJobStore {

    private final ReportJobRepository repository;

    public ReportJobStore(ReportJobRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public UUID createRunning(String reportType, String paramsJson, UUID requestedBy) {
        ReportJob job = new ReportJob(UUID.randomUUID(), reportType, paramsJson, requestedBy);
        return repository.save(job).getId();
    }

    @Transactional
    public void markReady(UUID jobId, String resultJson) {
        ReportJob job = require(jobId);
        job.markReady(resultJson);
        repository.save(job);
    }

    @Transactional
    public void markFailed(UUID jobId, String errorMessage) {
        ReportJob job = require(jobId);
        job.markFailed(errorMessage);
        repository.save(job);
    }

    @Transactional(readOnly = true)
    public ReportJobStatusResponse getStatus(UUID jobId) {
        return ReportJobStatusResponse.from(require(jobId));
    }

    /** Returns the stored result JSON, or throws 404/409-mapped exceptions if not READY. */
    @Transactional(readOnly = true)
    public String getResultJson(UUID jobId) {
        ReportJob job = require(jobId);
        if (!ReportJob.Status.READY.name().equals(job.getStatus())) {
            throw new ReportJobNotReadyException(jobId, job.getStatus());
        }
        return job.getResultJson();
    }

    private ReportJob require(UUID jobId) {
        return repository.findById(jobId).orElseThrow(() -> new ReportJobNotFoundException(jobId));
    }
}
