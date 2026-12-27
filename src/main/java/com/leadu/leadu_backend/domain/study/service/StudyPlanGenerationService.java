package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationAcceptedResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.Evidence;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.StudyTask;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse.WeekPlan;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanGeneration;
import com.leadu.leadu_backend.domain.study.repository.StudyPlanGenerationRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.leadu.leadu_backend.domain.study.event.StudyPlanGenerationRequested;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudyPlanGenerationService {

    private final StudyRepository studyRepository;
    private final StudyPlanGenerationRepository generationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public StudyPlanGenerationResponse getSampleResult(UUID generationId) {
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
    public StudyPlanGenerationAcceptedResponse requestGeneration(
            Long leaderId,
            Long studyId
    ) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));

        if (!study.getLeader().getId().equals(leaderId)) {
            throw new BusinessException(ErrorCode.STUDY_NOT_FOUND);
        }

        StudyPlanGeneration generation =
                generationRepository.save(new StudyPlanGeneration(study));

        eventPublisher.publishEvent(
                new StudyPlanGenerationRequested(generation.getId())
        );

        return new StudyPlanGenerationAcceptedResponse(
                generation.getId(),
                generation.getStatus()
        );
    }

    @Transactional
    public StudyPlanGenerationResponse getGeneration(
            Long leaderId,
            Long studyId,
            UUID generationId
    ) {
        StudyPlanGeneration generation = generationRepository.findById(generationId)
                .filter(job -> studyId.equals(job.getStudy().getId()))
                .filter(job -> leaderId.equals(job.getStudy().getLeader().getId()))
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.STUDY_PLAN_GENERATION_NOT_FOUND
                ));

        return new StudyPlanGenerationResponse(
                generation.getId(),
                generation.getStatus(),
                generation.getPreview(),
                null
        );
    }

    @Transactional
    public void processGeneration(UUID generationId) {
        StudyPlanGeneration generation = generationRepository.findById(generationId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.STUDY_PLAN_GENERATION_NOT_FOUND
                ));

        StudyPlanPreviewResponse preview = getSampleResult(generationId).preview();
        generation.complete(preview);
    }

}