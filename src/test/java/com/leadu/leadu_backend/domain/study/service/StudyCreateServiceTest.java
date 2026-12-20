package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.leader.repository.LeaderRepository;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyMaterialsRequest;
import com.leadu.leadu_backend.domain.study.entity.StudyClarificationAnswer;
import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import com.leadu.leadu_backend.domain.study.repository.StudyClarificationAnswerRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyMaterialRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyPlanProfileRepository;
import com.leadu.leadu_backend.domain.study.type.LevelDifference;
import com.leadu.leadu_backend.domain.study.type.ParticipantLevel;
import com.leadu.leadu_backend.domain.study.type.StudyMode;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.dto.StudyBasicInfoRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateResponse;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudyCreateServiceTest {

    @Mock
    private StudyClarificationAnswerRepository
            studyClarificationAnswerRepository;

    @Mock
    private StudyMaterialRepository studyMaterialRepository;

    @Mock
    private StudyPlanProfileRepository studyPlanProfileRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private LeaderRepository leaderRepository;

    @InjectMocks
    private StudyCreateService studyCreateService;

    @Test
    void 존재하지_않는_스터디장은_스터디를_생성할_수_없다() {
        Long leaderId = 1L;
        StudyCreateRequest request = mock(StudyCreateRequest.class);

        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> studyCreateService.create(leaderId, request)
        );

        assertEquals(ErrorCode.LEADER_NOT_FOUND, exception.getErrorCode());
    }

    @Test
    void 스터디를_저장하고_생성된_ID를_반환한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyCreateRequest request = mock(StudyCreateRequest.class);
        StudyBasicInfoRequest basicInfo = mock(StudyBasicInfoRequest.class);

        when(request.basicInfo()).thenReturn(basicInfo);
        when(basicInfo.name()).thenReturn("스프링 스터디");
        when(basicInfo.goal()).thenReturn("REST API 서버 완성");
        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        when(studyRepository.save(any(Study.class)))
                .thenAnswer(invocation -> {
                    Study study = invocation.getArgument(0);
                    ReflectionTestUtils.setField(study, "id", 10L);
                    return study;
                });
        when(request.materials())
                .thenReturn(new StudyMaterialsRequest(false, List.of()));
        when(request.clarificationAnswers())
                .thenReturn(List.of());

        StudyCreateResponse response =
                studyCreateService.create(leaderId, request);

        ArgumentCaptor<Study> studyCaptor =
                ArgumentCaptor.forClass(Study.class);

        verify(studyRepository).save(studyCaptor.capture());

        Study savedStudy = studyCaptor.getValue();

        assertSame(leader, savedStudy.getLeader());
        assertEquals("스프링 스터디", savedStudy.getName());
        assertNotNull(savedStudy.getInviteCode());
        assertFalse(savedStudy.getInviteCode().isBlank());
        assertEquals(10L, response.studyId());
    }

    @Test
    void B1_기본정보를_계획_프로필로_저장한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "Spring Boot",
                "REST API 서버 완성",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                8,
                2,
                StudyMode.ONLINE,
                180,
                "JPA",
                "배포"
        );

        StudyCreateRequest request = mock(StudyCreateRequest.class);

        when(request.basicInfo()).thenReturn(basicInfo);
        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        when(studyRepository.save(any(Study.class)))
                .thenAnswer(invocation -> {
                    Study study = invocation.getArgument(0);
                    ReflectionTestUtils.setField(study, "id", 10L);
                    return study;
                });
        when(request.materials())
                .thenReturn(new StudyMaterialsRequest(false, List.of()));
        when(request.clarificationAnswers())
                .thenReturn(List.of());

        studyCreateService.create(leaderId, request);

        ArgumentCaptor<StudyPlanProfile> profileCaptor =
                ArgumentCaptor.forClass(StudyPlanProfile.class);

        verify(studyPlanProfileRepository)
                .save(profileCaptor.capture());

        StudyPlanProfile profile = profileCaptor.getValue();

        assertEquals("개발", profile.getField());
        assertEquals("Spring Boot", profile.getSubField());
        assertEquals("REST API 서버 완성", profile.getGoal());
        assertEquals(ParticipantLevel.BEGINNER, profile.getParticipantLevel());
        assertEquals(LevelDifference.SMALL, profile.getLevelDifference());
        assertEquals(8, profile.getDurationWeeks());
        assertEquals(2, profile.getSessionsPerWeek());
        assertEquals(StudyMode.ONLINE, profile.getStudyMode());
        assertEquals(180, profile.getWeeklyStudyMinutes());
        assertEquals("JPA", profile.getMustInclude());
        assertEquals("배포", profile.getMustExclude());
    }

    @Test
    void B2_참고자료를_스터디에_연결해_저장한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "Spring Boot",
                "REST API 서버 완성",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                8,
                2,
                StudyMode.ONLINE,
                180,
                "JPA",
                "배포"
        );

        StudyMaterialsRequest materials = new StudyMaterialsRequest(
                true,
                List.of(
                        new StudyMaterialsRequest.StudyMaterialRequest(
                                "스프링 입문 강의",
                                "https://example.com/spring",
                                "1강 스프링 소개"
                        )
                )
        );

        StudyCreateRequest request = new StudyCreateRequest(
                basicInfo,
                materials,
                List.of()
        );

        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        when(studyRepository.save(any(Study.class)))
                .thenAnswer(invocation -> {
                    Study study = invocation.getArgument(0);
                    ReflectionTestUtils.setField(study, "id", 10L);
                    return study;
                });

        studyCreateService.create(leaderId, request);

        ArgumentCaptor<StudyMaterial> materialCaptor =
                ArgumentCaptor.forClass(StudyMaterial.class);

        verify(studyMaterialRepository)
                .save(materialCaptor.capture());

        StudyMaterial material = materialCaptor.getValue();

        assertEquals(10L, material.getStudy().getId());
        assertEquals("스프링 입문 강의", material.getTitle());
        assertEquals("https://example.com/spring", material.getLink());
        assertEquals("1강 스프링 소개", material.getOutline());
    }

    @Test
    void B3_추가질문_답변을_계획_프로필에_연결해_저장한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "Spring Boot",
                "REST API 서버 완성",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                8,
                2,
                StudyMode.ONLINE,
                180,
                "JPA",
                "배포"
        );

        StudyCreateRequest request = new StudyCreateRequest(
                basicInfo,
                new StudyMaterialsRequest(false, List.of()),
                List.of(
                        new StudyCreateRequest.ClarificationAnswer(
                                "learningFocus",
                                "실습과 프로젝트 중심"
                        )
                )
        );

        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        when(studyRepository.save(any(Study.class)))
                .thenAnswer(invocation -> {
                    Study study = invocation.getArgument(0);
                    ReflectionTestUtils.setField(study, "id", 10L);
                    return study;
                });

        studyCreateService.create(leaderId, request);

        ArgumentCaptor<StudyClarificationAnswer> answerCaptor =
                ArgumentCaptor.forClass(StudyClarificationAnswer.class);

        verify(studyClarificationAnswerRepository)
                .save(answerCaptor.capture());

        StudyClarificationAnswer savedAnswer =
                answerCaptor.getValue();

        assertNotNull(savedAnswer.getStudyPlanProfile());
        assertEquals("learningFocus", savedAnswer.getQuestionKey());
        assertEquals(
                "실습과 프로젝트 중심",
                savedAnswer.getAnswer()
        );
    }

    @Test
    void 비어있는_B1_값을_B3_답변으로_보충한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "",
                "",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                8,
                2,
                StudyMode.ONLINE,
                180,
                "JPA",
                "배포"
        );

        StudyCreateRequest request = mock(StudyCreateRequest.class);

        when(request.basicInfo()).thenReturn(basicInfo);
        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        when(studyRepository.save(any(Study.class)))
                .thenAnswer(invocation -> {
                    Study study = invocation.getArgument(0);
                    ReflectionTestUtils.setField(study, "id", 10L);
                    return study;
                });
        when(request.materials())
                .thenReturn(new StudyMaterialsRequest(false, List.of()));
        when(request.clarificationAnswers())
                .thenReturn(List.of(
                        new StudyCreateRequest.ClarificationAnswer(
                                "goal",
                                "REST API 서버 완성"
                        ),
                        new StudyCreateRequest.ClarificationAnswer(
                                "subField",
                                "Spring Boot"
                        )
                ));

        studyCreateService.create(leaderId, request);

        ArgumentCaptor<StudyPlanProfile> profileCaptor =
                ArgumentCaptor.forClass(StudyPlanProfile.class);

        verify(studyPlanProfileRepository)
                .save(profileCaptor.capture());

        StudyPlanProfile profile = profileCaptor.getValue();

        assertEquals("개발", profile.getField());
        assertEquals("Spring Boot", profile.getSubField());
        assertEquals("REST API 서버 완성", profile.getGoal());
        assertEquals(ParticipantLevel.BEGINNER, profile.getParticipantLevel());
        assertEquals(LevelDifference.SMALL, profile.getLevelDifference());
        assertEquals(8, profile.getDurationWeeks());
        assertEquals(2, profile.getSessionsPerWeek());
        assertEquals(StudyMode.ONLINE, profile.getStudyMode());
        assertEquals(180, profile.getWeeklyStudyMinutes());
        assertEquals("JPA", profile.getMustInclude());
        assertEquals("배포", profile.getMustExclude());
    }

    @Test
    void 목표가_B1과_B3에_모두_없으면_생성을_거절한다() {
        Long leaderId = 1L;
        Leader leader = new Leader(
                "google-id",
                "스터디장",
                "leader@example.com"
        );

        StudyBasicInfoRequest basicInfo =
                mock(StudyBasicInfoRequest.class);
        StudyCreateRequest request =
                mock(StudyCreateRequest.class);

        when(basicInfo.name()).thenReturn("스프링 스터디");
        when(basicInfo.goal()).thenReturn("");
        when(basicInfo.subField()).thenReturn("Spring Boot");

        when(request.basicInfo()).thenReturn(basicInfo);
        when(request.clarificationAnswers())
                .thenReturn(List.of());

        when(leaderRepository.findById(leaderId))
                .thenReturn(Optional.of(leader));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> studyCreateService.create(leaderId, request)
        );

        assertEquals(
                ErrorCode.INVALID_REQUEST,
                exception.getErrorCode()
        );

        verify(studyRepository, never())
                .save(any(Study.class));
    }
}