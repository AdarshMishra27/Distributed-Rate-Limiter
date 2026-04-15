package com.Project.DistributedRateLimiter.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
public class TestController {
    //This controller just has one api so to test the rate limiter from postman, etc.
    @GetMapping("/api/test")
    public Mono<String> test() {
        return Mono.just("Request Successful! You are within the limit.");
    }
}
