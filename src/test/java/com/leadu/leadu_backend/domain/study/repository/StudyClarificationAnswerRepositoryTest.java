package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyClarificationAnswer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;

import static org.assertj.core.api.Assertions.assertThat;

class StudyClarificationAnswerRepositoryTest {

    @Test
    void StudyClarificationAnswer_엔티티를_관리한다() {
        ParameterizedType repositoryType =
                (ParameterizedType) StudyClarificationAnswerRepository.class
                        .getGenericInterfaces()[0];

        assertThat(repositoryType.getActualTypeArguments()[0])
                .isEqualTo(StudyClarificationAnswer.class);
    }
}