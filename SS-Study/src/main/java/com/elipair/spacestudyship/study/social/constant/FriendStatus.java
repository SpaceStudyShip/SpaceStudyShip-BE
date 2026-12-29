package com.elipair.spacestudyship.study.social.constant;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 친구의 현재 상태. 선언 순서가 친구 목록의 정렬 순서다 (STUDYING → IDLE → OFFLINE).
 *
 * 타이머는 앱에서만 돌고 종료 후에야 세션이 서버로 전송되므로(03_timer.md),
 * 서버는 아직 "타이머 실행 중"을 알 수 없다. 앱이 타이머 시작을 서버에 알리기 전까지
 * STUDYING은 반환되지 않는다.
 */
public enum FriendStatus {
    STUDYING,
    IDLE,
    OFFLINE;

    private static final Duration IDLE_THRESHOLD = Duration.ofMinutes(5);

    public static FriendStatus fromLastActiveAt(LocalDateTime lastActiveAt, LocalDateTime now) {
        if (lastActiveAt == null || lastActiveAt.isBefore(now.minus(IDLE_THRESHOLD))) {
            return OFFLINE;
        }
        return IDLE;
    }
}
