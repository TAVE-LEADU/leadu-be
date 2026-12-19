package com.leadu.leadu_backend.domain.study.entity;

import com.leadu.leadu_backend.domain.leader.entity.Leader;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Study {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leader_id", nullable = false)
    private Leader leader;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 64)
    private String inviteCode;

    public Study(Leader leader, String name, String inviteCode) {
        this.leader = leader;
        this.name = name;
        this.inviteCode = inviteCode;
    }
}

