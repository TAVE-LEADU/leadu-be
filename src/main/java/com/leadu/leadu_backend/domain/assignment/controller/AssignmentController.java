package com.leadu.leadu_backend.domain.assignment.controller;

import com.leadu.leadu_backend.domain.assignment.service.AssignmentService;
import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/studies/{studyId}/weeks/{weekNo}")
@RequiredArgsConstructor
public class AssignmentController {

    private final AssignmentService assignmentService;

    @PostMapping("/publish")
    public ResponseEntity<Void> publish(
            @CurrentLeaderId Long leaderId,
            @PathVariable Long studyId,
            @PathVariable int weekNo
    ) {
        assignmentService.publish(leaderId, studyId, weekNo);
        return ResponseEntity.noContent().build();
    }
}
