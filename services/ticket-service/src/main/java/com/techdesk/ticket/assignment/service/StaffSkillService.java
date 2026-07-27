package com.techdesk.ticket.assignment.service;

import com.techdesk.ticket.assignment.entity.AssignmentUser;
import com.techdesk.ticket.assignment.entity.StaffSkill;
import com.techdesk.ticket.assignment.repository.AssignmentUserRepository;
import com.techdesk.ticket.assignment.repository.StaffSkillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@Transactional
public class StaffSkillService {

    private static final Logger log = LoggerFactory.getLogger(StaffSkillService.class);
    private static final String IT_STAFF_ROLE = "IT_STAFF";

    private final AssignmentUserRepository userRepository;
    private final StaffSkillRepository staffSkillRepository;

    public StaffSkillService(AssignmentUserRepository userRepository,
                             StaffSkillRepository staffSkillRepository) {
        this.userRepository = userRepository;
        this.staffSkillRepository = staffSkillRepository;
    }

    @Transactional(readOnly = true)
    public List<String> getStaffSkills(UUID staffId) {
        validateItStaffRole(staffId);
        return staffSkillRepository.findByIdStaffIdIn(List.of(staffId)).stream()
                .map(StaffSkill::getSkill)
                .toList();
    }

    public List<String> addStaffSkill(UUID staffId, String rawSkill) {
        validateItStaffRole(staffId);
        if (rawSkill == null || rawSkill.isBlank()) {
            throw new IllegalArgumentException("Skill name cannot be blank");
        }
        String normalizedSkill = rawSkill.trim().toLowerCase(Locale.ROOT);

        StaffSkill.Id id = new StaffSkill.Id(staffId, normalizedSkill);
        if (!staffSkillRepository.existsById(id)) {
            staffSkillRepository.save(new StaffSkill(staffId, normalizedSkill));
            log.info("Added skill '{}' to IT staffId={}", normalizedSkill, staffId);
        }
        return getStaffSkills(staffId);
    }

    public List<String> removeStaffSkill(UUID staffId, String rawSkill) {
        validateItStaffRole(staffId);
        if (rawSkill == null || rawSkill.isBlank()) {
            return getStaffSkills(staffId);
        }
        String normalizedSkill = rawSkill.trim().toLowerCase(Locale.ROOT);

        StaffSkill.Id id = new StaffSkill.Id(staffId, normalizedSkill);
        if (staffSkillRepository.existsById(id)) {
            staffSkillRepository.deleteById(id);
            log.info("Removed skill '{}' from IT staffId={}", normalizedSkill, staffId);
        }
        return getStaffSkills(staffId);
    }

    private void validateItStaffRole(UUID staffId) {
        AssignmentUser user = userRepository.findById(staffId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + staffId));

        if (!IT_STAFF_ROLE.equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException(
                    String.format("User '%s' has role '%s'. Skills can strictly only be managed for IT_STAFF members.",
                            staffId, user.getRole()));
        }
    }
}
