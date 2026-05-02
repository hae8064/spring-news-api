package com.leo.newsapi.news.controller;

import com.leo.newsapi.common.dto.NewsItem;
import com.leo.newsapi.news.service.NewsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/news/v1")
@RequiredArgsConstructor
public class NewsController {

    private final NewsService newsService;

    @GetMapping("/economy")
    public List<NewsItem> getEconomyNews() {
        return newsService.fetchEconomyNews();
    }

    @GetMapping("/estate")
    public List<NewsItem> getEstateNews() {
        return newsService.fetchRealEstateNews();
    }
}
