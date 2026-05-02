package com.leo.newsapi.subscription.service;

import com.leo.newsapi.common.exception.NotFoundException;
import com.leo.newsapi.subscription.entity.Subscription;
import com.leo.newsapi.subscription.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;

    public Subscription subscribe(String email) {
        Optional<Subscription> existing = subscriptionRepository.findByEmail(email);
        if (existing.isPresent()) {
            Subscription sub = existing.get();
            sub.setIsActive(true);
            return subscriptionRepository.save(sub);
        }

        Subscription subscription = Subscription.builder()
                .email(email)
                .isActive(true)
                .build();
        return subscriptionRepository.save(subscription);
    }

    public void unsubscribe(String email) {
        Subscription subscription = subscriptionRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("구독 정보를 찾을 수 없습니다."));
        subscription.setIsActive(false);
        subscriptionRepository.save(subscription);
    }

    public List<String> getActiveSubscribers() {
        return subscriptionRepository.findByIsActiveTrue()
                .stream()
                .map(Subscription::getEmail)
                .toList();
    }
}
