package com.leadu.leadu_backend.domain.submission.dto;

import java.time.LocalDateTime;

// 스터디원 홈의 이번 주 과제 정보 (스터디가 끝났으면 ended=true, 주차 정보는 null)
public record ThisWeekResponse(
        Integer weekNo,
        int totalWeeks,
        Integer weeksLeft,
        LocalDateTime deadlineAt,
        LocalDateTime lateDeadlineAt,
        boolean published,
        boolean submittable,
        boolean late,
        int teamSubmittedCount,
        int teamMemberCount,
        MySubmissionResponse mySubmission,
        boolean ended
) {
    public static ThisWeekResponse ended(int totalWeeks, int teamMemberCount) {
        return new ThisWeekResponse(
                null, totalWeeks, null, null, null,
                false, false, false, 0, teamMemberCount, null, true
        );
    }
}
