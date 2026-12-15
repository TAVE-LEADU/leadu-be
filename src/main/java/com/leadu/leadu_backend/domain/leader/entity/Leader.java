package com.leadu.leadu_backend.domain.leader.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "leader")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Leader {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255, updatable = false)
    private String googleId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public Leader(String googleId, String name, String email) {
        this.googleId = googleId;
        this.name = name;
        this.email = email;

        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Google 이름이나 이메일이 변경된 경우 업데이트
    public void updateProfile(String name, String email) {
        if (!Objects.equals(this.name, name)
                || !Objects.equals(this.email, email)) {
            this.name = name;
            this.email = email;
            this.updatedAt = Instant.now();
        }
    }
}
