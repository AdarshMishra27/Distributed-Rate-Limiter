package com.Project.DistributedRateLimiter.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j // This gives us the 'log' variable
public class RateLimiterService {

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final RedisScript<Long> script;

    public Mono<Boolean> isAllowed(String userId, String resource, int limit) {
        long now = Instant.now().getEpochSecond();
        long currentWindow = now / 60;
        long prevWindow = currentWindow - 1;
        long secondsElapsed = now % 60;

        /*
        We use a namespaced string format to keep our data organized and avoid collisions between different users or API endpoints.

        The format used is:
        rl:{resource_path}:{identifier}:{timestamp}

        rl: A prefix (Rate Limiter) to identify these keys easily in a shared Redis instance.

        resource_path: The API endpoint being accessed (e.g., /api/test).

        identifier: The unique user attribute (e.g., adarsh_01 or an IP address).

        timestamp: The Unix timestamp divided by 60 (timestamp/60). This represents a unique 1-minute window.

        Example Key: rl:/api/test:adarsh_01:296542
         */

        String currentKey = String.format("rl:%s:%s:%d", resource, userId, currentWindow);
        String prevKey = String.format("rl:%s:%s:%d", resource, userId, prevWindow);

        return redisTemplate.execute(
                        script,
                        List.of(currentKey, prevKey),
                        List.of(String.valueOf(limit), String.valueOf(secondsElapsed), "120")
                )
                .next()
                .map(result -> {
                    boolean allowed = (result == 1L);
                    if (!allowed) {
                        log.warn("RATE LIMIT EXCEEDED | User: {} | Resource: {} | Limit: {}", userId, resource, limit);
                    } else {
                        log.debug("Rate Limit Check | User: {} | Status: ALLOWED", userId);
                    }
                    return allowed;
                })
                .timeout(Duration.ofMillis(50))
                .onErrorResume(e -> {
                    // Critical for SDE 2: Log the specific error before failing open
                    log.error("RATE LIMITER ERROR | Falling open for User: {} | Reason: {}", userId, e.getMessage());
                    return Mono.just(true);
                });
    }
}