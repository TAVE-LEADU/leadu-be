package com.leadu.leadu_backend.domain.study.service;

import com.leadu.leadu_backend.domain.study.dto.StudyClarificationRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyClarificationResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class StudyClarificationService {
    public StudyClarificationResponse generateQuestions(
            StudyClarificationRequest request
    ) {
        List<StudyClarificationResponse.ClarificationQuestion> questions = new ArrayList<>();

        if (request.basicInfo().goal() == null
                || request.basicInfo().goal().isBlank()) {
            questions.add(
                    new StudyClarificationResponse.ClarificationQuestion(
                            "goal",
                            "스터디 종료 후 달성하고 싶은 구체적인 결과는 무엇인가요?"
                    )
            );
        }

        if (request.basicInfo().subField() == null
                || request.basicInfo().subField().isBlank()) {
            questions.add(
                    new StudyClarificationResponse.ClarificationQuestion(
                            "subField",
                            "구체적으로 어떤 세부 분야를 공부하고 싶나요?"
                    )
            );
        }

        if (!request.materials().hasMaterials()) {
            questions.add(
                    new StudyClarificationResponse.ClarificationQuestion(
                            "learningFocus",
                            "참고 자료 없이 계획을 만들 때 개념 학습과 실습 중 어디에 더 비중을 둘까요?"
                    )
            );
        }
        return new StudyClarificationResponse(
                questions.stream()
                        .limit(2)
                        .toList());
    }
}
