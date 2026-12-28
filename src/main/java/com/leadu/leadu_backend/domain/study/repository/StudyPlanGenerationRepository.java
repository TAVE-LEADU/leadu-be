package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanGeneration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StudyPlanGenerationRepository extends JpaRepository<StudyPlanGeneration, UUID> {

}
