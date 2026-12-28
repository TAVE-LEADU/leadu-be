package com.leadu.leadu_backend.domain.submission.entity;

import com.leadu.leadu_backend.domain.assignment.entity.Assignment;
import com.leadu.leadu_backend.domain.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 한 과제에 스터디원당 제출물 한 개
@Entity
@Table(
        name = "submission",
        uniqueConstraints = @UniqueConstraint(columnNames = {"assignment_id", "member_id"})
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Submission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assignment_id", nullable = false)
    private Assignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "main_link", nullable = false, length = 2048)
    private String mainLink;

    @Column(name = "optional_link", length = 2048)
    private String optionalLink;

    // 체크한 필수 기준 번호 (1부터), DB에는 int 배열로 저장
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "checked_criteria", nullable = false)
    private List<Integer> checkedCriteria = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Difficulty difficulty;

    @Enumerated(EnumType.STRING)
    @Column(name = "time_spent", length = 20)
    private TimeSpent timeSpent;

    @Column(length = 200)
    private String comment;

    @Column(name = "commented_at")
    private LocalDateTime commentedAt;

    // 마지막 제출 시각 (서울 시간)
    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    private Submission(Assignment assignment, Member member) {
        this.assignment = assignment;
        this.member = member;
    }

    public static Submission of(
            Assignment assignment,
            Member member,
            SubmissionContent content,
            LocalDateTime submittedAt
    ) {
        Submission submission = new Submission(assignment, member);
        submission.update(content, submittedAt);
        return submission;
    }

    // 다시 내면 내용 전체와 제출 시각을 새로 덮어씀
    public void update(SubmissionContent content, LocalDateTime submittedAt) {
        this.mainLink = content.mainLink();
        this.optionalLink = content.optionalLink();
        this.checkedCriteria = new ArrayList<>(content.checkedCriteria());
        this.difficulty = content.difficulty();
        this.timeSpent = content.timeSpent();
        this.submittedAt = submittedAt;
    }

    // 스터디장 한 줄 코멘트, 다시 쓰면 덮어씀
    public void writeComment(String comment, LocalDateTime commentedAt) {
        this.comment = comment;
        this.commentedAt = commentedAt;
    }
}
