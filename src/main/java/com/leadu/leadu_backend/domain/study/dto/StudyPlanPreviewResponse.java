package com.leadu.leadu_backend.domain.study.dto;

import java.util.List;

public record StudyPlanPreviewResponse (
    String finalGoal,
    List<WeekPlan> weeks
) {
    public record WeekPlan(
            int number,
            String topic,
            String objective,
            String difficulty,
            List<StudyTask> tasks
    ) {}

    public record StudyTask(
            String activity,
            boolean required,
            int estimatedMinutes,
            List<String> completionChecks,
            Evidence evidence
        ) {
    }

    public record Evidence(
            String format,
            String subject
    ) {
    }
}
