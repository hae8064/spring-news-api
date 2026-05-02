package com.leo.newsapi.common.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NewsItem {
    private String title;
    private String originallink;
    private String pubDate;
    private String description;
    private String content;
    private String summary;
    private String press;
}
