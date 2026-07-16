package com.techdesk.asset.asset.service;

import com.techdesk.asset.asset.client.NotificationClient;
import com.techdesk.asset.asset.entity.Asset;
import com.techdesk.asset.asset.entity.AssetUser;
import com.techdesk.asset.asset.repository.AssetRepository;
import com.techdesk.asset.asset.repository.AssetUserRepository;
import com.techdesk.common.multitenancy.TenantContext;
import com.techdesk.common.notification.NotificationEventRequest;
import com.techdesk.common.notification.NotificationType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.sql.DataSource;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WarrantyExpiryJobTest {

    @Mock DataSource dataSource;
    @Mock AssetRepository assetRepository;
    @Mock AssetUserRepository userRepository;
    @Mock NotificationClient notificationClient;

    private WarrantyExpiryJob job() {
        return new WarrantyExpiryJob(dataSource, assetRepository, userRepository, notificationClient, 30);
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("processTenant — expiring assets notify every active IT Manager and clear TenantContext")
    void processTenant_expiring_notifiesManagers() {
        Asset expiring = new Asset(UUID.randomUUID(), "AST-9", "Old Laptop", "LAPTOP",
                LocalDate.now().minusYears(2), LocalDate.now().plusDays(10));
        when(assetRepository.findExpiringWarranties(any(), any())).thenReturn(List.of(expiring));

        AssetUser manager = mock(AssetUser.class);
        when(manager.getId()).thenReturn(UUID.randomUUID());
        when(manager.getEmail()).thenReturn("zara@ats.com");
        when(userRepository.findByRoleAndStatus("IT_MANAGER", "ACTIVE")).thenReturn(List.of(manager));

        job().processTenant("tenant_ats");

        ArgumentCaptor<NotificationEventRequest> captor = ArgumentCaptor.forClass(NotificationEventRequest.class);
        verify(notificationClient, times(1)).send(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(NotificationType.WARRANTY_EXPIRY);
        assertThat(captor.getValue().recipientEmail()).isEqualTo("zara@ats.com");
        assertThat(captor.getValue().message()).contains("AST-9");

        // Context must be cleared after processing a tenant
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("processTenant — no expiring assets sends no notifications")
    void processTenant_noneExpiring_noNotifications() {
        when(assetRepository.findExpiringWarranties(any(), any())).thenReturn(List.of());

        job().processTenant("tenant_ats");

        verify(notificationClient, never()).send(any());
        verify(userRepository, never()).findByRoleAndStatus(any(), any());
        assertThat(TenantContext.get()).isNull();
    }

    @Test
    @DisplayName("processTenant — a notification failure does not propagate (best-effort)")
    void processTenant_notificationFailure_swallowed() {
        Asset expiring = new Asset(UUID.randomUUID(), "AST-1", "Laptop", "LAPTOP",
                null, LocalDate.now().plusDays(5));
        when(assetRepository.findExpiringWarranties(any(), any())).thenReturn(List.of(expiring));

        AssetUser manager = mock(AssetUser.class);
        when(manager.getId()).thenReturn(UUID.randomUUID());
        when(manager.getEmail()).thenReturn("zara@ats.com");
        when(userRepository.findByRoleAndStatus(eq("IT_MANAGER"), eq("ACTIVE"))).thenReturn(List.of(manager));
        doThrow(new RuntimeException("notification-service down")).when(notificationClient).send(any());

        // Should not throw
        job().processTenant("tenant_ats");

        assertThat(TenantContext.get()).isNull();
    }
}
