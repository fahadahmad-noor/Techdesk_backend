package com.techdesk.ticket.assignment.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Maps the {@code staff_skills} junction table (V11 migration). */
@Entity
@Table(name = "staff_skills")
public class StaffSkill {

    @EmbeddedId
    private Id id;

    protected StaffSkill() {}

    public StaffSkill(UUID staffId, String skill) {
        this.id = new Id(staffId, skill);
    }

    public UUID getStaffId() { return id.staffId; }
    public String getSkill() { return id.skill; }

    @Embeddable
    public static class Id implements Serializable {
        private UUID staffId;
        private String skill;

        protected Id() {}

        public Id(UUID staffId, String skill) {
            this.staffId = staffId;
            this.skill = skill;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Id other)) return false;
            return Objects.equals(staffId, other.staffId) && Objects.equals(skill, other.skill);
        }

        @Override
        public int hashCode() {
            return Objects.hash(staffId, skill);
        }
    }
}
