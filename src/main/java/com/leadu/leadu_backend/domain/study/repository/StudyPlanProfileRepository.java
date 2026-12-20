package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyPlanProfileRepository
        extends JpaRepository<StudyPlanProfile, Long> {
}
