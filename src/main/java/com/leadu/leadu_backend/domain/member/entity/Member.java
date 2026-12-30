package com.leadu.leadu_backend.domain.member.entity;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
        name = "member",
        uniqueConstraints = @UniqueConstraint(columnNames = {"study_id", "leader_id"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leader_id")
    private Leader leader;

    @Column(length = 100)
    private String name;

    @Column(length = 255)
    private String pinHash;

    @Column(nullable = false)
    private int authVersion = 0;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    private Instant joinedAt;

    private Instant removedAt;

    private Member(Study study, Leader leader, String name, String pinHash) {
        this.study = study;
        this.leader = leader;
        this.name = name;
        this.pinHash = pinHash;

        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;

        if (leader != null) {
            this.joinedAt = now;
        }
    }

    // 스터디장 참여 정보 생성
    public static Member createLeaderMember(Study study) {
        Leader leader = study.getLeader();
        return new Member(study, leader, leader.getName(), null);
    }

    // 일반 스터디원 참여 정보 생성
    public static Member createPinMember(Study study, String pinHash) {
        return new Member(study, null, null, pinHash);
    }

    // 최초 로그인 시 이름 및 참여 시각 등록
    public void join(String name) {
        Instant now = Instant.now();

        this.name = name;
        this.joinedAt = now;
        this.updatedAt = now;
    }

    // PIN 재발급 및 기존 인증 무효화
    public void reissuePin(String pinHash) {
        this.pinHash = pinHash;
        this.authVersion++;
        this.updatedAt = Instant.now();
    }
}
