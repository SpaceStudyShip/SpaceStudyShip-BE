package com.elipair.spacestudyship.study.social.entity;

import com.elipair.spacestudyship.common.entity.BaseTimeEntity;
import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 친구 요청.
 *
 * 같은 상대에게 보낸 PENDING 요청은 하나만 존재할 수 있다. JPA는 부분 unique를 표현하지 못하므로
 * Flyway 마이그레이션(V0_0_46)의 uq_friend_requests_pending 인덱스가 보장한다.
 */
@Entity
@Table(name = "friend_requests",
        indexes = @Index(name = "idx_friend_requests_to_user", columnList = "to_user_id, status"))
@Getter
@Builder
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FriendRequest extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "from_user_id", nullable = false)
    private Long fromUserId;

    @Column(name = "to_user_id", nullable = false)
    private Long toUserId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FriendRequestStatus status;

    public static FriendRequest send(Long fromUserId, Long toUserId) {
        return FriendRequest.builder()
                .fromUserId(fromUserId)
                .toUserId(toUserId)
                .status(FriendRequestStatus.PENDING)
                .build();
    }

    public void accept() {
        changeFromPending(FriendRequestStatus.ACCEPTED);
    }

    public void reject() {
        changeFromPending(FriendRequestStatus.REJECTED);
    }

    public void cancel() {
        changeFromPending(FriendRequestStatus.CANCELLED);
    }

    private void changeFromPending(FriendRequestStatus next) {
        if (status != FriendRequestStatus.PENDING) {
            throw new CustomException(ErrorCode.REQUEST_NOT_PENDING);
        }
        this.status = next;
    }
}
