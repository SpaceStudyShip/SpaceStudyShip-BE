package com.elipair.spacestudyship.study.social.service;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

@TestConfiguration
@Import({FriendService.class, UserActivityService.class})
class SocialTestConfig {

    // 2026-05-27(수) 21:00 KST
    static final Instant NOW = Instant.parse("2026-05-27T12:00:00Z");

    @Bean
    Clock clock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }
}
