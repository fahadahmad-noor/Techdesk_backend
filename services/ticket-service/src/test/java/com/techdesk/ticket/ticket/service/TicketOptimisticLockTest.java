package com.techdesk.ticket.ticket.service;

import com.techdesk.ticket.ticket.entity.Ticket;
import com.techdesk.ticket.ticket.repository.TicketRepository;
import com.techdesk.common.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import static org.assertj.core.api.Assertions.assertThat;

/** Integration test proving that concurrent status updates on the same ticket */
@SpringBootTest
@ActiveProfiles("test")
@DisabledIfSystemProperty(named = "skipITs", matches = "true")
class TicketOptimisticLockTest {

    private static final String TEST_SCHEMA = "tenant_test";

    @Autowired TicketRepository ticketRepository;

    private UUID ticketId;

    @BeforeEach
    void seedTicket() {
        TenantContext.set(new TenantContext.TenantInfo(TEST_SCHEMA, TEST_SCHEMA));
        var ticket = new Ticket(
                UUID.randomUUID(), "Concurrent test", "Test description",
                "AUTO_ASSIGNED", "MEDIUM", null, UUID.randomUUID());
        ticketId = ticketRepository.save(ticket).getId();
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Concurrent status updates — exactly one succeeds, one gets ObjectOptimisticLockingFailureException")
    void concurrentStatusUpdates_oneSucceedsOneConflicts() throws InterruptedException {
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount  = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        Runnable task = () -> {
            // Each thread must set its own TenantContext
            TenantContext.set(new TenantContext.TenantInfo(TEST_SCHEMA, TEST_SCHEMA));
            try {
                // Both threads independently load the SAME ticket (same version)
                Ticket ticket = ticketRepository.findById(ticketId).orElseThrow();

                readyLatch.countDown();
                startLatch.await(); // wait until both threads are ready

                // Attempt status update
                ticket.updateStatus("IN_PROGRESS");
                ticketRepository.saveAndFlush(ticket); // flush forces the version check immediately
                successCount.incrementAndGet();

            } catch (ObjectOptimisticLockingFailureException e) {
                conflictCount.incrementAndGet();
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                TenantContext.clear();
            }
        };

        Future<?> f1 = executor.submit(task);
        Future<?> f2 = executor.submit(task);

        readyLatch.await();
        startLatch.countDown();

        try {
            f1.get();
            f2.get();
        } catch (ExecutionException ex) {
            throw new RuntimeException(ex.getCause());
        } finally {
            executor.shutdownNow();
        }

        assertThat(successCount.get()).as("Exactly one thread must succeed").isEqualTo(1);
        assertThat(conflictCount.get()).as("Exactly one thread must get a lock conflict").isEqualTo(1);
    }
}

