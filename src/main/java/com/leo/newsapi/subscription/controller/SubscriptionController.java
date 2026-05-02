package com.leo.newsapi.subscription.controller;

import com.leo.newsapi.subscription.dto.SubscribeRequest;
import com.leo.newsapi.subscription.entity.Subscription;
import com.leo.newsapi.subscription.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/subscription")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @GetMapping("/subscribers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<String>> getSubscribers() {
        return ResponseEntity.ok(subscriptionService.getActiveSubscribers());
    }

    @PostMapping("/subscribe")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Subscription> subscribe(@Valid @RequestBody SubscribeRequest request) {
        return ResponseEntity.ok(subscriptionService.subscribe(request.getEmail()));
    }

    @DeleteMapping("/unsubscribe")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> unsubscribe(@RequestParam String email) {
        subscriptionService.unsubscribe(email);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/test")
    public ResponseEntity<String> test() {
        return ResponseEntity.ok("Subscription service is running");
    }
}
