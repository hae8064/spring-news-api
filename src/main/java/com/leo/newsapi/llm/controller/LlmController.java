package com.leo.newsapi.llm.controller;

import com.leo.newsapi.llm.service.LlmService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/llm")
@RequiredArgsConstructor
public class LlmController {

    private final LlmService llmService;

    @PostMapping("/insights")
    public ResponseEntity<String> generateInsights(@RequestBody List<Map<String, String>> newsList) {
        return ResponseEntity.ok(llmService.generateInsights(newsList));
    }
}
