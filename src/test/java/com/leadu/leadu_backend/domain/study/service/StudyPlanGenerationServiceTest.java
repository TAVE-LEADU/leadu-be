package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.WeekPlan;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanGeneration;
import com.leadu.leadu_backend.domain.study.repository.StudyPlanGenerationRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StudyPlanGenerationServiceTest {

    StudyPlanGenerationService service = new StudyPlanGenerationService(
            mock(StudyRepository.class),
            mock(StudyPlanGenerationRepository.class),
            mock(ApplicationEventPublisher.class)
    );

    @Test
    void 생성_ID와_2주짜리_계획을_성공_응답으로_반환한다() {

        UUID generationId = UUID.randomUUID();

        StudyPlanGenerationResponse response = service.getSampleResult(generationId);

        assertEquals(generationId, response.generationId());
        assertEquals(StudyPlanGenerationResponse.Status.SUCCEEDED, response.status());
        assertNull(response.failure());
        assertNotNull(response.preview());

        List<Integer> weekNumbers = response.preview().weeks().stream()
                .map(WeekPlan::number)
                .toList();

        assertEquals(List.of(1, 2), weekNumbers);
    }

    @Test
    void 생성_작업을_처리하면_2주짜리_미리보기가_저장된다() {
        UUID generationId = UUID.randomUUID();
        StudyRepository studyRepository = mock(StudyRepository.class);
        StudyPlanGenerationRepository generationRepository =
                mock(StudyPlanGenerationRepository.class);
        StudyPlanGenerationService service = new StudyPlanGenerationService(
                studyRepository,
                generationRepository,
                mock(ApplicationEventPublisher.class)
        );

        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        Study study = new Study(leader, "CSV 스터디", "invite-code");
        StudyPlanGeneration generation = new StudyPlanGeneration(study);

        when(generationRepository.findById(generationId))
                .thenReturn(Optional.of(generation));

        service.processGeneration(generationId);

        assertEquals(StudyPlanGenerationResponse.Status.SUCCEEDED, generation.getStatus());
        assertNotNull(generation.getPreview());
        assertEquals(List.of(1, 2), generation.getPreview().weeks().stream()
                .map(WeekPlan::number)
                .toList());
    }
}