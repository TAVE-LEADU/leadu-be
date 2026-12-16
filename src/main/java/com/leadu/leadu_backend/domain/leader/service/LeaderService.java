package com.leadu.leadu_backend.domain.leader.service;

import com.leadu.leadu_backend.domain.leader.dto.LeaderResponse;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.leader.repository.LeaderRepository;
import com.leadu.leadu_backend.global.exception.BusinessException;
import com.leadu.leadu_backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LeaderService {

    private final LeaderRepository leaderRepository;

    @Transactional
    public Leader findOrCreate(String googleId, String name, String email) {

        return leaderRepository.findByGoogleId(googleId)
                .map(leader -> {
                    leader.updateProfile(name, email);
                    return leader;
                })
                .orElseGet(() -> leaderRepository.save(new Leader(googleId, name, email)));
    }

    @Transactional(readOnly = true)
    public LeaderResponse getMyInfo(Long leaderId) {
        Leader leader = leaderRepository.findById(leaderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LEADER_NOT_FOUND));

        return new LeaderResponse(
                leader.getId(),
                leader.getName(),
                leader.getEmail()
        );
    }
}