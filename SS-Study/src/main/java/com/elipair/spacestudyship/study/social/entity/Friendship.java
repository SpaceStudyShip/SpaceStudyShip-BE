package com.elipair.spacestudyship.study.social.entity;

import com.elipair.spacestudyship.common.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 친구 관계. 한 쌍의 친구는 A→B, B→A 두 행으로 저장된다.
 */
@Entity
@Table(name = "friendships",
        uniqueConstraints = @UniqueConstraint(name = "uq_friendships_user_friend",
                columnNames = {"user_id", "friend_user_id"}),
        indexes = @Index(name = "idx_friendships_user_id", columnList = "user_id"))
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Friendship extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "friend_user_id", nullable = false)
    private Long friendUserId;

    public static Friendship of(Long userId, Long friendUserId) {
        return Friendship.builder()
                .userId(userId)
                .friendUserId(friendUserId)
                .build();
    }
}
