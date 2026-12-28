package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudyMaterialRepository extends JpaRepository<StudyMaterial, Long> {
    List<StudyMaterial> findAllByStudy_Id(Long studyId);
}
