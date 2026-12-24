package com.leadu.leadu_backend.domain.assignment.entity;

import com.leadu.leadu_backend.domain.study.entity.Study;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 공개한 주차만 저장 (주차 내용은 커리큘럼에서 조회)
@Entity
@Table(
        name = "assignment",
        uniqueConstraints = @UniqueConstraint(columnNames = {"study_id", "week_no"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Column(name = "week_no", nullable = false)
    private int weekNo;

    private Assignment(Study study, int weekNo) {
        this.study = study;
        this.weekNo = weekNo;
    }

    public static Assignment publish(Study study, int weekNo) {
        return new Assignment(study, weekNo);
    }
}
