package com.leadu.leadu_backend.domain.study.client;

import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.leadu.leadu_backend.domain.study.dto.StudyPlanPreviewResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CurriculumClient {

    private final RestClient restClient;
    private final String generationUrl;

    public CurriculumClient(
            @Value("${leadu.ai.generation-url:}") String generationUrl,
            @Value("${leadu.ai.connect-timeout-ms:5000}") int connectTimeoutMs,
            @Value("${leadu.ai.read-timeout-ms:300000}") int readTimeoutMs
    ) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeoutMs);
        requestFactory.setReadTimeout(readTimeoutMs);

        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
        this.generationUrl = generationUrl;
    }

    public StudyPlanPreviewResponse generate(StudyPlanGenerationInput input) {
        if (generationUrl.isBlank()) {
            throw new RestClientException("AI 생성 URL이 설정되지 않았습니다.");
        }

        StudyPlanPreviewResponse preview = restClient.post()
                .uri(generationUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(input)
                .retrieve()
                .body(StudyPlanPreviewResponse.class);

        if (preview == null) {
            throw new RestClientException("AI 생성 서버의 응답 본문이 비어 있습니다.");
        }
        return preview;
    }
}