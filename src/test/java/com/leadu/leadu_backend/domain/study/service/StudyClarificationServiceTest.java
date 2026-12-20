package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.study.dto.StudyBasicInfoRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyClarificationRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyMaterialsRequest;
import org.junit.jupiter.api.Test;

import java.util.List;

import com.leadu.leadu_backend.domain.study.type.LevelDifference;
import com.leadu.leadu_backend.domain.study.type.ParticipantLevel;
import com.leadu.leadu_backend.domain.study.type.StudyMode;
import static org.assertj.core.api.Assertions.assertThat;

class StudyClarificationServiceTest {

    private final StudyClarificationService service =
            new StudyClarificationService();

    @Test
    void 목표가_비어있으면_목표_질문을_생성한다() {
        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "백엔드",
                "",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                6,
                1,
                StudyMode.ONLINE,
                180,
                "",
                ""
        );

        StudyMaterialsRequest materials =
                new StudyMaterialsRequest(false, List.of());

        StudyClarificationRequest request =
                new StudyClarificationRequest(basicInfo, materials);

        var response = service.generateQuestions(request);

        assertThat(response.questions())
                .extracting(question -> question.key())
                .contains("goal");
    }

    @Test
    void 세부분야가_비어있으면_세부분야_질문을_생성한다() {
        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "",
                "백엔드 기초 학습",
                ParticipantLevel.BEGINNER,
                LevelDifference.SMALL,
                6,
                1,
                StudyMode.ONLINE,
                180,
                "",
                ""
        );

        StudyClarificationRequest request =
                new StudyClarificationRequest(
                        basicInfo,
                        new StudyMaterialsRequest(false, List.of())
                );

        var response = service.generateQuestions(request);

        assertThat(response.questions())
                .extracting(question -> question.key())
                .contains("subField");
    }

    @Test
    void 자료가_없으면_학습방향_질문을_생성한다() {
        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "백엔드",
                "백엔드 기초 학습",
                ParticipantLevel.UNKNOWN,
                LevelDifference.UNKNOWN,
                6,
                1,
                StudyMode.ONLINE,
                180,
                "",
                ""
        );

        StudyClarificationRequest request =
                new StudyClarificationRequest(
                        basicInfo,
                        new StudyMaterialsRequest(false, List.of())
                );

        var response = service.generateQuestions(request);

        assertThat(response.questions())
                .extracting(question -> question.key())
                .contains("learningFocus");
    }

    @Test
    void 보충질문은_최대_두개만_생성한다() {
        StudyBasicInfoRequest basicInfo = new StudyBasicInfoRequest(
                "스프링 스터디",
                "개발",
                "",
                "",
                ParticipantLevel.UNKNOWN,
                LevelDifference.UNKNOWN,
                6,
                1,
                StudyMode.ONLINE,
                180,
                "",
                ""
        );

        StudyClarificationRequest request =
                new StudyClarificationRequest(
                        basicInfo,
                        new StudyMaterialsRequest(false, List.of())
                );

        var response = service.generateQuestions(request);

        assertThat(response.questions())
                .hasSize(2)
                .extracting(question -> question.key())
                .containsExactly("goal", "subField");
    }

}