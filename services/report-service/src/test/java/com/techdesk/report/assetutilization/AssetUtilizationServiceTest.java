package com.techdesk.report.assetutilization;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssetUtilizationServiceTest {

    @Mock AssetUtilizationRepository repository;

    @Test
    @DisplayName("build — buckets statuses and computes utilization rate")
    void buildsUtilization() {
        when(repository.countByStatus()).thenReturn(List.<Object[]>of(
                new Object[]{"ASSIGNED", 6L},
                new Object[]{"AVAILABLE", 3L},
                new Object[]{"UNDER_REPAIR", 1L},
                new Object[]{"LOST", 2L}   // -> other
        ));

        AssetUtilizationResponse r = new AssetUtilizationService(repository).build();

        assertThat(r.total()).isEqualTo(12);
        assertThat(r.assigned()).isEqualTo(6);
        assertThat(r.available()).isEqualTo(3);
        assertThat(r.underRepair()).isEqualTo(1);
        assertThat(r.other()).isEqualTo(2);
        assertThat(r.utilizationRate()).isEqualTo(0.5); // 6/12
    }

    @Test
    @DisplayName("build — no assets yields zero utilization (no divide-by-zero)")
    void handlesEmpty() {
        when(repository.countByStatus()).thenReturn(List.<Object[]>of());
        AssetUtilizationResponse r = new AssetUtilizationService(repository).build();
        assertThat(r.total()).isZero();
        assertThat(r.utilizationRate()).isZero();
    }
}
