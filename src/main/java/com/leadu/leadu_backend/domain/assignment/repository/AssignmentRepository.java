package com.leadu.leadu_backend.domain.assignment.repository;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    boolean existsByStudyIdAndWeekNo(Long studyId, int weekNo);

    Optional<Assignment> findByStudyIdAndWeekNo(Long studyId, int weekNo);
}
