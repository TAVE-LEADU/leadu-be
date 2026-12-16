package com.leadu.leadu_backend.domain.leader.repository;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeaderRepository extends JpaRepository<Leader, Long> {

    Optional<Leader> findByGoogleId(String googleId);
}
