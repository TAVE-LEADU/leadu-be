package com.leadu.leadu_backend.domain.study.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "study_material")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyMaterial {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false)
    private Study study;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(nullable = false, length = 2048)
    private String link;

    @Column(columnDefinition = "text")
    private String outline;

    public StudyMaterial(
            Study study,
            String title,
            String link,
            String outline
    ) {
        this.study = study;
        this.title = title;
        this.link = link;
        this.outline = outline;
    }
}
