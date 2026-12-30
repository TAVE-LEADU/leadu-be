package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.Study;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StudyRepository extends JpaRepository<Study, Long> {

    // 초대 코드로 스터디 조회
    Optional<Study> findByInviteCode(String inviteCode);

    // 동일 스터디의 PIN 재발급 작업을 순차 처리하기 위한 비관적 락
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM Study s
            WHERE s.id = :studyId
            """)
    Optional<Study> findByIdForUpdate(
            @Param("studyId") Long studyId
    );
}
