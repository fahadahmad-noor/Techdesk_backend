package com.techdesk.audit.auditlog.service;

import com.techdesk.audit.auditlog.dto.AuditLogResponse;
import com.techdesk.audit.auditlog.dto.VerificationResponse;
import com.techdesk.audit.auditlog.entity.AuditLog;
import com.techdesk.audit.auditlog.repository.AuditLogRepository;
import com.techdesk.audit.common.DateRange;
import com.techdesk.common.audit.AuditSignatureService;
import com.techdesk.common.multitenancy.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Read + verify operations over public.audit_logs, always scoped to the caller's tenant. The
 * tenant is taken from TenantContext (populated by the JWT filter) so it can never be spoofed via
 * a query parameter.
 */
@Service
public class AuditQueryService {

    private final AuditLogRepository repository;
    private final AuditSignatureService signatureService;

    public AuditQueryService(AuditLogRepository repository,
                             AuditSignatureService signatureService) {
        this.repository = repository;
        this.signatureService = signatureService;
    }

    @Transactional(readOnly = true)
    public Page<AuditLogResponse> list(String entityType, UUID actorId, DateRange range,
                                       Pageable pageable) {
        String tenantId = currentTenantId();
        return repository.search(tenantId, entityType, actorId, range.from(), range.to(), pageable)
                .map(AuditLogResponse::from);
    }

    /**
     * Recomputes the HMAC of every row in the window for the caller's tenant and reports any whose
     * stored signature no longer matches — i.e. tampered rows (or legacy rows written before the
     * signed-audit era, which carry no valid signature).
     */
    @Transactional(readOnly = true)
    public VerificationResponse verify(DateRange range) {
        String tenantId = currentTenantId();
        List<AuditLog> rows = repository.findForVerification(tenantId, range.from(), range.to());

        List<UUID> tampered = new ArrayList<>();
        for (AuditLog a : rows) {
            boolean ok = signatureService.verify(
                    a.getSignature(), a.getTenantId(), a.getActorId(), a.getAction(),
                    a.getEntityType(), a.getEntityId(), a.getOldValue(), a.getNewValue(),
                    a.getTimestamp());
            if (!ok) {
                tampered.add(a.getId());
            }
        }
        return new VerificationResponse(range.from(), range.to(), rows.size(),
                tampered.size(), tampered);
    }

    private String currentTenantId() {
        TenantContext.TenantInfo t = TenantContext.get();
        // Should always be present behind the authenticated filter chain; guard defensively.
        return t != null ? t.tenantId() : null;
    }
}
