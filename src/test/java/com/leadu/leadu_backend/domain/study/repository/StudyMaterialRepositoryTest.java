package com.leadu.leadu_backend.domain.study.repository;

import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import org.junit.jupiter.api.Test;

import java.lang.reflect.ParameterizedType;

import static org.assertj.core.api.Assertions.assertThat;

class StudyMaterialRepositoryTest {

    @Test
    void StudyMaterial_엔티티를_관리한다() {
        ParameterizedType repositoryType =
                (ParameterizedType) StudyMaterialRepository.class.getGenericInterfaces()[0];

        assertThat(repositoryType.getActualTypeArguments()[0])
                .isEqualTo(StudyMaterial.class);
    }
}
