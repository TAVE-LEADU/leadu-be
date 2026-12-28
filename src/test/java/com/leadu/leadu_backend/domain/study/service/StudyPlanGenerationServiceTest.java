package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.WeekPlan;
import com.leadu.leadu_backend.domain.study.entity.*;
import com.leadu.leadu_backend.domain.study.repository.*;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StudyPlanGenerationServiceTest {

    StudyPlanGenerationService service = new StudyPlanGenerationService(
            mock(StudyRepository.class),
            mock(StudyPlanGenerationRepository.class),
            mock(ApplicationEventPublisher.class),
            mock(StudyPlanProfileRepository.class),
            mock(StudyMaterialRepository.class),
            mock(StudyClarificationAnswerRepository.class)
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
                mock(ApplicationEventPublisher.class),
                mock(StudyPlanProfileRepository.class),
                mock(StudyMaterialRepository.class),
                mock(StudyClarificationAnswerRepository.class)
        );

        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        Study study = new Study(leader, "CSV 스터디", "invite-code");
        StudyPlanGeneration generation = new StudyPlanGeneration(study,
                mock(StudyPlanGenerationInput.class));

        when(generationRepository.findById(generationId))
                .thenReturn(Optional.of(generation));

        service.processGeneration(generationId);

        assertEquals(StudyPlanGenerationResponse.Status.SUCCEEDED, generation.getStatus());
        assertNotNull(generation.getPreview());
        assertEquals(List.of(1, 2), generation.getPreview().weeks().stream()
                .map(WeekPlan::number)
                .toList());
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
                mock(StudyClarificationAnswerRepository.class)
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
                answerRepository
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