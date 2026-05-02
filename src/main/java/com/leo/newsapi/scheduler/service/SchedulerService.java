package com.leo.newsapi.scheduler.service;

import com.leo.newsapi.common.dto.NewsItem;
import com.leo.newsapi.email.service.EmailService;
import com.leo.newsapi.news.service.NewsService;
import com.leo.newsapi.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class SchedulerService {

    private final NewsService newsService;
    private final EmailService emailService;
    private final SubscriptionService subscriptionService;

    @Scheduled(cron = "0 0 7 * * *", zone = "Asia/Seoul")
    public void sendDailyNewsEmail() {
        log.info("일일 뉴스 이메일 발송 시작");

        try {
            List<NewsItem> economyNews = newsService.fetchEconomyNews();
            List<NewsItem> estateNews = newsService.fetchRealEstateNews();

            List<String> subscribers = subscriptionService.getActiveSubscribers();

            if (subscribers.isEmpty()) {
                log.warn("구독자가 없습니다.");
                return;
            }

            emailService.sendNewsToSubscribers(subscribers, economyNews, estateNews);
            log.info("일일 뉴스 이메일 발송 완료");
        } catch (Exception e) {
            log.error("일일 뉴스 이메일 발송 실패", e);
        }
    }
}
