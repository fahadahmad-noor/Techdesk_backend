package com.techdesk.asset.asset.service;

import com.techdesk.asset.asset.dto.request.AssignAssetRequest;
import com.techdesk.asset.asset.dto.request.CreateAssetRequest;
import com.techdesk.asset.asset.entity.Asset;
import com.techdesk.asset.asset.entity.AssetAssignmentHistory;
import com.techdesk.asset.asset.entity.AssetUser;
import com.techdesk.asset.asset.exception.AssetAlreadyAssignedException;
import com.techdesk.asset.asset.exception.AssetConflictException;
import com.techdesk.asset.asset.exception.AssetNotFoundException;
import com.techdesk.asset.asset.exception.InvalidAssetStateException;
import com.techdesk.asset.asset.repository.AssetAssignmentHistoryRepository;
import com.techdesk.asset.asset.repository.AssetRepository;
import com.techdesk.asset.asset.repository.AssetUserRepository;
import com.techdesk.asset.audit.AuditLogService;
import com.techdesk.asset.asset.dto.response.AssetResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssetServiceTest {

    @Mock AssetRepository assetRepository;
    @Mock AssetAssignmentHistoryRepository historyRepository;
    @Mock AssetUserRepository userRepository;
    @Mock AuditLogService auditLogService;
    @Mock AssetCategoryService categoryService;
    @Mock com.techdesk.asset.asset.client.NotificationClient notificationClient;

    @InjectMocks AssetService assetService;

    private final UUID assetId    = UUID.randomUUID();
    private final UUID employeeId  = UUID.randomUUID();
    private final UUID actorId     = UUID.randomUUID();

    private Asset availableAsset() {
        return new Asset(assetId, "AST-001", "Dell Latitude", "LAPTOP",
                LocalDate.now(), LocalDate.now().plusYears(1));
    }

    private Asset assignedAsset() {
        Asset a = availableAsset();
        a.assignTo(employeeId);   // now ASSIGNED
        return a;
    }

    // create — happy path
    @Test
    @DisplayName("create — persists a new AVAILABLE asset and writes an audit entry")
    void create_persistsAndAudits() {
        when(assetRepository.existsByAssetTag("AST-001")).thenReturn(false);
        when(assetRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        var req = new CreateAssetRequest("AST-001", "Dell Latitude", "LAPTOP",
                LocalDate.now(), LocalDate.now().plusYears(1));
        AssetResponse result = assetService.create(req);

        assertThat(result.assetTag()).isEqualTo("AST-001");
        assertThat(result.status()).isEqualTo("AVAILABLE");
        verify(assetRepository, times(1)).saveAndFlush(any());
        verify(auditLogService, times(1)).record(eq("ASSET_CREATED"), eq("ASSET"), any());
    }

    // create — duplicate tag guard (G1)
    @Test
    @DisplayName("create — duplicate asset tag throws AssetConflictException (409)")
    void create_duplicateTag_conflict() {
        when(assetRepository.existsByAssetTag("AST-001")).thenReturn(true);

        var req = new CreateAssetRequest("AST-001", "Dell", "LAPTOP", null, null);
        assertThatThrownBy(() -> assetService.create(req))
                .isInstanceOf(AssetConflictException.class)
                .hasMessageContaining("AST-001");

        verify(assetRepository, never()).saveAndFlush(any());
    }

    // create — DB UNIQUE constraint backstop (TOCTOU race / soft-deleted tag)
    @Test
    @DisplayName("create — unique-constraint violation at save is surfaced as 409, not 500")
    void create_constraintViolation_conflict() {
        when(assetRepository.existsByAssetTag("AST-001")).thenReturn(false);
        when(assetRepository.saveAndFlush(any()))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate key asset_tag"));

        var req = new CreateAssetRequest("AST-001", "Dell", "LAPTOP", null, null);
        assertThatThrownBy(() -> assetService.create(req))
                .isInstanceOf(AssetConflictException.class)
                .hasMessageContaining("AST-001");
    }

    // assign — happy path
    @Test
    @DisplayName("assign — AVAILABLE asset becomes ASSIGNED and a history row is opened")
    void assign_available_opensHistory() {
        when(assetRepository.findByIdAndDeletedAtIsNullForUpdate(assetId)).thenReturn(Optional.of(availableAsset()));
        when(assetRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssetResponse result = assetService.assign(assetId, new AssignAssetRequest(employeeId), actorId);

        assertThat(result.status()).isEqualTo("ASSIGNED");
        assertThat(result.assignedTo()).isEqualTo(employeeId);
        verify(historyRepository, times(1)).save(any(AssetAssignmentHistory.class));
        verify(auditLogService).record(eq("ASSET_ASSIGNED"), eq("ASSET"), eq(assetId));
    }

    // assign — double-assignment guard (G2) with detailed message
    @Test
    @DisplayName("assign — already-ASSIGNED asset throws AssetAlreadyAssignedException naming the current holder")
    void assign_alreadyAssigned_conflictWithDetail() {
        Asset assigned = assignedAsset();
        when(assetRepository.findByIdAndDeletedAtIsNullForUpdate(assetId)).thenReturn(Optional.of(assigned));

        LocalDateTime assignedAt = LocalDateTime.now().minusDays(3);
        AssetAssignmentHistory open = AssetAssignmentHistory.open(assetId, employeeId, actorId);
        when(historyRepository.findByAssetIdAndReturnedAtIsNull(assetId)).thenReturn(Optional.of(open));

        AssetUser holder = mock(AssetUser.class);
        when(holder.getFullName()).thenReturn("Ahmed Khan");
        when(userRepository.findById(employeeId)).thenReturn(Optional.of(holder));

        assertThatThrownBy(() -> assetService.assign(assetId, new AssignAssetRequest(UUID.randomUUID()), actorId))
                .isInstanceOf(AssetAlreadyAssignedException.class)
                .hasMessageContaining("Ahmed Khan")
                .hasMessageContaining("AST-001");

        verify(assetRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    // return — happy path closes history
    @Test
    @DisplayName("return — ASSIGNED asset becomes AVAILABLE and the open history row is closed")
    void unassign_closesHistory() {
        when(assetRepository.findByIdAndDeletedAtIsNullForUpdate(assetId)).thenReturn(Optional.of(assignedAsset()));
        when(assetRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AssetAssignmentHistory open = AssetAssignmentHistory.open(assetId, employeeId, actorId);
        when(historyRepository.findByAssetIdAndReturnedAtIsNull(assetId)).thenReturn(Optional.of(open));

        AssetResponse result = assetService.unassign(assetId);

        assertThat(result.status()).isEqualTo("AVAILABLE");
        assertThat(result.assignedTo()).isNull();
        assertThat(open.getReturnedAt()).isNotNull();
        verify(historyRepository).save(open);
        verify(auditLogService).record(eq("ASSET_RETURNED"), eq("ASSET"), eq(assetId));
    }

    // return — invalid state
    @Test
    @DisplayName("return — returning a non-ASSIGNED asset throws InvalidAssetStateException")
    void unassign_notAssigned_invalidState() {
        when(assetRepository.findByIdAndDeletedAtIsNullForUpdate(assetId)).thenReturn(Optional.of(availableAsset()));

        assertThatThrownBy(() -> assetService.unassign(assetId))
                .isInstanceOf(InvalidAssetStateException.class);

        verify(assetRepository, never()).save(any());
    }

    // soft delete
    @Test
    @DisplayName("softDelete — sets deletedAt and writes an audit entry")
    void softDelete_marksDeleted() {
        Asset asset = availableAsset();
        when(assetRepository.findByIdAndDeletedAtIsNull(assetId)).thenReturn(Optional.of(asset));
        when(assetRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        assetService.softDelete(assetId);

        assertThat(asset.getDeletedAt()).isNotNull();
        verify(auditLogService).record(eq("ASSET_DELETED"), eq("ASSET"), eq(assetId));
    }

    // not found
    @Test
    @DisplayName("get — missing asset throws AssetNotFoundException")
    void get_missing_notFound() {
        when(assetRepository.findByIdAndDeletedAtIsNull(assetId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> assetService.get(assetId))
                .isInstanceOf(AssetNotFoundException.class);
    }
}
