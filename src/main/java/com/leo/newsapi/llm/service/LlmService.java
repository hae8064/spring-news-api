package com.leo.newsapi.llm.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class LlmService {

    private static final String GEMINI_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent";
    private static final int MAX_RETRIES = 2;

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${app.gemini.api-key}")
    private String apiKey;

    public String summarize(String title, String content, String pubDate) {
        String truncated = content.length() > 3000 ? content.substring(0, 3000) : content;
        String prompt = String.format("""
                다음 경제 뉴스를 3~4문장으로 간결하게 요약해줘.
                제목: %s
                기사날짜: %s
                내용: %s
                """, title, pubDate, truncated);

        return callWithRetry(prompt, 0.3, 200, "요약");
    }

    public String generateInsights(List<Map<String, String>> newsList) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < newsList.size(); i++) {
            Map<String, String> n = newsList.get(i);
            sb.append(String.format("%d. %s: %s\n\n", i + 1, n.get("title"), n.get("description")));
        }

        String prompt = String.format("""
                다음 여러 경제 뉴스를 기반으로 최근 경제 흐름과 핵심 인사이트를 3~4문장으로 분석해줘.

                뉴스 목록:
                %s
                """, sb.toString());

        return callWithRetry(prompt, 0.5, 300, "인사이트 생성");
    }

    private String callWithRetry(String prompt, double temperature, int maxTokens, String operationName) {
        Exception lastError = null;

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                return callGeminiApi(prompt, temperature, maxTokens);
            } catch (HttpClientErrorException | HttpServerErrorException e) {
                lastError = e;
                int status = e.getStatusCode().value();

                if (status == 429 || status >= 500) {
                    long wait = attempt * 2000L;
                    log.warn("{} 재시도중 ({}/{}) – {}ms 대기", operationName, attempt, MAX_RETRIES, wait);
                    try {
                        Thread.sleep(wait);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                    continue;
                }

                log.error("{} 에러 (status={})", operationName, status, e);
                throw e;
            } catch (Exception e) {
                log.error("{} 에러", operationName, e);
                throw e;
            }
        }

        log.error("{} 최종 실패", operationName, lastError);
        return operationName + " 실패";
    }

    @SuppressWarnings("unchecked")
    private String callGeminiApi(String prompt, double temperature, int maxTokens) {
        String url = GEMINI_URL + "?key=" + apiKey;

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                )),
                "generationConfig", Map.of(
                        "temperature", temperature,
                        "maxOutputTokens", maxTokens
                )
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<Map> response = restTemplate.exchange(
                url, HttpMethod.POST, new HttpEntity<>(requestBody, headers), Map.class);

        Map<String, Object> body = response.getBody();
        if (body == null) throw new RuntimeException("Gemini API 응답이 비어있습니다.");

        List<Map<String, Object>> candidates = (List<Map<String, Object>>) body.get("candidates");
        Map<String, Object> contentMap = (Map<String, Object>) candidates.get(0).get("content");
        List<Map<String, Object>> parts = (List<Map<String, Object>>) contentMap.get("parts");
        return ((String) parts.get(0).get("text")).trim();
    }
}
