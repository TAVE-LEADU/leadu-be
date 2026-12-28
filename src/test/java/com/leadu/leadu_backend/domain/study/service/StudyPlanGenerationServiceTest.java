package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.WeekPlan;
import com.leadu.leadu_backend.domain.study.entity.*;
import com.leadu.leadu_backend.domain.study.repository.*;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import com.leadu.leadu_backend.domain.study.client.CurriculumClient;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StudyPlanGenerationServiceTest {
    private final CurriculumClient curriculumClient = mock(CurriculumClient.class);

    StudyPlanGenerationService service = new StudyPlanGenerationService(
            mock(StudyRepository.class),
            mock(StudyPlanGenerationRepository.class),
            mock(ApplicationEventPublisher.class),
            mock(StudyPlanProfileRepository.class),
            mock(StudyMaterialRepository.class),
            mock(StudyClarificationAnswerRepository.class),
            curriculumClient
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
    void 저장된_입력_스냅샷을_생성기에_전달하고_결과를_저장한다() {
        UUID generationId = UUID.randomUUID();
        StudyRepository studyRepository = mock(StudyRepository.class);
        StudyPlanGenerationRepository generationRepository =
                mock(StudyPlanGenerationRepository.class);
        StudyPlanGenerationService service = new StudyPlanGenerationService(
                studyRepository,
                generationRepository,
                mock(ApplicationEventPublisher.class),
                mock(StudyPlanProfileRepository.class),
                mock(StudyMaterialRepository.class),
                mock(StudyClarificationAnswerRepository.class),
                curriculumClient
        );

        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        Study study = new Study(leader, "CSV 스터디", "invite-code");
        StudyPlanGenerationInput input = mock(StudyPlanGenerationInput.class);
        StudyPlanGeneration generation = new StudyPlanGeneration(study, input);

        StudyPlanPreviewResponse preview =
                new StudyPlanPreviewResponse("클라이언트가 반환한 계획", List.of());
        when(generationRepository.findById(generationId))
                .thenReturn(Optional.of(generation));
        when(curriculumClient.generate(input)).thenReturn(preview);

        service.processGeneration(generationId);

        verify(curriculumClient).generate(input);
        assertEquals(StudyPlanGenerationResponse.Status.SUCCEEDED, generation.getStatus());
        assertEquals(preview, generation.getPreview());
    }

    @Test
    void AI_호출이_실패하면_생성_작업이_FAILED가_된다() {


        UUID generationId = UUID.randomUUID();
        StudyRepository studyRepository = mock(StudyRepository.class);
        StudyPlanGenerationRepository generationRepository =
                mock(StudyPlanGenerationRepository.class);
        StudyPlanGenerationService service = new StudyPlanGenerationService(
                studyRepository,
                generationRepository,
                mock(ApplicationEventPublisher.class),
                mock(StudyPlanProfileRepository.class),
                mock(StudyMaterialRepository.class),
                mock(StudyClarificationAnswerRepository.class),
                curriculumClient
        );

        Long leaderId = 1L;
        Long studyId = 10L;

        Leader leader = mock(Leader.class);
        Study study = mock(Study.class);
        when(leader.getId()).thenReturn(leaderId);
        when(study.getId()).thenReturn(studyId);
        when(study.getLeader()).thenReturn(leader);

        StudyPlanGenerationInput input = mock(StudyPlanGenerationInput.class);
        StudyPlanGeneration generation = new StudyPlanGeneration(study, input);

        when(generationRepository.findById(generationId))
                .thenReturn(Optional.of(generation));
        when(curriculumClient.generate(input))
                .thenThrow(new RestClientException("AI 서버 응답 실패"));

        assertDoesNotThrow(() -> service.processGeneration(generationId));

        assertEquals(StudyPlanGenerationResponse.Status.FAILED, generation.getStatus());
        assertNull(generation.getPreview());

        var response = service.getGeneration(leaderId, studyId, generationId);

        assertEquals(StudyPlanGenerationResponse.Status.FAILED, response.status());
        assertNull(response.preview());
        assertNotNull(response.failure());
        assertEquals("CURRICULUM_GENERATION_FAILED", response.failure().code());
        assertEquals("스터디 계획 생성에 실패했습니다.", response.failure().message());
    }

    @Test
    void 프로필이_없으면_생성_작업을_저장하지_않는다() {
        Long leaderId = 1L;
        Long studyId = 10L;

        StudyRepository studyRepository = mock(StudyRepository.class);
        StudyPlanGenerationRepository generationRepository =
                mock(StudyPlanGenerationRepository.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        StudyPlanProfileRepository profileRepository = mock(StudyPlanProfileRepository.class);

        StudyPlanGenerationService service = new StudyPlanGenerationService(
                studyRepository,
                generationRepository,
                eventPublisher,
                profileRepository,
                mock(StudyMaterialRepository.class),
                mock(StudyClarificationAnswerRepository.class),
                curriculumClient
        );

        Leader leader = mock(Leader.class);
        Study study = new Study(leader, "CSV 스터디", "invite-code");
        when(leader.getId()).thenReturn(leaderId);
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(study));
        when(profileRepository.findByStudy_Id(studyId)).thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> service.requestGeneration(leaderId, studyId)
        );

        assertEquals(ErrorCode.STUDY_PLAN_PROFILE_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(generationRepository, eventPublisher);
    }

    @Test
    void 생성_요청을_접수하면_입력_스냅샷을_저장한다() {
        Long leaderId = 1L;
        Long studyId = 10L;
        StudyRepository studyRepository = mock(StudyRepository.class);
        StudyPlanProfileRepository profileRepository = mock(StudyPlanProfileRepository.class);
        StudyPlanGenerationRepository generationRepository =
                mock(StudyPlanGenerationRepository.class);
        ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
        StudyMaterialRepository materialRepository = mock(StudyMaterialRepository.class);
        StudyClarificationAnswerRepository answerRepository =
                mock(StudyClarificationAnswerRepository.class);

        StudyPlanGenerationService service = new StudyPlanGenerationService(
                studyRepository,
                generationRepository,
                eventPublisher,
                profileRepository,
                materialRepository,
                answerRepository,
                curriculumClient
        );

        Leader leader = mock(Leader.class);
        Study study = mock(Study.class);
        StudyPlanProfile profile = mock(StudyPlanProfile.class);
        when(generationRepository.save(any(StudyPlanGeneration.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(leader.getId()).thenReturn(leaderId);
        when(study.getId()).thenReturn(studyId);
        when(study.getLeader()).thenReturn(leader);
        when(study.getName()).thenReturn("CSV 스터디");
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(study));

        Long profileId = 20L;
        when(profile.getId()).thenReturn(profileId);
        when(profile.getGoal()).thenReturn("CSV 집계 프로그램 완성");
        when(profile.getDurationWeeks()).thenReturn(2);
        when(profile.getSessionsPerWeek()).thenReturn(1);
        when(profile.getWeeklyStudyMinutes()).thenReturn(120);
        when(profileRepository.findByStudy_Id(studyId)).thenReturn(Optional.of(profile));

        when(materialRepository.findAllByStudy_Id(studyId)).thenReturn(List.of(
                new StudyMaterial(study, "CSV 실습 자료", null, null)
        ));
        when(answerRepository.findAllByStudyPlanProfile_Id(profileId)).thenReturn(List.of(
                new StudyClarificationAnswer(profile, "completionCriteria", "항목별 합계를 출력한다")
        ));
        var response = service.requestGeneration(leaderId, studyId);

        var captor = ArgumentCaptor.forClass(StudyPlanGeneration.class);
        verify(generationRepository).save(captor.capture());

        StudyPlanGenerationInput input = captor.getValue().getInputSnapshot();
        assertNotNull(input);
        assertEquals(StudyPlanGenerationResponse.Status.PENDING, response.status());
        assertEquals("CSV 스터디", input.title());
        assertEquals("CSV 집계 프로그램 완성", input.goalText());
        assertEquals("CSV 실습 자료", input.materials().get(0).title());
        assertEquals("항목별 합계를 출력한다", input.clarificationAnswers().get(0).answer());
    }
}