package com.elipair.spacestudyship.study.social.constant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class FriendStatusTest {

    private static final LocalDateTime NOW = LocalDateTime.parse("2026-05-27T12:00:00");

    @Test
    @DisplayName("5분 이내 활동이면 IDLE, 초과이거나 이력이 없으면 OFFLINE")
    void fromLastActiveAt() {
        assertThat(FriendStatus.fromLastActiveAt(NOW, NOW)).isEqualTo(FriendStatus.IDLE);
        assertThat(FriendStatus.fromLastActiveAt(NOW.minusMinutes(5), NOW)).isEqualTo(FriendStatus.IDLE);
        assertThat(FriendStatus.fromLastActiveAt(NOW.minusMinutes(5).minusSeconds(1), NOW))
                .isEqualTo(FriendStatus.OFFLINE);
        assertThat(FriendStatus.fromLastActiveAt(null, NOW)).isEqualTo(FriendStatus.OFFLINE);
    }
}
