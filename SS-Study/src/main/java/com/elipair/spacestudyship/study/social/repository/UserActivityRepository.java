package com.elipair.spacestudyship.study.social.repository;

import com.elipair.spacestudyship.study.social.entity.UserActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface UserActivityRepository extends JpaRepository<UserActivity, Long> {

    /**
     * 마지막 활동 시각을 기록한다. 이미 threshold 이후에 기록했으면 쓰지 않는다.
     * 탈퇴한 유저의 토큰으로 호출된 경우를 위해 members에 있는 유저만 기록한다.
     */
    @Modifying
    @Query(value = """
        INSERT INTO user_activities (user_id, last_active_at)
        SELECT m.id, CAST(:now AS timestamp) FROM members m WHERE m.id = :userId
        ON CONFLICT (user_id) DO UPDATE SET last_active_at = EXCLUDED.last_active_at
        WHERE user_activities.last_active_at < CAST(:threshold AS timestamp)
        """, nativeQuery = true)
    int upsertLastActiveAt(@Param("userId") Long userId,
                           @Param("now") LocalDateTime now,
                           @Param("threshold") LocalDateTime threshold);
}
