package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.study.dto.StudyClarificationResponse;
import com.leadu.leadu_backend.domain.study.service.StudyClarificationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class StudyClarificationControllerTest {

    @Test
    void 보충질문_API는_서비스_결과를_반환한다() throws Exception {
        StudyClarificationService service =
                mock(StudyClarificationService.class);

        StudyClarificationResponse response =
                new StudyClarificationResponse(
                        List.of(
                                new StudyClarificationResponse.ClarificationQuestion(
                                        "goal",
                                        "구체적인 목표는 무엇인가요?"
                                )
                        )
                );

        when(service.generateQuestions(any()))
                .thenReturn(response);

        MockMvc mockMvc = standaloneSetup(
                new StudyClarificationController(service)
        ).build();

        mockMvc.perform(
                        post("/api/studies/clarification")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "basicInfo": {
                                            "name": "스프링 스터디",
                                            "field": "개발",
                                            "subField": "백엔드",
                                            "goal": "",
                                            "participantLevel": "BEGINNER",
                                            "levelDifference": "SMALL",
                                            "durationWeeks": 6,
                                            "sessionsPerWeek": 1,
                                            "studyMode": "ONLINE",
                                            "weeklyStudyMinutes": 180,
                                            "mustInclude": "",
                                            "mustExclude": ""
                                          },
                                          "materials": {
                                            "hasMaterials": false,
                                            "materials": []
                                          }
                                        }
                                        """)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.questions[0].key")
                        .value("goal"));
    }
}