package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.dto.MemberInvitationResponse;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemberInvitationServiceTest {

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private MemberInvitationService memberInvitationService;

    @Test
    @DisplayName("유효한 초대 코드로 스터디 정보를 조회한다")
    void getInvitationInfo() {
        Leader leader = new Leader(
                "test-google-id", "스터디장", "leader@example.com"
        );
        Study study = new Study(leader, "Spring 스터디", "invite-code");
        ReflectionTestUtils.setField(study, "id", 10L);

        when(studyRepository.findByInviteCode("invite-code"))
                .thenReturn(Optional.of(study));

        MemberInvitationResponse response =
                memberInvitationService.getInvitationInfo("invite-code");

        assertEquals(10L, response.studyId());
        assertEquals("Spring 스터디", response.studyName());
        assertEquals("스터디장", response.leaderName());
    }

    @Test
    @DisplayName("존재하지 않는 초대 코드는 거부한다")
    void rejectInvalidInviteCode() {
        when(studyRepository.findByInviteCode("invalid-code"))
                .thenReturn(Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberInvitationService.getInvitationInfo("invalid-code")
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, exception.getErrorCode());
    }
}
