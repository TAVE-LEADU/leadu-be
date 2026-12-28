package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.study.client.CurriculumClient;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationAcceptedResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.Evidence;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.StudyTask;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.WeekPlan;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanGeneration;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import com.leadu.leadu_backend.domain.study.repository.*;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.leadu.leadu_backend.domain.study.event.StudyPlanGenerationRequested;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudyPlanGenerationService {

    private final StudyRepository studyRepository;
    private final StudyPlanGenerationRepository generationRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final StudyPlanProfileRepository profileRepository;
    private final StudyMaterialRepository materialRepository;
    private final StudyClarificationAnswerRepository clarificationAnswerRepository;
    private final CurriculumClient curriculumClient;

    private StudyPlanGenerationInput loadGenerationInput(Study study) {
        Long studyId = study.getId();
        StudyPlanProfile profile = profileRepository.findByStudy_Id(studyId).orElseThrow(
                () -> new BusinessException(
                        ErrorCode.STUDY_PLAN_PROFILE_NOT_FOUND));

        var materials = materialRepository.findAllByStudy_Id(studyId).stream()
                .map(material -> new StudyPlanGenerationInput.MaterialInput(
                        material.getId(),
                        material.getTitle(),
                        material.getLink(),
                        material.getOutline()))
                .toList();

        var answers = clarificationAnswerRepository
                .findAllByStudyPlanProfile_Id(profile.getId()).stream()
                .map(answer -> new StudyPlanGenerationInput.ClarificationInput(
                        answer.getQuestionKey(), answer.getAnswer()))
                .toList();

        return new StudyPlanGenerationInput(
                study.getName(),
                profile.getField(),
                profile.getSubField(),
                profile.getGoal(),
                profile.getParticipantLevel(),
                profile.getLevelDifference(),
                profile.getDurationWeeks(),
                profile.getSessionsPerWeek(),
                profile.getStudyMode(),
                profile.getWeeklyStudyMinutes(),
                profile.getMustInclude(),
                profile.getMustExclude(),
                materials,
                answers
        );
    }
        public StudyPlanGenerationResponse getSampleResult (UUID generationId){
            WeekPlan week1 = new WeekPlan(
                    1,
                    "CSV 읽기",
                    "CSV 파일에서 항목과 금액을 읽는다",
                    "BEGINNER",
                    List.of(new StudyTask(
                            "샘플 CSV의 행을 읽어 출력한다",
                            true,
                            45,
                            List.of("출력된 항목과 금액이 원본 CSV와 일치한다"),
                            new Evidence("IMAGE", "CSV 내용을 출력한 화면")
                    ))
            );

            WeekPlan week2 = new WeekPlan(
                    2,
                    "항목별 지출 집계",
                    "항목별 합계를 계산한다",
                    "BEGINNER",
                    List.of(new StudyTask(
                            "금액을 항목별로 합산하고 결과를 출력한다",
                            true,
                            90,
                            List.of("항목별 합계가 샘플의 기대값과 일치한다"),
                            new Evidence("IMAGE", "항목별 합계 출력 화면")
                    ))
            );

            StudyPlanPreviewResponse preview = new StudyPlanPreviewResponse(
                    "CSV 지출 집계 프로그램 1개 완성",
                    List.of(week1, week2)
            );


            return new StudyPlanGenerationResponse(
                    generationId,
                    StudyPlanGenerationResponse.Status.SUCCEEDED,
                    preview,
                    null
            );

        }

        @Transactional
        public StudyPlanGenerationAcceptedResponse requestGeneration (
                Long leaderId,
                Long studyId
    ){
            Study study = studyRepository.findById(studyId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));

            if (!study.getLeader().getId().equals(leaderId)) {
                throw new BusinessException(ErrorCode.STUDY_NOT_FOUND);
            }

            StudyPlanGenerationInput input = loadGenerationInput(study);

            StudyPlanGeneration generation =
                    generationRepository.save(new StudyPlanGeneration(study, input));

            eventPublisher.publishEvent(
                    new StudyPlanGenerationRequested(generation.getId())
            );

            return new StudyPlanGenerationAcceptedResponse(
                    generation.getId(),
                    generation.getStatus()
            );
        }

        @Transactional
        public StudyPlanGenerationResponse getGeneration (
                Long leaderId,
                Long studyId,
                UUID generationId
    ){

            StudyPlanGeneration generation = generationRepository.findById(generationId)
                    .filter(job -> studyId.equals(job.getStudy().getId()))
                    .filter(job -> leaderId.equals(job.getStudy().getLeader().getId()))
                    .orElseThrow(() -> new BusinessException(
                            ErrorCode.STUDY_PLAN_GENERATION_NOT_FOUND
                    ));

            var failure = generation.getStatus() == StudyPlanGenerationResponse.Status.FAILED
                    ? new StudyPlanGenerationResponse.Failure(
                    "CURRICULUM_GENERATION_FAILED",
                    "스터디 계획 생성에 실패했습니다.")
                    : null;

            return new StudyPlanGenerationResponse(
                    generation.getId(),
                    generation.getStatus(),
                    generation.getPreview(),
                    failure
            );
        }

        @Transactional
        public void processGeneration (UUID generationId) {
            StudyPlanGeneration generation = generationRepository.findById(generationId)
                    .orElseThrow(() -> new BusinessException(
                            ErrorCode.STUDY_PLAN_GENERATION_NOT_FOUND
                    ));

            StudyPlanPreviewResponse preview;
            try {
                preview = curriculumClient.generate(generation.getInputSnapshot());
            } catch (RestClientException exception) {
                generation.fail();
                return;
            }
            generation.complete(preview);
        }
}