package com.leadu.leadu_backend.domain.study.service;
import com.leadu.leadu_backend.domain.study.dto.StudyBasicInfoRequest;
import com.leadu.leadu_backend.domain.study.entity.StudyClarificationAnswer;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import com.leadu.leadu_backend.domain.study.repository.StudyClarificationAnswerRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyMaterialRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyPlanProfileRepository;
import com.leadu.leadu_backend.domain.study.dto.StudyMaterialsRequest;
import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.leader.repository.LeaderRepository;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateResponse;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StudyCreateService {
    private final StudyPlanProfileRepository studyPlanProfileRepository;
    private final LeaderRepository leaderRepository;
    private final StudyRepository studyRepository;
    private final StudyMaterialRepository studyMaterialRepository;
    private final StudyClarificationAnswerRepository
            studyClarificationAnswerRepository;


    @Transactional
    public StudyCreateResponse create(
            Long leaderId,
            StudyCreateRequest request
    ) {
        Leader leader = leaderRepository.findById(leaderId)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.LEADER_NOT_FOUND)
                );

        Study study = new Study(
                leader,
                request.basicInfo().name(),
                UUID.randomUUID().toString()
        );

        StudyBasicInfoRequest basicInfo = request.basicInfo();

        String resolvedSubField = resolveValue(
                basicInfo.subField(),
                "subField",
                request.clarificationAnswers()
        );

        String resolvedGoal = resolveValue(
                basicInfo.goal(),
                "goal",
                request.clarificationAnswers()
        );

        if (resolvedGoal == null || resolvedGoal.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        Study savedStudy = studyRepository.save(study);

        StudyPlanProfile profile = new StudyPlanProfile(
                savedStudy,
                basicInfo.field(),
                resolvedSubField,
                resolvedGoal,
                basicInfo.participantLevel(),
                basicInfo.levelDifference(),
                basicInfo.durationWeeks(),
                basicInfo.sessionsPerWeek(),
                basicInfo.studyMode(),
                basicInfo.weeklyStudyMinutes(),
                basicInfo.mustInclude(),
                basicInfo.mustExclude()
        );

        studyPlanProfileRepository.save(profile);

        for (StudyCreateRequest.ClarificationAnswer answer
                : request.clarificationAnswers()) {

            studyClarificationAnswerRepository.save(
                    new StudyClarificationAnswer(
                            profile,
                            answer.key(),
                            answer.answer()
                    )
            );
        }

        StudyMaterialsRequest materials = request.materials();

        if (materials.hasMaterials()) {
            for (StudyMaterialsRequest.StudyMaterialRequest material
                    : materials.materials()) {

                studyMaterialRepository.save(
                        new StudyMaterial(
                                savedStudy,
                                material.title(),
                                material.link(),
                                material.outline()
                        )
                );
            }
        }
        return new StudyCreateResponse(savedStudy.getId());
    }

    private String resolveValue(
            String originalValue,
            String key,
            List<StudyCreateRequest.ClarificationAnswer> answers
    ) {
        if (originalValue != null && !originalValue.isBlank()) {
            return originalValue;
        }

        return answers.stream()
                .filter(answer -> answer.key().equals(key))
                .map(StudyCreateRequest.ClarificationAnswer::answer)
                .findFirst()
                .orElse(originalValue);
    }
}
