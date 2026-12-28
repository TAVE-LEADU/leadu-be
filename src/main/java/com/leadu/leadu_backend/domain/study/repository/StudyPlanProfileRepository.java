package com.leadu.leadu_backend.domain.study.repository;


import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudyPlanProfileRepository
        extends JpaRepository<StudyPlanProfile, Long> {
    Optional<StudyPlanProfile> findByStudy_Id(Long studyId);
}
