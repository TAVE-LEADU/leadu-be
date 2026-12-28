package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.member.config.PinConfig;
import com.leadu.leadu_backend.domain.member.dto.MemberPinResponse;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    private static final Long LEADER_ID = 2L;
    private static final Long STUDY_ID = 1L;
    private static final Long MEMBER_ID = 7L;

    private static final String OLD_HASH = "old-pin-hash";
    private static final String OTHER_HASH = "other-pin-hash";
    private static final String NEW_HASH = "new-pin-hash";

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder pinPasswordEncoder;

    @Mock
    private StudyRepository studyRepository;

    @InjectMocks
    private MemberService memberService;

    private Leader leader;
    private Study study;
    private Member member;

    @BeforeEach
    void setUp() {
        leader = new Leader("test-google-id", "테스트 스터디장", "leader@example.com");
        ReflectionTestUtils.setField(leader, "id", LEADER_ID);
        study = new Study(leader, "CS 스터디", "test-invite-code");
        ReflectionTestUtils.setField(study, "id", 1L);

        member = Member.createPinMember(study, OLD_HASH);
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
    }

    @Test
    @DisplayName("전체 인원수에 맞춰 스터디장 및 일반 스터디원을 생성하고 PIN을 발급한다")
    void createMembers() {
        mockMemberSave();
        when(pinPasswordEncoder.encode(anyString()))
                .thenAnswer(invocation -> "hash:" + invocation.getArgument(0, String.class));

        List<MemberPinResponse> responses = memberService.createMembers(study, 5);

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository, times(5)).save(captor.capture());
        verify(pinPasswordEncoder, times(4)).encode(anyString());

        List<Member> members = captor.getAllValues();

        Member leaderMember = members.get(0);
        assertSame(study, leaderMember.getStudy());
        assertSame(leader, leaderMember.getLeader());
        assertEquals(leader.getName(), leaderMember.getName());
        assertNull(leaderMember.getPinHash());
        assertNotNull(leaderMember.getJoinedAt());

        assertEquals(4, responses.size());
        assertEquals(4L, responses.stream().map(MemberPinResponse::pin).distinct().count());

        for (int i = 0; i < responses.size(); i++) {
            Member member = members.get(i + 1);
            MemberPinResponse response = responses.get(i);

            assertSame(study, member.getStudy());
            assertNull(member.getLeader());
            assertNull(member.getName());
            assertNull(member.getJoinedAt());
            assertNull(member.getRemovedAt());
            assertEquals(0, member.getAuthVersion());
            assertEquals(member.getId(), response.memberId());
            assertTrue(response.pin().matches("[0-9]{4}"));
            assertEquals("hash:" + response.pin(), member.getPinHash());
            verify(pinPasswordEncoder).encode(response.pin());
        }
    }

    @Test
    @DisplayName("전체 인원이 1명이면 스터디장만 생성하고 PIN을 발급하지 않는다")
    void createLeaderOnly() {
        mockMemberSave();

        List<MemberPinResponse> responses = memberService.createMembers(study, 1);

        assertTrue(responses.isEmpty());
        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository).save(captor.capture());
        assertSame(leader, captor.getValue().getLeader());
        assertNull(captor.getValue().getPinHash());
        verifyNoInteractions(pinPasswordEncoder);
    }

    @Test
    @DisplayName("전체 인원 100명까지 생성하고 중복 없는 PIN 99개를 발급한다")
    void createMaximumMembers() {
        mockMemberSave();
        when(pinPasswordEncoder.encode(anyString())).thenReturn("mock-hash");

        List<MemberPinResponse> responses = memberService.createMembers(study, 100);

        assertEquals(99, responses.size());
        assertEquals(99L, responses.stream().map(MemberPinResponse::pin).distinct().count());
        assertTrue(responses.stream().allMatch(response -> response.pin().matches("[0-9]{4}")));
        verify(memberRepository, times(100)).save(any(Member.class));
        verify(pinPasswordEncoder, times(99)).encode(anyString());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    @DisplayName("전체 인원수가 허용 범위를 벗어나면 생성하지 않는다")
    void rejectInvalidMemberCount(int totalMemberCount) {
        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberService.createMembers(study, totalMemberCount)
        );

        assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        verifyNoInteractions(memberRepository, pinPasswordEncoder);
    }

    @Test
    @DisplayName("이미 멤버가 생성된 스터디에는 추가로 발급하지 않는다")
    void rejectAlreadyCreatedMembers() {
        when(memberRepository.existsByStudyId(study.getId())).thenReturn(true);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberService.createMembers(study, 5)
        );

        assertEquals(ErrorCode.MEMBERS_ALREADY_CREATED, exception.getErrorCode());
        verify(memberRepository).existsByStudyId(study.getId());
        verify(memberRepository, never()).save(any(Member.class));
        verifyNoInteractions(pinPasswordEncoder);
    }

    @Test
    @DisplayName("실제 PIN 인코더 사용 시 해시로 저장되고 원본 PIN으로 검증할 수 있다")
    void storeEncodedPin() {
        mockMemberSave();
        // 실제 환경변수 대신 테스트 실행마다 임시 Pepper를 생성한다.
        PasswordEncoder encoder = new PinConfig().pinPasswordEncoder(UUID.randomUUID().toString());
        MemberService service = new MemberService(memberRepository, encoder, studyRepository);

        MemberPinResponse response = service.createMembers(study, 2).get(0);

        ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
        verify(memberRepository, times(2)).save(captor.capture());

        String pinHash = captor.getAllValues().get(1).getPinHash();
        assertNotEquals(response.pin(), pinHash);
        assertTrue(encoder.matches(response.pin(), pinHash));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("참여 여부와 관계없이 PIN을 재발급하고 기존 참여 정보를 유지한다")
    void reissuePin(boolean joined) {
        if (joined) {
            member.join("홍길동");
        }

        String previousName = member.getName();
        Instant previousJoinedAt = member.getJoinedAt();

        ReflectionTestUtils.setField(member, "authVersion", 2);
        ReflectionTestUtils.setField(member, "updatedAt", Instant.EPOCH);

        mockReissueTarget();

        when(pinPasswordEncoder.encode(anyString()))
                .thenReturn(NEW_HASH);

        MemberPinResponse response = memberService.reissuePin(
                LEADER_ID, STUDY_ID, MEMBER_ID
        );

        // 신규 PIN 및 인증 버전 검증
        assertEquals(MEMBER_ID, response.memberId());
        assertTrue(response.pin().matches("[0-9]{4}"));
        assertEquals(NEW_HASH, member.getPinHash());
        assertEquals(3, member.getAuthVersion());

        // 기존 참여 정보 유지 검증
        assertEquals(MEMBER_ID, member.getId());
        assertSame(study, member.getStudy());
        assertEquals(previousName, member.getName());
        assertEquals(previousJoinedAt, member.getJoinedAt());
        assertNull(member.getRemovedAt());
        assertTrue(member.getUpdatedAt().isAfter(Instant.EPOCH));

        // 기존 PIN 및 다른 멤버의 PIN과 중복 검증
        verify(pinPasswordEncoder).matches(response.pin(), OLD_HASH);
        verify(pinPasswordEncoder).matches(response.pin(), OTHER_HASH);
        verify(pinPasswordEncoder).encode(response.pin());

        // Study → Member 순서로 락 조회 메서드를 호출하는지 확인
        InOrder order = inOrder(studyRepository, memberRepository);

        order.verify(studyRepository).findByIdForUpdate(STUDY_ID);
        order.verify(memberRepository)
                .findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID);
        order.verify(memberRepository)
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID);
    }

    @Test
    @DisplayName("기존 PIN 또는 다른 멤버의 PIN과 중복되면 다시 생성한다")
    void retryDuplicatePin() {
        mockReissueTarget();

        // 첫 번째 시도: 기존 PIN과 중복
        // 두 번째 시도: 다른 멤버의 PIN과 중복
        // 세 번째 시도: 중복 없음
        when(pinPasswordEncoder.matches(anyString(), eq(OLD_HASH)))
                .thenReturn(true, false, false);

        when(pinPasswordEncoder.matches(anyString(), eq(OTHER_HASH)))
                .thenReturn(true, false);

        when(pinPasswordEncoder.encode(anyString()))
                .thenReturn(NEW_HASH);

        MemberPinResponse response = memberService.reissuePin(
                LEADER_ID, STUDY_ID, MEMBER_ID
        );

        verify(pinPasswordEncoder, times(3))
                .matches(anyString(), eq(OLD_HASH));

        verify(pinPasswordEncoder, times(2))
                .matches(anyString(), eq(OTHER_HASH));

        // 중복 검증을 통과한 PIN만 해싱 및 저장
        verify(pinPasswordEncoder).encode(response.pin());
        assertEquals(NEW_HASH, member.getPinHash());
        assertEquals(1, member.getAuthVersion());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("본인 소유가 아니거나 존재하지 않는 스터디의 PIN 재발급을 거부한다")
    void rejectUnownedStudy(boolean exists) {
        when(studyRepository.findByIdForUpdate(STUDY_ID))
                .thenReturn(exists ? Optional.of(study) : Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberService.reissuePin(3L, STUDY_ID, MEMBER_ID)
        );

        assertEquals(ErrorCode.STUDY_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(memberRepository, pinPasswordEncoder);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("내보냈거나 존재하지 않는 멤버의 PIN 재발급을 거부한다")
    void rejectUnavailableMember(boolean exists) {
        when(studyRepository.findByIdForUpdate(STUDY_ID))
                .thenReturn(Optional.of(study));

        if (exists) {
            ReflectionTestUtils.setField(member, "removedAt", Instant.now());
        }

        when(memberRepository.findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID))
                .thenReturn(exists ? Optional.of(member) : Optional.empty());

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberService.reissuePin(LEADER_ID, STUDY_ID, MEMBER_ID)
        );

        assertEquals(ErrorCode.MEMBER_NOT_FOUND, exception.getErrorCode());
        assertEquals(OLD_HASH, member.getPinHash());
        assertEquals(0, member.getAuthVersion());

        verifyNoInteractions(pinPasswordEncoder);
    }

    @Test
    @DisplayName("스터디장의 PIN 재발급을 거부한다")
    void rejectLeaderMember() {
        Member leaderMember = Member.createLeaderMember(study);
        ReflectionTestUtils.setField(leaderMember, "id", MEMBER_ID);

        when(studyRepository.findByIdForUpdate(STUDY_ID))
                .thenReturn(Optional.of(study));

        when(memberRepository.findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.of(leaderMember));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> memberService.reissuePin(LEADER_ID, STUDY_ID, MEMBER_ID)
        );

        assertEquals(ErrorCode.INVALID_REQUEST, exception.getErrorCode());
        assertNull(leaderMember.getPinHash());
        assertEquals(0, leaderMember.getAuthVersion());

        verifyNoInteractions(pinPasswordEncoder);
    }

    private void mockMemberSave() {
        // 실제 DB의 IDENTITY 발급을 모킹한다.
        AtomicLong sequence = new AtomicLong(1L);
        when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> {
            Member member = invocation.getArgument(0);
            ReflectionTestUtils.setField(member, "id", sequence.getAndIncrement());
            return member;
        });
    }

    // 재발급 대상 및 동일 스터디의 유효한 멤버 조회 설정
    private void mockReissueTarget() {
        Member leaderMember = Member.createLeaderMember(study);
        Member otherMember = Member.createPinMember(study, OTHER_HASH);

        when(studyRepository.findByIdForUpdate(STUDY_ID))
                .thenReturn(Optional.of(study));

        when(memberRepository.findByIdAndStudyIdForUpdate(MEMBER_ID, STUDY_ID))
                .thenReturn(Optional.of(member));

        when(memberRepository
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(STUDY_ID))
                .thenReturn(List.of(leaderMember, member, otherMember));
    }
}