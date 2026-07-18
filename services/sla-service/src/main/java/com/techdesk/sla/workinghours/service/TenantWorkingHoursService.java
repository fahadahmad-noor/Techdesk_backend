package com.techdesk.sla.workinghours.service;

import com.techdesk.sla.workinghours.dto.WorkingHoursRequest;
import com.techdesk.sla.workinghours.dto.WorkingHoursResponse;
import com.techdesk.sla.workinghours.entity.TenantWorkingHours;
import com.techdesk.sla.workinghours.repository.TenantWorkingHoursRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Reads and replaces a tenant's weekly working-hours schedule. */
@Service
@Transactional
public class TenantWorkingHoursService {

    private static final Logger log = LoggerFactory.getLogger(TenantWorkingHoursService.class);

    // Stable ordering Mon→Sun for display.
    private static final List<String> DAY_ORDER = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final TenantWorkingHoursRepository repository;

    public TenantWorkingHoursService(TenantWorkingHoursRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<WorkingHoursResponse> getSchedule() {
        return repository.findAll().stream()
                .sorted(Comparator.comparingInt(w -> DAY_ORDER.indexOf(w.getDayOfWeek())))
                .map(WorkingHoursResponse::from)
                .toList();
    }

    /**
     * Replaces the full weekly schedule. Each day in the request either updates the
     * existing row (preserving its id) or inserts a new one. Upsert-per-day keeps the
     * UNIQUE(day_of_week) constraint intact without a delete-then-insert race.
     */
    public List<WorkingHoursResponse> replaceSchedule(List<WorkingHoursRequest> days) {
        for (WorkingHoursRequest day : days) {
            repository.findByDayOfWeek(day.dayOfWeek())
                    .ifPresentOrElse(
                            existing -> existing.update(day.startTime(), day.endTime(), day.isWorkingDay()),
                            () -> repository.save(new TenantWorkingHours(
                                    UUID.randomUUID(), day.dayOfWeek(),
                                    day.startTime(), day.endTime(), day.isWorkingDay()))
                    );
        }
        log.info("Working-hours schedule replaced ({} day rows submitted)", days.size());
        return getSchedule();
    }
}
