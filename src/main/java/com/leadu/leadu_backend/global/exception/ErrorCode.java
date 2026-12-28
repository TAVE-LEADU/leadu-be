package com.leadu.leadu_backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // Common
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "잘못된 요청입니다."),
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),

    // Auth
    INVALID_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않거나 만료된 액세스 토큰입니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "유효하지 않거나 만료된 리프레시 토큰입니다."),
    INVALID_MEMBER_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이름 또는 PIN이 올바르지 않습니다."),

    // Leader
    LEADER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),

    // Member
    MEMBERS_ALREADY_CREATED(HttpStatus.CONFLICT, "이미 멤버가 생성된 스터디입니다."),
    
    // Study
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "스터디를 찾을 수 없습니다."),
    STUDY_PLAN_GENERATION_NOT_FOUND(HttpStatus.NOT_FOUND, "계획 생성 작업을 찾을 수 없습니다."),
    STUDY_PLAN_PROFILE_NOT_FOUND(HttpStatus.CONFLICT, "스터디 계획 기본 정보를 먼저 입력해 주세요."),

    // Assignment
    ASSIGNMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "과제를 찾을 수 없습니다."),
    ASSIGNMENT_ALREADY_PUBLISHED(HttpStatus.CONFLICT, "이미 공개된 과제입니다."),

    // Session
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "회차를 찾을 수 없습니다."),
    SESSION_ALREADY_CANCELLED(HttpStatus.CONFLICT, "이미 휴강한 회차입니다."),
    SESSION_ALREADY_ENDED(HttpStatus.CONFLICT, "마감이 지난 회차는 휴강할 수 없습니다."),

    // Submission
    SUBMISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "제출물을 찾을 수 없습니다."),
    SUBMISSION_LOCKED(HttpStatus.CONFLICT, "마감이 지나 제출물을 수정할 수 없습니다."),
    SUBMISSION_CLOSED(HttpStatus.CONFLICT, "제출 기한이 끝났습니다.");

    private final HttpStatus status;
    private final String message;
}
