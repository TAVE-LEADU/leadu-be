package com.leadu.leadu_backend.domain.assignment.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final StudyRepository studyRepository;

    @Transactional
    public void publish(Long leaderId, Long studyId, int weekNo) {
        if (weekNo < 1) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        Study study = getOwnedStudy(leaderId, studyId);

        if (assignmentRepository.existsByStudyIdAndWeekNo(studyId, weekNo)) {
            throw new BusinessException(ErrorCode.ASSIGNMENT_ALREADY_PUBLISHED);
        }

        try {
            // 동시 요청으로 유니크 제약에 걸린 경우
            assignmentRepository.saveAndFlush(Assignment.publish(study, weekNo));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.ASSIGNMENT_ALREADY_PUBLISHED);
        }
    }

    // 본인 스터디가 아니면 404
    private Study getOwnedStudy(Long leaderId, Long studyId) {
        return studyRepository.findById(studyId)
                .filter(study -> study.getLeader().getId().equals(leaderId))
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));
    }
}
