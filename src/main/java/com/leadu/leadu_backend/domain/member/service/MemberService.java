package com.leadu.leadu_backend.domain.member.service;

import com.leadu.leadu_backend.domain.member.dto.MemberPinResponse;
import com.leadu.leadu_backend.domain.member.entity.Member;
import com.leadu.leadu_backend.domain.member.repository.MemberRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MemberService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final MemberRepository memberRepository;
    private final PasswordEncoder pinPasswordEncoder;
    private final StudyRepository studyRepository;

    @Transactional
    public List<MemberPinResponse> createMembers(Study study, int totalMemberCount) {

        if (totalMemberCount < 1 || totalMemberCount > 100) { // 최대 인원수가 정해지면 수정
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        if (memberRepository.existsByStudyId(study.getId())) {
            throw new BusinessException(ErrorCode.MEMBERS_ALREADY_CREATED);
        }

        // 스터디장 참여 정보 생성
        memberRepository.save(Member.createLeaderMember(study));

        int pinMemberCount = totalMemberCount - 1;

        Set<String> usedPins = new HashSet<>();
        List<MemberPinResponse> responses = new ArrayList<>();

        // 일반 스터디원 생성 및 PIN 발급
        while (responses.size() < pinMemberCount) {
            String pin = generatePin();

            // 중복 PIN이면 다시 생성하도록
            if (!usedPins.add(pin)) {
                continue;
            }

            String pinHash = pinPasswordEncoder.encode(pin);

            Member member = memberRepository.save(
                    Member.createPinMember(study, pinHash)
            );

            responses.add(new MemberPinResponse(member.getId(), pin));
        }

        return responses;
    }

    @Transactional
    public MemberPinResponse reissuePin(
            Long leaderId,
            Long studyId,
            Long memberId
    ) {
        // Study 락 획득 및 스터디 소유권 검증
        studyRepository.findByIdForUpdate(studyId)
                .filter(study -> study.getLeader().getId().equals(leaderId))
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.STUDY_NOT_FOUND)
                );

        // Member 락 획득 및 소속 스터디, 내보내기 여부 검증
        Member member = memberRepository
                .findByIdAndStudyIdForUpdate(memberId, studyId)
                .filter(m -> m.getRemovedAt() == null)
                .orElseThrow(() ->
                        new BusinessException(ErrorCode.MEMBER_NOT_FOUND)
                );

        // 스터디장은 PIN 재발급 대상이 아님
        if (member.getLeader() != null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        // 해당 스터디의 유효한 PIN 해시 목록 조회
        List<String> pinHashes = memberRepository
                .findAllByStudyIdAndRemovedAtIsNullOrderByIdAsc(studyId)
                .stream()
                .filter(m -> m.getLeader() == null)
                .map(Member::getPinHash)
                .toList();

        // 기존 PIN 및 다른 스터디원의 PIN과 중복되지 않는 PIN 생성
        while (true) {
            String pin = generatePin();

            boolean duplicated = pinHashes.stream()
                    .anyMatch(hash -> pinPasswordEncoder.matches(pin, hash));

            if (!duplicated) {
                // PIN 변경 및 인증 버전 증가
                member.reissuePin(pinPasswordEncoder.encode(pin));

                return new MemberPinResponse(member.getId(), pin);
            }
        }
    }

    private String generatePin() {
        return String.format(Locale.ROOT, "%04d", SECURE_RANDOM.nextInt(10000));
    }
}
