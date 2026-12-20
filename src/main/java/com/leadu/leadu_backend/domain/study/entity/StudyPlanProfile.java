package com.leadu.leadu_backend.domain.study.entity;
import com.leadu.leadu_backend.domain.study.type.LevelDifference;
import com.leadu.leadu_backend.domain.study.type.ParticipantLevel;
import com.leadu.leadu_backend.domain.study.type.StudyMode;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;


@Entity
@Table(name = "study_plan_profile")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyPlanProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_id", nullable = false, unique = true)
    private Study study;

    @Column(nullable = false, length = 100)
    private String field;

    @Column(length = 100)
    private String subField;

    @Column(nullable = false, columnDefinition = "text")
    private String goal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ParticipantLevel participantLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LevelDifference levelDifference;

    @Column(nullable = false)
    private Integer durationWeeks;

    @Column(nullable = false)
    private Integer sessionsPerWeek;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StudyMode studyMode;

    @Column(nullable = false)
    private Integer weeklyStudyMinutes;

    @Column(columnDefinition = "text")
    private String mustInclude;

    @Column(columnDefinition = "text")
    private String mustExclude;

    public StudyPlanProfile(
            Study study,
            String field,
            String subField,
            String goal,
            ParticipantLevel participantLevel,
            LevelDifference levelDifference,
            Integer durationWeeks,
            Integer sessionsPerWeek,
            StudyMode studyMode,
            Integer weeklyStudyMinutes,
            String mustInclude,
            String mustExclude
    ) {
        this.study = study;
        this.field = field;
        this.subField = subField;
        this.goal = goal;
        this.participantLevel = participantLevel;
        this.levelDifference = levelDifference;
        this.durationWeeks = durationWeeks;
        this.sessionsPerWeek = sessionsPerWeek;
        this.studyMode = studyMode;
        this.weeklyStudyMinutes = weeklyStudyMinutes;
        this.mustInclude = mustInclude;
        this.mustExclude = mustExclude;
    }
}
