package com.techdesk.sla.policy.service;

import com.techdesk.sla.audit.AuditLogService;
import com.techdesk.sla.policy.dto.SlaPolicyRequest;
import com.techdesk.sla.policy.dto.SlaPolicyResponse;
import com.techdesk.sla.policy.entity.SlaPolicy;
import com.techdesk.sla.policy.exception.SlaPolicyNotFoundException;
import com.techdesk.sla.policy.repository.SlaPolicyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SlaPolicyServiceTest {

    @Mock SlaPolicyRepository repository;
    @Mock AuditLogService auditLogService;

    private final UUID categoryId = UUID.randomUUID();

    private SlaPolicyService service() {
        return new SlaPolicyService(repository, auditLogService);
    }

    @Test
    @DisplayName("createOrUpdate — inserts a new policy when none exists for category+priority")
    void createNewPolicy() {
        when(repository.findByCategoryIdAndPriority(categoryId, "HIGH")).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SlaPolicyResponse resp = service().createOrUpdatePolicy(
                new SlaPolicyRequest(categoryId, "HIGH", 1, 2));

        assertThat(resp.priority()).isEqualTo("HIGH");
        assertThat(resp.resolutionTimeHours()).isEqualTo(2);
        verify(repository).save(any());
        verify(auditLogService).record("SLA_POLICY_SAVED", "SLA_POLICY", resp.id());
    }

    @Test
    @DisplayName("createOrUpdate — updates the existing policy in place (upsert)")
    void upsertExistingPolicy() {
        SlaPolicy existing = new SlaPolicy(UUID.randomUUID(), categoryId, "HIGH", 1, 2);
        when(repository.findByCategoryIdAndPriority(categoryId, "HIGH")).thenReturn(Optional.of(existing));
        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SlaPolicyResponse resp = service().createOrUpdatePolicy(
                new SlaPolicyRequest(categoryId, "HIGH", 2, 8));

        assertThat(resp.id()).isEqualTo(existing.getId()); // same row, not a new one
        assertThat(resp.resolutionTimeHours()).isEqualTo(8);
        assertThat(resp.responseTimeHours()).isEqualTo(2);
    }

    @Test
    @DisplayName("delete — throws when the policy does not exist")
    void deleteMissing() {
        UUID id = UUID.randomUUID();
        when(repository.existsById(id)).thenReturn(false);
        assertThatThrownBy(() -> service().deletePolicy(id))
                .isInstanceOf(SlaPolicyNotFoundException.class);
        verify(repository, never()).deleteById(any());
    }
}
