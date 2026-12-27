package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.member.dto.MemberInvitationResponse;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberInvitationService {

    private final StudyRepository studyRepository;

    @Transactional(readOnly = true)
    public MemberInvitationResponse getInvitationInfo(String inviteCode) {

        // 초대 코드가 유효한 스터디를 조회
        Study study = studyRepository.findByInviteCode(inviteCode)
                .orElseThrow(() -> new BusinessException(ErrorCode.STUDY_NOT_FOUND));

        return new MemberInvitationResponse(
                study.getId(),
                study.getName(),
                study.getLeader().getName()
        );
    }
}