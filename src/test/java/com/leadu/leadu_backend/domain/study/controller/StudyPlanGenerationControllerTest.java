package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.auth.annotation.CurrentLeaderId;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationAcceptedResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse.Status;
import com.leadu.leadu_backend.domain.study.service.StudyPlanGenerationService;
import com.leadu.leadu_backend.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class StudyPlanGenerationControllerTest {

    private MockMvc createMockMvc(
            StudyPlanGenerationService service,
            Long leaderId
    ) throws Exception {
        HandlerMethodArgumentResolver leaderIdResolver =
                mock(HandlerMethodArgumentResolver.class);

        when(leaderIdResolver.supportsParameter(any()))
                .thenAnswer(invocation -> invocation
                        .<org.springframework.core.MethodParameter>getArgument(0)
                        .hasParameterAnnotation(CurrentLeaderId.class));

        when(leaderIdResolver.resolveArgument(any(), any(), any(), any()))
                .thenReturn(leaderId);

        return standaloneSetup(new StudyPlanGenerationController(service))
                .setCustomArgumentResolvers(leaderIdResolver)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void 생성_요청을_접수하면_202와_PENDING을_반환한다() throws Exception {
        Long leaderId = 1L;
        Long studyId = 10L;
        UUID generationId = UUID.randomUUID();

        StudyPlanGenerationService service = mock(StudyPlanGenerationService.class);
        when(service.requestGeneration(leaderId, studyId))
                .thenReturn(new StudyPlanGenerationAcceptedResponse(
                        generationId, Status.PENDING
                ));

        MockMvc mockMvc = createMockMvc(service, leaderId);

        mockMvc.perform(post("/api/studies/{studyId}/plan-generations", studyId))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.generationId").value(generationId.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        verify(service).requestGeneration(leaderId, studyId);
    }

    @Test
    void 접수된_생성_작업을_조회하면_PENDING을_반환한다() throws Exception {
        Long leaderId = 1L;
        Long studyId = 10L;
        UUID generationId = UUID.randomUUID();
        StudyPlanGenerationService service = mock(StudyPlanGenerationService.class);

        when(service.getGeneration(leaderId, studyId, generationId))
                .thenReturn(new StudyPlanGenerationResponse(
                        generationId, Status.PENDING, null, null
                ));

        createMockMvc(service, leaderId)
                .perform(get("/api/studies/{studyId}/plan-generations/{generationId}",
                        studyId, generationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generationId").value(generationId.toString()))
                .andExpect(jsonPath("$.data.status").value("PENDING"));

        verify(service).getGeneration(leaderId, studyId, generationId);
    }

    @Test
    void 실패한_생성_작업을_조회하면_실패_코드와_메시지를_반환한다() throws Exception {
        Long leaderId = 1L;
        Long studyId = 10L;
        UUID generationId = UUID.randomUUID();
        StudyPlanGenerationService service = mock(StudyPlanGenerationService.class);

        when(service.getGeneration(leaderId, studyId, generationId))
                .thenReturn(new StudyPlanGenerationResponse(
                        generationId,
                        Status.FAILED,
                        null,
                        new StudyPlanGenerationResponse.Failure(
                                "CURRICULUM_GENERATION_FAILED",
                                "스터디 계획 생성에 실패했습니다."
                        )
                ));

        createMockMvc(service, leaderId)
                .perform(get("/api/studies/{studyId}/plan-generations/{generationId}",
                        studyId, generationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.failure.code").value("CURRICULUM_GENERATION_FAILED"))
                .andExpect(jsonPath("$.data.failure.message").value("스터디 계획 생성에 실패했습니다."));
    }

    @Test
    void 생성_작업을_찾을_수_없으면_404를_반환한다() throws Exception {
        Long leaderId = 1L;
        Long studyId = 10L;
        UUID generationId = UUID.randomUUID();
        StudyPlanGenerationService service = mock(StudyPlanGenerationService.class);

        when(service.getGeneration(leaderId, studyId, generationId))
                .thenThrow(new BusinessException(ErrorCode.STUDY_PLAN_GENERATION_NOT_FOUND));

        createMockMvc(service, leaderId)
                .perform(get("/api/studies/{studyId}/plan-generations/{generationId}",
                        studyId, generationId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("STUDY_PLAN_GENERATION_NOT_FOUND"));
    }
}