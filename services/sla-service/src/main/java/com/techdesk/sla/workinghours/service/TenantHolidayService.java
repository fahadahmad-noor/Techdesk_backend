package com.techdesk.sla.workinghours.service;

import com.techdesk.sla.workinghours.dto.HolidayRequest;
import com.techdesk.sla.workinghours.dto.HolidayResponse;
import com.techdesk.sla.workinghours.entity.TenantHoliday;
import com.techdesk.sla.workinghours.exception.HolidayNotFoundException;
import com.techdesk.sla.workinghours.repository.TenantHolidayRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Manages a tenant's public-holiday calendar for the business-hours-aware SLA timer. */
@Service
@Transactional
public class TenantHolidayService {

    private static final Logger log = LoggerFactory.getLogger(TenantHolidayService.class);

    private final TenantHolidayRepository repository;

    public TenantHolidayService(TenantHolidayRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<HolidayResponse> list() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(TenantHoliday::getHolidayDate))
                .map(HolidayResponse::from)
                .toList();
    }

    // Idempotent add: re-posting an existing date returns the existing row rather than
    // tripping the UNIQUE(holiday_date) constraint.
    public HolidayResponse add(HolidayRequest req) {
        TenantHoliday holiday = repository.findByHolidayDate(req.holidayDate())
                .orElseGet(() -> repository.save(
                        new TenantHoliday(UUID.randomUUID(), req.holidayDate(), req.label())));
        log.info("Holiday configured date={} label={}", holiday.getHolidayDate(), holiday.getLabel());
        return HolidayResponse.from(holiday);
    }

    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw new HolidayNotFoundException(id);
        }
        repository.deleteById(id);
        log.info("Holiday removed id={}", id);
    }

    /** Loads the tenant's holiday dates as a set for the calculator (read-only, schema-scoped). */
    @Transactional(readOnly = true)
    public Set<LocalDate> loadHolidayDates() {
        return repository.findAll().stream()
                .map(TenantHoliday::getHolidayDate)
                .collect(Collectors.toSet());
    }
}
