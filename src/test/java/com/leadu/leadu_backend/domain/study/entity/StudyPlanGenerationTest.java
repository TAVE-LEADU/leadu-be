package com.leadu.leadu_backend.domain.study.entity;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse.Status;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class StudyPlanGenerationTest {

    @Test
    void 완료하면_미리보기를_저장하고_상태가_SUCCEEDED가_된다() {
        StudyPlanGeneration generation = newGeneration();
        StudyPlanPreviewResponse preview =
                new StudyPlanPreviewResponse("CSV 집계 프로그램 완성", List.of());

        assertEquals(Status.PENDING, generation.getStatus());
        assertNull(generation.getPreview());

        generation.complete(preview);

        assertEquals(Status.SUCCEEDED, generation.getStatus());
        assertEquals(preview, generation.getPreview());
    }

    @Test
    void 이미_완료된_작업은_미리보기를_덮어쓸_수_없다() {
        StudyPlanGeneration generation = newGeneration();
        StudyPlanPreviewResponse original =
                new StudyPlanPreviewResponse("첫 번째 계획", List.of());
        StudyPlanPreviewResponse replacement =
                new StudyPlanPreviewResponse("두 번째 계획", List.of());

        generation.complete(original);

        assertThrows(IllegalStateException.class,
                () -> generation.complete(replacement));

        assertEquals(original, generation.getPreview());
    }

    private StudyPlanGeneration newGeneration() {
        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        Study study = new Study(leader, "CSV 스터디", "invite-code");
        return new StudyPlanGeneration(study,mock(StudyPlanGenerationInput.class));
    }
}