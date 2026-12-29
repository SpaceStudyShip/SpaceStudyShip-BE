package com.elipair.spacestudyship.study.social.dto;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * BaseTimeEntity의 createdAt은 @CreationTimestamp가 JVM 기본 시간대로 채운다.
 * 운영 컨테이너는 Asia/Seoul이라 UTC로 간주하면 9시간 어긋나므로 기본 시간대에서 변환한다.
 */
final class CreatedAtConverter {

    private CreatedAtConverter() {
    }

    static Instant toInstant(LocalDateTime createdAt) {
        return createdAt.atZone(ZoneId.systemDefault()).toInstant().truncatedTo(ChronoUnit.SECONDS);
    }
}
