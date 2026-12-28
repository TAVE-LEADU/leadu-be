package com.leadu.leadu_backend.domain.study.dto;

import com.leadu.leadu_backend.domain.study.type.LevelDifference;
import com.leadu.leadu_backend.domain.study.type.ParticipantLevel;
import com.leadu.leadu_backend.domain.study.type.StudyMode;

import java.util.List;

public record StudyPlanGenerationInput(
        String title,
        String field,
        String subField,
        String goalText,
        ParticipantLevel participantLevel,
        LevelDifference levelDifference,
        int totalWeeks,
        int sessionsPerWeek,
        StudyMode studyMode,
        int weeklyAvailabilityMinutes,
        String mustInclude,
        String mustExclude,
        List<MaterialInput> materials,
        List<ClarificationInput> clarificationAnswers
) {
    public record MaterialInput(
            Long id, String title, String link, String outline
    ) {}

    public record ClarificationInput(String key, String answer) {}
}
