package com.elipair.spacestudyship.study.social.repository;

import com.elipair.spacestudyship.study.social.dto.StudyTotalDto;
import com.elipair.spacestudyship.study.social.entity.Friendship;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    boolean existsByUserIdAndFriendUserId(Long userId, Long friendUserId);

    @Modifying
    @Query("""
        DELETE FROM Friendship f
        WHERE (f.userId = :userId AND f.friendUserId = :friendUserId)
           OR (f.userId = :friendUserId AND f.friendUserId = :userId)
        """)
    int deleteBothDirections(@Param("userId") Long userId, @Param("friendUserId") Long friendUserId);

    /**
     * 나와 내 친구들의 start 이후 공부 시간 합계.
     * 공부 시간 내림차순, 동점이면 userId 오름차순.
     */
    @Query("""
        SELECT new com.elipair.spacestudyship.study.social.dto.StudyTotalDto(
            m.id, m.nickname, COALESCE(SUM(s.durationMinutes), 0L))
        FROM Member m
        LEFT JOIN TimerSession s ON s.userId = m.id AND s.startedAt >= :start
        WHERE m.id = :userId
           OR m.id IN (SELECT f.friendUserId FROM Friendship f WHERE f.userId = :userId)
        GROUP BY m.id, m.nickname
        ORDER BY COALESCE(SUM(s.durationMinutes), 0L) DESC, m.id ASC
        """)
    List<StudyTotalDto> findStudyTotalsOfMeAndFriends(@Param("userId") Long userId,
                                                      @Param("start") LocalDateTime start);
}
