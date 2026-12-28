package com.leadu.leadu_backend.domain.study.controller;

import com.leadu.leadu_backend.domain.auth.service.JwtTokenService;
import com.leadu.leadu_backend.domain.leader.entity.Leader;
import com.leadu.leadu_backend.domain.leader.repository.LeaderRepository;
import com.leadu.leadu_backend.domain.study.entity.Study;
import com.leadu.leadu_backend.domain.study.entity.StudyClarificationAnswer;
import com.leadu.leadu_backend.domain.study.entity.StudyMaterial;
import com.leadu.leadu_backend.domain.study.entity.StudyPlanProfile;
import com.leadu.leadu_backend.domain.study.repository.StudyClarificationAnswerRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyMaterialRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyPlanProfileRepository;
import com.leadu.leadu_backend.domain.study.repository.StudyRepository;
import com.leadu.leadu_backend.domain.study.type.LevelDifference;
import com.leadu.leadu_backend.domain.study.type.ParticipantLevel;
import com.leadu.leadu_backend.domain.study.type.StudyMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_LEADU_QWEN_E2E", matches = "true")
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:postgresql://127.0.0.1:5433/leadu",
                "spring.security.oauth2.client.registration.google.client-id=local-e2e",
                "spring.security.oauth2.client.registration.google.client-secret=local-e2e",
                "leadu.ai.generation-url=http://127.0.0.1:8000/curriculum/generate"
        }
)
class StudyPlanGenerationIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired LeaderRepository leaderRepository;
    @Autowired StudyRepository studyRepository;
    @Autowired StudyPlanProfileRepository profileRepository;
    @Autowired StudyMaterialRepository materialRepository;
    @Autowired StudyClarificationAnswerRepository answerRepository;
    @Autowired JwtTokenService jwtTokenService;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void 스터디장_토큰으로_요청하면_Qwen이_생성한_2주_계획을_조회한다() throws Exception {
        String fixtureId = UUID.randomUUID().toString();
        Leader leader = leaderRepository.save(new Leader(
                "e2e-" + fixtureId, "테스트 스터디장", fixtureId + "@example.com"));
        Study study = studyRepository.save(new Study(leader, "Python CSV 스터디", fixtureId));
        StudyPlanProfile profile = profileRepository.save(new StudyPlanProfile(
                study, "개발", "Python 데이터 처리",
                "CSV에서 항목별 지출 합계를 출력하는 프로그램 1개를 완성한다.",
                ParticipantLevel.BEGINNER, LevelDifference.SMALL,
                2, 1, StudyMode.ONLINE, 120, "빈 금액 행 처리", "웹 프레임워크"));

        materialRepository.save(new StudyMaterial(
                study, "CSV 실습 자료", null, "1. CSV 행 읽기\n2. 항목별 금액 합산"));
        answerRepository.save(new StudyClarificationAnswer(
                profile, "learningFocus", "개념 설명은 짧게 하고 직접 코드를 작성하는 실습을 늘려주세요."));

        String token = jwtTokenService.generateLeaderAccessToken(leader.getId());
        String url = "http://127.0.0.1:" + port
                + "/api/studies/" + study.getId() + "/plan-generations";

        var post = http.send(request(url, token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(202, post.statusCode(), post.body());
        var accepted = json.readTree(post.body()).path("data");
        assertEquals("PENDING", accepted.path("status").asText());
        UUID generationId = UUID.fromString(accepted.path("generationId").asText());

        long deadline = System.nanoTime() + Duration.ofMinutes(5).plusSeconds(15).toNanos();
        while (System.nanoTime() < deadline) {
            var get = http.send(request(url + "/" + generationId, token).GET().build(),
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(200, get.statusCode(), get.body());
            var data = json.readTree(get.body()).path("data");
            String status = data.path("status").asText();

            if ("SUCCEEDED".equals(status)) {
                var preview = data.path("preview");
                assertFalse(preview.path("finalGoal").asText().isBlank());
                var weeks = preview.path("weeks");
                assertEquals(2, weeks.size());
                assertEquals(1, weeks.get(0).path("number").asInt());
                assertEquals(2, weeks.get(1).path("number").asInt());
                return;
            }

            assertTrue("PENDING".equals(status) || "RUNNING".equals(status), get.body());
            Thread.sleep(2_000);
        }

        fail("제한 시간 내에 생성이 끝나지 않았습니다. generationId=" + generationId);
    }

    private HttpRequest.Builder request(String url, String token) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token);
    }
}