package com.elipair.spacestudyship.study.social.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 유저의 마지막 API 호출 시각 (UTC). 친구 목록의 IDLE / OFFLINE 판별에 쓴다.
 */
@Entity
@Table(name = "user_activities")
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserActivity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "last_active_at", nullable = false)
    private LocalDateTime lastActiveAt;
}
