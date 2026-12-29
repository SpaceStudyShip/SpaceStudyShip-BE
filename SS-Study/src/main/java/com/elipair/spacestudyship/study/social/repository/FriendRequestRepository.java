package com.elipair.spacestudyship.study.social.repository;

import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.entity.FriendRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FriendRequestRepository extends JpaRepository<FriendRequest, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM FriendRequest r WHERE r.id = :id")
    Optional<FriendRequest> findByIdForUpdate(@Param("id") Long id);

    default FriendRequest getByIdForUpdate(Long id) {
        return findByIdForUpdate(id)
                .orElseThrow(() -> new CustomException(ErrorCode.REQUEST_NOT_FOUND));
    }

    // 두 유저 사이의 요청을 방향에 관계없이 조회
    @Query("""
        SELECT r FROM FriendRequest r
        WHERE r.status = :status
          AND ((r.fromUserId = :userId AND r.toUserId = :otherUserId)
            OR (r.fromUserId = :otherUserId AND r.toUserId = :userId))
        """)
    List<FriendRequest> findBetween(@Param("userId") Long userId,
                                    @Param("otherUserId") Long otherUserId,
                                    @Param("status") FriendRequestStatus status);

    List<FriendRequest> findByToUserIdAndStatusOrderByCreatedAtDescIdDesc(
            Long toUserId, FriendRequestStatus status);
}
