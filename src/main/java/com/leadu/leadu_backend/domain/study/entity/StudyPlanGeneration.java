package com.leadu.leadu_backend.domain.study.entity;

import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse.Status;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Objects;
import java.util.UUID;

@Entity
@Getter
public class StudyPlanGeneration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private StudyPlanPreviewResponse preview;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private StudyPlanGenerationInput inputSnapshot;

    protected StudyPlanGeneration() {
    }

    public StudyPlanGeneration(Study study, StudyPlanGenerationInput inputSnapshot) {
        this.study = study;
        this.inputSnapshot = inputSnapshot;
        this.status = Status.PENDING;
    }

    public void complete(StudyPlanPreviewResponse preview) {
        if (status != Status.PENDING && status != Status.RUNNING) {
            throw new IllegalStateException("진행 중인 생성 작업만 완료할 수 있습니다.");
        }

        this.preview = Objects.requireNonNull(preview, "미리보기 결과가 필요합니다.");
        this.status = Status.SUCCEEDED;
    }

    public void fail() {
        if (status != Status.PENDING && status != Status.RUNNING) {
            throw new IllegalStateException("진행 중인 생성 작업만 실패 처리할 수 있습니다.");
        }

        this.status = Status.FAILED;
    }
}
