package com.leo.newsapi.crawler.service;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import java.net.URL;

@Service
@Slf4j
public class CrawlerService {

    public String fetchArticleContent(String url) {
        try {
            Connection.Response response = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                    .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
                    .timeout(10000)
                    .execute();

            Document doc = response.parse();

            doc.select("script, style, noscript, iframe, .ad, .advertisement, .ad-banner, " +
                    "nav, header, footer, .menu, .navigation, .sidebar, .related, .recommend, " +
                    ".summary, .ai-summary, .news_summary, .article_recommend, .article_relation, " +
                    ".article_tag, .article_share, .comment, .reply").remove();

            String domain = new URL(url).getHost();
            String content = "";

            if (domain.contains("n.news.naver.com") || domain.contains("news.naver.com")) {
                content = selectText(doc, "#dic_area, .newsct_article, #newsct_article, #articeBody");
            } else if (domain.contains("segye.com")) {
                content = selectText(doc, "#articleBodyContents, .article_body");
            } else if (domain.contains("hankyung.com")) {
                content = selectText(doc, "#articleBody, .article-body, #newsEndContents");
            } else if (domain.contains("mbn.mk.co.kr")) {
                content = selectText(doc, ".article_view, .article-body, #articleBody");
            } else if (domain.contains("mk.co.kr")) {
                doc.select(".news_summary, .ai-summary, .summary, .article_recommend, .article_relation, .article_tag").remove();
                content = selectFirstText(doc, "#article_body, .news_view_body, #newsEndContents, .article_view");
                content = splitAndTake(content, "AI가 뉴스를 읽고");
                content = splitAndTake(content, "기사 속 종목 이야기");
                content = splitAndTake(content, "이 기사가 마음에 들었다면");
            } else if (domain.contains("busan.com")) {
                content = selectText(doc, ".article_view_box, #article-view-content-div");
            } else if (domain.contains("edaily.co.kr")) {
                doc.select("nav, .menu, .navigation, header, .gnb, .lnb").remove();
                content = trySelectors(doc,
                        "#articleBody", ".article_body", ".news_view_body", "#newsEndContents",
                        ".article_view", ".article-content", "#content", ".content",
                        "[class*=article]", "[id*=article]");
                if (content.length() < 100) {
                    content = selectFirstText(doc, "main, .content, #content");
                }
            } else if (domain.contains("kookje.co.kr")) {
                content = trySelectors(doc,
                        "#articleBody", ".article_body", ".news_view_body", ".article_view",
                        "#newsEndContents", ".article-content", "[class*=article]", "[id*=article]");
            } else if (domain.contains("yna.co.kr")) {
                doc.select(".summary, .news_summary, .ai-summary, .article_summary").remove();
                content = selectFirstText(doc, "#articleBody, .article_body, .news_view_body, #article-view, .article_view");
                content = splitAndTake(content, "관련 뉴스");
                content = splitAndTake(content, "제보는 카카오톡");
            } else if (domain.contains("kbs.co.kr")) {
                content = trySelectors(doc,
                        ".article-body", "#article-body", ".article-body-contents",
                        ".news-cont", ".article_view", "[class*=article]", "[id*=article]");
            } else if (domain.contains("hbnpress.com")) {
                content = trySelectors(doc,
                        ".article-content", "#article-content", ".news-content",
                        ".article-body", "[class*=content]", "[id*=content]");
            } else if (domain.contains("geconomy.co.kr")) {
                content = trySelectors(doc,
                        ".article-body", "#article-body", ".article-content",
                        ".news-body", "[class*=article]", "[id*=article]");
            }

            if (content.length() < 100) {
                content = tryGenericSelectors(doc);
            }

            if (content.length() < 100) {
                Element fallback = doc.selectFirst("article, main, [role=article]");
                if (fallback != null) {
                    String text = fallback.text().trim();
                    if (text.length() > 100 && !text.contains("메뉴") && !text.contains("요약")) {
                        content = text;
                    }
                }
            }

            if (content.length() > 100) {
                return cleanupContent(content);
            }

            log.warn("본문 크롤링 실패: {} | 길이: {}", url, content.length());
            return "";
        } catch (Exception e) {
            log.error("본문 크롤링 에러: {}", url, e);
            return "";
        }
    }

    private String selectText(Document doc, String cssQuery) {
        Element el = doc.selectFirst(cssQuery);
        return el != null ? el.text().trim() : "";
    }

    private String selectFirstText(Document doc, String cssQuery) {
        Element el = doc.select(cssQuery).first();
        return el != null ? el.text().trim() : "";
    }

    private String trySelectors(Document doc, String... selectors) {
        for (String selector : selectors) {
            Element el = doc.selectFirst(selector);
            if (el != null) {
                String text = el.text().trim();
                if (text.length() > 100) {
                    return text;
                }
            }
        }
        return "";
    }

    private String tryGenericSelectors(Document doc) {
        String[] selectors = {
                "article#articleBodyContents", "#articleBodyContents",
                ".article_body", ".article-body", "#articleBody", ".articleBody",
                "#newsEndContents", ".news_end_body", ".article_view",
                "#article-view-content-div", "._article_body_contents",
                ".article-content", "#article-view", ".article_view_box",
                "#article_body", ".news_view_body", ".article_view_body"
        };

        for (String selector : selectors) {
            Element el = doc.selectFirst(selector);
            if (el != null) {
                String text = el.text().trim();
                if (text.length() > 100
                        && !text.contains("메뉴")
                        && !text.contains("navigation")
                        && !text.contains("요약")
                        && !text.contains("AI 요약")) {
                    return text;
                }
            }
        }
        return "";
    }

    private String splitAndTake(String content, String delimiter) {
        int idx = content.indexOf(delimiter);
        return idx > 0 ? content.substring(0, idx).trim() : content;
    }

    private String cleanupContent(String content) {
        return content
                .replaceAll("\\s+", " ")
                .replaceAll("<!--[\\s\\S]*?-->", "")
                .replaceAll("googletag\\.[\\s\\S]*?;", "")
                .replaceAll("document\\.addEventListener[\\s\\S]*?\\);", "")
                .replaceAll("Copyright[\\s\\S]*$", "")
                .replaceAll("무단[\\s\\S]*$", "")
                .replaceAll("세 줄 요약[\\s\\S]*?닫기", "")
                .replaceAll("AI 요약[\\s\\S]*?닫기", "")
                .replaceAll("요약쏙[\\s\\S]*?닫기", "")
                .replaceAll("최신뉴스[\\s\\S]*?송고", "")
                .replaceAll("관련 뉴스[\\s\\S]*$", "")
                .replaceAll("제보는[\\s\\S]*$", "")
                .replaceAll("이 기사가 마음에 들었다면[\\s\\S]*$", "")
                .replaceAll("기사 속 종목 이야기[\\s\\S]*$", "")
                .trim();
    }
}
