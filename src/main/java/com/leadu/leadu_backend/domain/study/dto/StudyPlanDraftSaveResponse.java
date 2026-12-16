package com.leadu.leadu_backend.domain.study.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record StudyPlanDraftSaveResponse(
        UUID draftId,
        int revision,
        OffsetDateTime updatedAt
) {}
// 저장 성공 응답. draftId, revision, updatedAt을 돌려줍니다.