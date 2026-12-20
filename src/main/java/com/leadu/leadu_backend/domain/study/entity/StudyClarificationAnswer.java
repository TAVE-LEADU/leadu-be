package com.leadu.leadu_backend.domain.study.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "study_clarification_answer",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_study_clarification_answer_profile_key",
                columnNames = {"study_plan_profile_id", "question_key"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyClarificationAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "study_plan_profile_id", nullable = false)
    private StudyPlanProfile studyPlanProfile;

    @Column(name = "question_key", nullable = false, length = 100)
    private String questionKey;

    @Column(nullable = false, columnDefinition = "text")
    private String answer;

    public StudyClarificationAnswer(
            StudyPlanProfile studyPlanProfile,
            String questionKey,
            String answer
    ) {
        this.studyPlanProfile = studyPlanProfile;
        this.questionKey = questionKey;
        this.answer = answer;
    }
}
