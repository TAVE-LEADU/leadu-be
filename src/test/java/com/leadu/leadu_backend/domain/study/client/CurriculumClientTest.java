package com.leadu.leadu_backend.domain.study.client;

import com.leadu.leadu_backend.domain.study.dto.StudyPlanGenerationInput;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class CurriculumClientTest {

    private final StudyPlanGenerationInput input = new StudyPlanGenerationInput(
            "CSV 스터디", "개발", "CSV", "항목별 합계 계산",
            null, null, 2, 1, null, 120,
            null, null, List.of(), List.of()
    );

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void 응답_본문이_비어_있으면_예외를_던진다() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/generate", exchange -> {
            try {
                exchange.sendResponseHeaders(200, -1);
            } finally {
                exchange.close();
            }
        });
        server.start();

        var exception = assertThrows(
                RestClientException.class, () -> client(2000).generate(input));

        assertEquals("AI 생성 서버의 응답 본문이 비어 있습니다.", exception.getMessage());
    }

    @Test
    void 응답이_읽기_제한_시간을_넘기면_타임아웃이_발생한다() throws IOException {
        var releaseResponse = new CountDownLatch(1);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/generate", exchange -> {
            try {
                releaseResponse.await(3, TimeUnit.SECONDS);
                exchange.sendResponseHeaders(204, -1);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();

        try {
            var exception = assertThrows(
                    RestClientException.class, () -> client(200).generate(input));

            assertInstanceOf(SocketTimeoutException.class, exception.getMostSpecificCause());
        } finally {
            releaseResponse.countDown();
        }
    }

    private CurriculumClient client(int readTimeoutMs) {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/generate";
        return new CurriculumClient(url, 1000, readTimeoutMs);
    }
}