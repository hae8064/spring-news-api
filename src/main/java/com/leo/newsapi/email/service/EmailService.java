package com.leo.newsapi.email.service;

import com.leo.newsapi.common.dto.NewsItem;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.from}")
    private String fromAddress;

    public void sendNewsEmail(String to, List<NewsItem> economyNews, List<NewsItem> estateNews) {
        try {
            String html = generateNewsEmail(economyNews, estateNews);

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(String.format("📰 오늘의 뉴스 요약 - %s",
                    LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy. M. d."))));
            helper.setText(html, true);

            mailSender.send(message);
            log.info("이메일 발송 성공: {}", to);
        } catch (MessagingException e) {
            log.error("이메일 발송 실패: {}", to, e);
            throw new RuntimeException("이메일 발송 실패", e);
        }
    }

    public void sendNewsToSubscribers(List<String> subscribers,
                                      List<NewsItem> economyNews,
                                      List<NewsItem> estateNews) {
        AtomicInteger success = new AtomicInteger(0);
        AtomicInteger fail = new AtomicInteger(0);

        List<CompletableFuture<Void>> futures = subscribers.stream()
                .map(email -> CompletableFuture.runAsync(() -> {
                    try {
                        sendNewsEmail(email, economyNews, estateNews);
                        success.incrementAndGet();
                    } catch (Exception e) {
                        fail.incrementAndGet();
                    }
                }))
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        log.info("이메일 발송 완료: 성공 {}건, 실패 {}건", success.get(), fail.get());
    }

    private String generateNewsEmail(List<NewsItem> economyNews, List<NewsItem> estateNews) {
        LocalDate today = LocalDate.now();
        String[] weekdays = {"월", "화", "수", "목", "금", "토", "일"};
        String weekday = weekdays[today.getDayOfWeek().ordinal()];
        String dateStr = String.format("%d년 %d월 %d일 %s요일",
                today.getYear(), today.getMonthValue(), today.getDayOfMonth(), weekday);

        StringBuilder economyHtml = new StringBuilder();
        for (NewsItem news : economyNews) {
            economyHtml.append(buildNewsItemHtml(news));
        }

        StringBuilder estateHtml = new StringBuilder();
        for (NewsItem news : estateNews) {
            estateHtml.append(buildNewsItemHtml(news));
        }

        return String.format("""
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: 'Malgun Gothic', sans-serif; line-height: 1.6; color: #333; }
                        .container { max-width: 800px; margin: 0 auto; padding: 20px; }
                        .header { background-color: #4CAF50; color: white; padding: 20px; text-align: center; }
                        .section { margin: 30px 0; }
                        .section-title { font-size: 24px; font-weight: bold; color: #2c3e50; border-bottom: 3px solid #4CAF50; padding-bottom: 10px; margin-bottom: 20px; }
                        .news-item { margin: 20px 0; padding: 15px; background-color: #f9f9f9; border-left: 4px solid #4CAF50; }
                        .news-title { font-size: 18px; font-weight: bold; color: #2c3e50; margin-bottom: 10px; }
                        .news-summary { color: #555; margin: 10px 0; line-height: 1.8; }
                        .news-link { color: #4CAF50; text-decoration: none; font-weight: bold; }
                        .news-link:hover { text-decoration: underline; }
                        .footer { text-align: center; margin-top: 40px; padding-top: 20px; border-top: 1px solid #ddd; color: #777; font-size: 12px; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header">
                            <h1>📰 오늘의 뉴스요약</h1>
                            <p>%s</p>
                        </div>
                        <div class="section">
                            <h2 class="section-title">💰 경제 뉴스</h2>
                            %s
                        </div>
                        <div class="section">
                            <h2 class="section-title">🏠 부동산 뉴스</h2>
                            %s
                        </div>
                        <div class="footer">
                            <p>이 메일은 구독 신청하신 분께 발송되었습니다.</p>
                            <p>구독 취소를 원하시면 링크를 클릭해주세요.</p>
                        </div>
                    </div>
                </body>
                </html>
                """, dateStr, economyHtml.toString(), estateHtml.toString());
    }

    private String buildNewsItemHtml(NewsItem news) {
        return String.format("""
                <div class="news-item">
                    <div class="news-title">%s</div>
                    <div class="news-summary">%s</div>
                    <a href="%s" class="news-link">전체 기사 보기 →</a>
                </div>
                """, news.getTitle(), news.getSummary(), news.getOriginallink());
    }
}
