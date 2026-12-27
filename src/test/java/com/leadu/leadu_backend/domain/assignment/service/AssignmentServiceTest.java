package com.leadu.leadu_backend.domain.assignment.service;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.assignment.repository.AssignmentRepository;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    private static final Long LEADER_ID = 1L;
    private static final Long STUDY_ID = 10L;

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private AssignmentService assignmentService;

    private Study study;

    @BeforeEach
    void setUp() {
        Leader leader = new Leader("google-id", "스터디장", "leader@example.com");
        ReflectionTestUtils.setField(leader, "id", LEADER_ID);
        study = new Study(leader, "UI 디자인 입문 8주", "invite-code");
        ReflectionTestUtils.setField(study, "id", STUDY_ID);
    }

    @Test
    void 주차를_공개하면_과제_행이_생긴다() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
        when(assignmentRepository.existsByStudyIdAndWeekNo(STUDY_ID, 4)).thenReturn(false);

        assignmentService.publish(LEADER_ID, STUDY_ID, 4);

        ArgumentCaptor<Assignment> captor = ArgumentCaptor.forClass(Assignment.class);
        verify(assignmentRepository).saveAndFlush(captor.capture());
        assertSame(study, captor.getValue().getStudy());
        assertEquals(4, captor.getValue().getWeekNo());
    }

    @Test
    void 다른_스터디장의_스터디면_404로_응답한다() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> assignmentService.publish(99L, STUDY_ID, 4)
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, e.getErrorCode());
        verifyNoInteractions(assignmentRepository);
    }

    @Test
    void 이미_공개한_주차는_다시_공개할_수_없다() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
        when(assignmentRepository.existsByStudyIdAndWeekNo(STUDY_ID, 4)).thenReturn(true);

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> assignmentService.publish(LEADER_ID, STUDY_ID, 4)
        );

        assertEquals(ErrorCode.ASSIGNMENT_ALREADY_PUBLISHED, e.getErrorCode());
        verify(assignmentRepository, never()).saveAndFlush(any());
    }

    @Test
    void 동시에_두_번_공개해도_409로_응답한다() {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
        when(assignmentRepository.existsByStudyIdAndWeekNo(STUDY_ID, 4)).thenReturn(false);
        when(assignmentRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        BusinessException e = assertThrows(
                BusinessException.class,
                () -> assignmentService.publish(LEADER_ID, STUDY_ID, 4)
        );

        assertEquals(ErrorCode.ASSIGNMENT_ALREADY_PUBLISHED, e.getErrorCode());
    }

    @Test
    void 주차_번호가_1보다_작으면_400으로_응답한다() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> assignmentService.publish(LEADER_ID, STUDY_ID, 0)
        );

        assertEquals(ErrorCode.INVALID_REQUEST, e.getErrorCode());
        verifyNoInteractions(studyRepository, assignmentRepository);
    }
}
