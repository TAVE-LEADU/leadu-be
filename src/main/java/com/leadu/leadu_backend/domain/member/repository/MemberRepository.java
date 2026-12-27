package com.leadu.leadu_backend.domain.member.repository;

import com.leadu.leadu_backend.domain.member.dto.MemberPinCandidate;
import com.leadu.leadu_backend.domain.member.entity.Member;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {

    // 스터디에 이미 Member가 생성되어 있는지 확인 (중복 생성 방지)
    boolean existsByStudyId(Long studyId);

    // 입력한 이름과 일치하거나 아직 참여하지 않은 일반 스터디원 조회
    @Query("""
            SELECT new com.leadu.leadu_backend.domain.member.dto.MemberPinCandidate(
                m.id, m.pinHash, m.authVersion
            )
            FROM Member m
            WHERE m.study.id = :studyId
              AND m.leader IS NULL
              AND m.removedAt IS NULL
              AND m.pinHash IS NOT NULL
              AND (m.name = :name OR m.name IS NULL)
            """)
    List<MemberPinCandidate> findPinCandidates(
            @Param("studyId") Long studyId,
            @Param("name") String name
    );

    // 동시 로그인 및 PIN 변경 충돌 방지를 위해 대상 Member에 비관적 락 적용
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT m
            FROM Member m
            WHERE m.id = :memberId
              AND m.study.id = :studyId
            """)
    Optional<Member> findByIdAndStudyIdForUpdate(
            @Param("memberId") Long memberId,
            @Param("studyId") Long studyId
    );

    // Member가 지정된 스터디에 속하는지 확인
    Optional<Member> findByIdAndStudyId(Long memberId, Long studyId);

    // 내보내지 않은 해당 스터디의 전체 멤버 조회
    List<Member> findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(Long studyId);
}