package com.leo.newsapi.scheduler.controller;

import com.leo.newsapi.scheduler.service.SchedulerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/scheduler")
@RequiredArgsConstructor
public class SchedulerController {

    private final SchedulerService schedulerService;

    @GetMapping("/test-email")
    public ResponseEntity<String> testEmail() {
        schedulerService.sendDailyNewsEmail();
        return ResponseEntity.ok("뉴스 이메일 발송 테스트 실행됨");
    }
}
