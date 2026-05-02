package com.leo.newsapi.news.service;

import com.leo.newsapi.common.dto.NewsItem;
import com.leo.newsapi.common.util.DateUtil;
import com.leo.newsapi.crawler.service.CrawlerService;
import com.leo.newsapi.llm.service.LlmService;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@Slf4j
public class NewsService {

    private final CrawlerService crawlerService;
    private final LlmService llmService;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${app.naver.client-id:}")
    private String clientId;

    @Value("${app.naver.client-secret:}")
    private String clientSecret;

    private static final String RANKING_URL = "https://news.naver.com/ranking/section";
    private static final String NAVER_API_URL = "https://openapi.naver.com/v1/search/news.json";
    private static final String SECTION_ECONOMY = "101";

    private static final Set<String> TRUSTED_PRESS = Set.of(
            "한국경제", "매일경제", "서울경제", "머니투데이",
            "이데일리", "파이낸셜뉴스", "이투데이",
            "뉴시스", "연합뉴스", "연합뉴스TV",
            "조선비즈", "헤럴드경제", "아시아경제",
            "MBN", "SBS", "SBS Biz", "KBS",
            "조선일보", "중앙일보", "동아일보",
            "YTN", "JTBC",
            "한겨레", "경향신문", "세계일보", "국민일보"
    );

    private static final List<String> REAL_ESTATE_KEYWORDS = List.of(
            "부동산", "아파트", "전세", "월세", "매매", "분양",
            "재개발", "재건축", "토지", "상가", "오피스텔", "주택",
            "건설", "임대", "청약", "입주", "주담대", "모기지"
    );

    private static final List<String> ECONOMY_API_KEYWORDS = List.of(
            "경제", "금융", "주식", "증시", "금리", "인플레이션",
            "환율", "수출", "수입", "기업", "경영"
    );

    private static final List<String> REAL_ESTATE_API_KEYWORDS = List.of(
            "부동산", "아파트", "전세", "월세", "매매", "분양",
            "재개발", "재건축", "토지", "상가", "오피스텔", "주택", "건설"
    );

    public NewsService(CrawlerService crawlerService, LlmService llmService) {
        this.crawlerService = crawlerService;
        this.llmService = llmService;
    }

    // ── 네이버 뉴스 랭킹 크롤링 ──

    private List<NewsItem> fetchRankingNews(String sectionId) {
        String url = RANKING_URL + "/" + sectionId;
        log.info("랭킹 뉴스 크롤링 시작: {}", url);

        try {
            Document doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8")
                    .timeout(15000)
                    .get();

            List<NewsItem> newsItems = new ArrayList<>();

            Elements boxes = doc.select(".rankingnews_box");
            for (Element box : boxes) {
                String pressName = box.select(".rankingnews_name").text().trim();

                Elements articles = box.select(".rankingnews_list li");
                for (Element li : articles) {
                    Element linkEl = li.selectFirst("a.list_title");
                    if (linkEl == null) linkEl = li.selectFirst(".list_content a");
                    if (linkEl == null) linkEl = li.selectFirst("a[href*=article]");
                    if (linkEl == null) linkEl = li.selectFirst("a");
                    if (linkEl == null) continue;

                    String title = linkEl.text().trim();
                    String href = linkEl.attr("href");

                    if (title.isEmpty() || href.isEmpty()) continue;

                    if (href.startsWith("/")) {
                        href = "https://news.naver.com" + href;
                    }

                    newsItems.add(NewsItem.builder()
                            .title(title.replaceAll("<[^>]*>", ""))
                            .originallink(href)
                            .pubDate(Instant.now().toString())
                            .press(pressName.isEmpty() ? null : pressName)
                            .build());
                }
            }

            log.info("랭킹 뉴스 {}개 수집", newsItems.size());
            return newsItems;
        } catch (Exception e) {
            log.error("랭킹 뉴스 크롤링 실패", e);
            return List.of();
        }
    }

    // ── 언론사 필터링 ──

    private List<NewsItem> filterByPress(List<NewsItem> newsItems) {
        List<NewsItem> filtered = newsItems.stream()
                .filter(item -> {
                    if (item.getPress() != null) {
                        return TRUSTED_PRESS.contains(item.getPress());
                    }
                    return true;
                })
                .toList();

        log.info("언론사 필터링: {}개 → {}개", newsItems.size(), filtered.size());
        return filtered;
    }

    // ── 부동산 키워드 필터링 ──

    private List<NewsItem> filterByRealEstateKeywords(List<NewsItem> newsItems) {
        return newsItems.stream()
                .filter(item -> REAL_ESTATE_KEYWORDS.stream()
                        .anyMatch(keyword -> item.getTitle().contains(keyword)))
                .toList();
    }

    // ── 중복 제거 ──

    private double calculateTitleSimilarity(String title1, String title2) {
        Set<String> words1 = new HashSet<>(Arrays.asList(
                title1.replaceAll("[^\\w\\s가-힣]", "").split("\\s+")));
        Set<String> words2 = new HashSet<>(Arrays.asList(
                title2.replaceAll("[^\\w\\s가-힣]", "").split("\\s+")));

        Set<String> intersection = new HashSet<>(words1);
        intersection.retainAll(words2);

        Set<String> union = new HashSet<>(words1);
        union.addAll(words2);

        if (union.isEmpty()) return 0;
        return (double) intersection.size() / union.size();
    }

    private List<NewsItem> removeDuplicates(List<NewsItem> newsItems) {
        Set<String> seenUrls = new HashSet<>();
        List<NewsItem> unique = new ArrayList<>();

        for (NewsItem item : newsItems) {
            String normalizedUrl = item.getOriginallink().split("\\?")[0];
            if (seenUrls.contains(normalizedUrl)) continue;

            boolean isDuplicate = unique.stream()
                    .anyMatch(existing -> calculateTitleSimilarity(item.getTitle(), existing.getTitle()) > 0.7);

            if (!isDuplicate) {
                seenUrls.add(normalizedUrl);
                unique.add(item);
            }
        }

        return unique;
    }

    // ── 기사 본문 크롤링 + LLM 요약 ──

    private List<NewsItem> enrichWithSummary(List<NewsItem> newsItems) {
        List<CompletableFuture<NewsItem>> futures = newsItems.stream()
                .map(item -> CompletableFuture.supplyAsync(() -> {
                    String content = crawlerService.fetchArticleContent(item.getOriginallink());
                    if (content.isEmpty() && item.getDescription() != null) {
                        content = item.getDescription().replaceAll("<[^>]*>", "");
                    }

                    String formattedDate = DateUtil.formatKoreanDate(item.getPubDate());
                    String title = item.getTitle().replaceAll("<[^>]*>", "");

                    String summary = "";
                    try {
                        if (content != null && content.length() > 100) {
                            summary = llmService.summarize(title, content, formattedDate);
                        } else {
                            log.warn("요약 건너뜀: {} - 본문이 너무 짧음 ({}자)",
                                    title, content != null ? content.length() : 0);
                        }
                    } catch (Exception e) {
                        log.error("요약 실패: {}", title, e);
                        summary = "요약 생성 실패";
                    }

                    return NewsItem.builder()
                            .title(title)
                            .originallink(item.getOriginallink())
                            .pubDate(formattedDate)
                            .content("")
                            .summary(summary.isEmpty() ? "요약 없음" : summary)
                            .press(item.getPress())
                            .build();
                }))
                .toList();

        return futures.stream()
                .map(CompletableFuture::join)
                .toList();
    }

    // ── 네이버 API Fallback ──

    @SuppressWarnings("unchecked")
    private List<NewsItem> fetchNewsByKeyword(String keyword, int display) {
        if (clientId == null || clientId.isEmpty()) return List.of();

        try {
            String url = String.format("%s?query=%s&display=%d&sort=date",
                    NAVER_API_URL, keyword, Math.min(display, 100));

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Naver-Client-Id", clientId);
            headers.set("X-Naver-Client-Secret", clientSecret);

            ResponseEntity<Map> response = restTemplate.exchange(
                    url, HttpMethod.GET, new HttpEntity<>(headers), Map.class);

            Map<String, Object> body = response.getBody();
            if (body == null) return List.of();

            List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
            if (items == null) return List.of();

            return items.stream()
                    .map(item -> NewsItem.builder()
                            .title((String) item.getOrDefault("title", ""))
                            .originallink((String) item.getOrDefault("originallink", ""))
                            .pubDate((String) item.getOrDefault("pubDate", ""))
                            .description((String) item.getOrDefault("description", ""))
                            .build())
                    .toList();
        } catch (Exception e) {
            log.error("키워드 \"{}\" 검색 실패", keyword, e);
            return List.of();
        }
    }

    private List<NewsItem> fetchNewsByKeywords(List<String> keywords) {
        List<String> shuffled = new ArrayList<>(keywords);
        Collections.shuffle(shuffled);
        List<String> selected = shuffled.subList(0, Math.min(6, shuffled.size()));
        log.info("API 검색 키워드: {}", String.join(", ", selected));

        List<NewsItem> allNews = selected.parallelStream()
                .flatMap(keyword -> fetchNewsByKeyword(keyword, 15).stream())
                .toList();

        List<NewsItem> unique = removeDuplicates(new ArrayList<>(allNews));

        unique.sort((a, b) -> {
            try {
                return Instant.parse(b.getPubDate()).compareTo(Instant.parse(a.getPubDate()));
            } catch (Exception e) {
                return b.getPubDate().compareTo(a.getPubDate());
            }
        });

        return unique.subList(0, Math.min(10, unique.size()));
    }

    // ── Public API ──

    public List<NewsItem> fetchEconomyNews() {
        log.info("경제 뉴스 수집 시작 (랭킹 크롤링)");

        List<NewsItem> newsItems = new ArrayList<>(fetchRankingNews(SECTION_ECONOMY));

        if (!newsItems.isEmpty()) {
            newsItems = new ArrayList<>(filterByPress(newsItems));
        }

        newsItems = new ArrayList<>(removeDuplicates(newsItems));

        if (newsItems.isEmpty()) {
            log.warn("랭킹 크롤링 결과 없음, 네이버 API로 대체합니다.");
            newsItems = new ArrayList<>(fetchNewsByKeywords(ECONOMY_API_KEYWORDS));
        }

        newsItems = newsItems.subList(0, Math.min(10, newsItems.size()));
        return enrichWithSummary(newsItems);
    }

    public List<NewsItem> fetchRealEstateNews() {
        log.info("부동산 뉴스 수집 시작 (랭킹 크롤링)");

        List<NewsItem> newsItems = new ArrayList<>(fetchRankingNews(SECTION_ECONOMY));

        if (!newsItems.isEmpty()) {
            newsItems = new ArrayList<>(filterByPress(newsItems));
        }

        newsItems = new ArrayList<>(filterByRealEstateKeywords(newsItems));
        newsItems = new ArrayList<>(removeDuplicates(newsItems));

        if (newsItems.size() < 3) {
            log.warn("부동산 랭킹 뉴스 {}개로 부족, 네이버 API로 보충합니다.", newsItems.size());
            List<NewsItem> apiNews = fetchNewsByKeywords(REAL_ESTATE_API_KEYWORDS);
            List<NewsItem> merged = new ArrayList<>(newsItems);
            merged.addAll(apiNews);
            newsItems = new ArrayList<>(removeDuplicates(merged));
        }

        newsItems = newsItems.subList(0, Math.min(10, newsItems.size()));
        return enrichWithSummary(newsItems);
    }
}
