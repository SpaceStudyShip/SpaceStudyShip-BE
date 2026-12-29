package com.elipair.spacestudyship.study.social.service;

import com.elipair.spacestudyship.study.social.repository.UserActivityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserActivityService {

    // 모든 API 호출마다 쓰지 않도록 1분에 한 번만 갱신한다 (IDLE 판별 기준은 5분).
    private static final Duration UPDATE_INTERVAL = Duration.ofMinutes(1);

    private final UserActivityRepository userActivityRepository;
    private final Clock clock;

    @Transactional
    public void recordActivity(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        userActivityRepository.upsertLastActiveAt(userId, now, now.minus(UPDATE_INTERVAL));
    }
}
