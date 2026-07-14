package com.techdesk.ticket.category.repository;

import com.techdesk.ticket.category.entity.TicketCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TicketCategoryRepository extends JpaRepository<TicketCategory, UUID> {

    boolean existsByName(String name);

    Optional<TicketCategory> findByName(String name);
}
