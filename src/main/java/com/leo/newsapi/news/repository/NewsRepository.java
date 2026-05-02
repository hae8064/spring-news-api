package com.leo.newsapi.news.repository;

import com.leo.newsapi.news.entity.News;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NewsRepository extends JpaRepository<News, Long> {
}
