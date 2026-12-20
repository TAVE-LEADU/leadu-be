package com.leadu.leadu_backend.domain.member.repository;

import com.leadu.leadu_backend.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    // 스터디에 이미 Member가 생성되어 있는지 확인 (중복 생성 방지)
    boolean existsByStudyId(Long studyId);
}
