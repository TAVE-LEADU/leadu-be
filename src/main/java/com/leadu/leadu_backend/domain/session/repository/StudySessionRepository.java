package com.leadu.leadu_backend.domain.session.repository;

import com.leadu.leadu_backend.domain.session.entity.StudySession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudySessionRepository extends JpaRepository<StudySession, Long> {

    List<StudySession> findByStudyIdOrderByDeadlineAt(Long studyId);

    Optional<StudySession> findByIdAndStudyId(Long id, Long studyId);

    Optional<StudySession> findByStudyIdAndWeekNo(Long studyId, Integer weekNo);
}
