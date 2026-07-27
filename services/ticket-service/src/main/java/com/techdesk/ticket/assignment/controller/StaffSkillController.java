package com.techdesk.ticket.assignment.controller;

import com.techdesk.common.security.RequiresPermission;
import com.techdesk.ticket.assignment.service.StaffSkillService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/tickets/staff")
public class StaffSkillController {

    private final StaffSkillService staffSkillService;

    public StaffSkillController(StaffSkillService staffSkillService) {
        this.staffSkillService = staffSkillService;
    }

    @GetMapping("/{staffId}/skills")
    @RequiresPermission("CATEGORY_MANAGE")
    public ResponseEntity<List<String>> getSkills(@PathVariable UUID staffId) {
        return ResponseEntity.ok(staffSkillService.getStaffSkills(staffId));
    }

    @PostMapping("/{staffId}/skills")
    @RequiresPermission("CATEGORY_MANAGE")
    public ResponseEntity<List<String>> addSkill(
            @PathVariable UUID staffId,
            @RequestBody Map<String, String> body) {
        String skill = body != null ? body.get("skill") : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(staffSkillService.addStaffSkill(staffId, skill));
    }

    @DeleteMapping("/{staffId}/skills/{skill}")
    @RequiresPermission("CATEGORY_MANAGE")
    public ResponseEntity<List<String>> removeSkill(
            @PathVariable UUID staffId,
            @PathVariable String skill) {
        return ResponseEntity.ok(staffSkillService.removeStaffSkill(staffId, skill));
    }
}
