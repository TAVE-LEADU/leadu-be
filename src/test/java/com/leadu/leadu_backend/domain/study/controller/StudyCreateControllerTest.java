package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.study.dto.StudyCreateRequest;
import com.leadu.leadu_backend.domain.study.dto.StudyCreateResponse;
import com.leadu.leadu_backend.domain.study.service.StudyCreateService;
import com.leadu.leadu_backend.global.response.ApiResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudyCreateControllerTest {

    @Test
    void 스터디_생성_요청을_서비스에_전달한다() {
        StudyCreateService service =
                mock(StudyCreateService.class);
        StudyCreateController controller =
                new StudyCreateController(service);

        Long leaderId = 1L;
        StudyCreateRequest request =
                mock(StudyCreateRequest.class);
        StudyCreateResponse expected =
                new StudyCreateResponse(10L);

        when(service.create(leaderId, request))
                .thenReturn(expected);

        ApiResponse<StudyCreateResponse> response =
                controller.create(leaderId, request);

        assertSame(expected, response.data());
        verify(service).create(leaderId, request);
    }
}