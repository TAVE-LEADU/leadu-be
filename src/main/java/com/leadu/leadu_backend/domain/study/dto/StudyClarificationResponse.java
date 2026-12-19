package com.leadu.leadu_backend.domain.study.dto;

import java.util.List;

public record StudyClarificationResponse(
        List<ClarificationQuestion> questions
) {
    public record ClarificationQuestion(
            String key,
            String question
    ) {
    }
}
