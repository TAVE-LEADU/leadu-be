package com.leadu.leadu_backend.domain.session.dto;

import com.leadu.leadu_backend.domain.session.entity.StudySession;

import java.time.LocalDateTime;

public record SessionResponse(
        Long sessionId,
        Integer weekNo,
        LocalDateTime deadlineAt,
        boolean cancelled
) {
    public static SessionResponse from(StudySession session) {
        return new SessionResponse(
                session.getId(),
                session.getWeekNo(),
                session.getDeadlineAt(),
                session.isCancelled()
        );
    }
}
