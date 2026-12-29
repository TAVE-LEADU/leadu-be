package com.leadu.leadu_backend.domain.submission.repository;

import com.leadu.leadu_backend.domain.submission.entity.Submission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    Optional<Submission> findByAssignmentIdAndMemberId(Long assignmentId, Long memberId);

    List<Submission> findAllByAssignmentId(Long assignmentId);

    int countByAssignmentId(Long assignmentId);

    Optional<Submission> findByIdAndAssignmentStudyId(Long id, Long studyId);
}
