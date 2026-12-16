package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;

public record StudyPlanDraftSaveRequest(
        @NotNull @PositiveOrZero Integer expectedRevision,
        @NotNull @Valid Input input
) {
    public record Input(
            String title,
            String field,
            Level level,
            @Positive Integer totalWeeks,
            String idea,
            List<@NotNull SubmissionType> submissionTypes,
            List<@NotNull @Valid Reference> references
    ) {}

    public record Reference(
            String title,
            String link,
            String outline
    ) {}

    public enum Level {
        BEGINNER, INTERMEDIATE, ADVANCED
    }

    public enum SubmissionType {
        TEXT, PHOTO, IMAGE, PDF
    }
}
// 화면에서 받는 요청. expectedRevision과 제목·분야·수준 등이 들어 있는 input을 받습니다.