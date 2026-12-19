package com.leadu.leadu_backend.domain.study.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StudyBasicInfoRequest(
            @NotBlank
            @Size(max = 100)
            String name,

            @NotBlank
            String field,
            String subField,
            String goal,

            @NotNull
            ParticipantLevel participantLevel,

            @NotNull
            LevelDifference levelDifference,

            @NotNull
            @Positive
            Integer durationWeeks,

            @NotNull
            @Positive
            Integer sessionsPerWeek,

            @NotNull
            StudyMode studyMode,

            @NotNull
            @Positive
            Integer weeklyStudyMinutes,

            String mustInclude,
            String mustExclude
) {
    public enum ParticipantLevel {
        BEGINNER,
        INTERMEDIATE,
        ADVANCED,
        UNKNOWN
    }

    public enum LevelDifference {
        SMALL,
        MEDIUM,
        LARGE,
        UNKNOWN
    }

    public enum StudyMode {
        ONLINE,
        OFFLINE,
        HYBRID
    }
}
