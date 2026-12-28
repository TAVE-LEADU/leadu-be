package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyClarificationAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudyClarificationAnswerRepository
        extends JpaRepository<StudyClarificationAnswer, Long> {
    List<StudyClarificationAnswer> findAllByStudyPlanProfile_Id(Long profileId);
}