package com.Project.DistributedRateLimiter.filter;

import com.Project.DistributedRateLimiter.service.RateLimiterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.time.Instant;

@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitingFilter implements WebFilter {

    private final RateLimiterService rateLimiterService;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // Hardcoded for testing
        String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
        if (userId == null) userId = "anonymous";

        String path = exchange.getRequest().getPath().value();
        int limit = 10; // Set to a low value to test easily

        String finalUserId = userId;
        return rateLimiterService.isAllowed(userId, path, limit)
                .flatMap(allowed -> {
                    if (allowed) {
                        return chain.filter(exchange);
                    } else {
                        log.info("Blocking request for User: {} on Path: {} - Sending 429", finalUserId, path);
                        return handle429Response(exchange);
                    }
                });
    }

    private Mono<Void> handle429Response(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS); //429 code

        long secondsRemaining = 60 - (Instant.now().getEpochSecond() % 60);
        response.getHeaders().add("Retry-After", String.valueOf(secondsRemaining) + "sec");

        return response.setComplete();
    }
}