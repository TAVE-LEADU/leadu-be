package com.leadu.leadu_backend.domain.submission.entity;

import java.util.List;

// 스터디원이 입력하는 제출 내용
public record SubmissionContent(
        String mainLink,
        String optionalLink,
        List<Integer> checkedCriteria,
        Difficulty difficulty,
        TimeSpent timeSpent
) {
}
