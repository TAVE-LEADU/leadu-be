package com.leadu.leadu_backend.domain.session.entity;

import com.leadu.leadu_backend.domain.study.entity.Study;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 한 주 = 한 줄. 휴강한 주는 주차 없이 남겨 둠
@Entity
@Table(name = "study_session")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudySession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Column(name = "week_no")
    private Integer weekNo;

    // 그 주 과제 마감 (서울 시간)
    @Column(name = "deadline_at", nullable = false)
    private LocalDateTime deadlineAt;

    @Column(nullable = false)
    private boolean cancelled;

    private StudySession(Study study, Integer weekNo, LocalDateTime deadlineAt) {
        this.study = study;
        this.weekNo = weekNo;
        this.deadlineAt = deadlineAt;
    }

    public static StudySession of(Study study, int weekNo, LocalDateTime deadlineAt) {
        return new StudySession(study, weekNo, deadlineAt);
    }

    public void cancel() {
        this.cancelled = true;
        this.weekNo = null;
    }

    public void changeWeek(Integer weekNo) {
        this.weekNo = weekNo;
    }
}
