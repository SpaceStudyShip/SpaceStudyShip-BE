package com.elipair.spacestudyship.study.social.dto;

import com.elipair.spacestudyship.member.entity.Member;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.entity.FriendRequest;

import java.time.Instant;

public record FriendRequestCreateResponse(
        Long requestId,
        Long targetUserId,
        String targetNickname,
        FriendRequestStatus status,
        Instant createdAt
) {
    public static FriendRequestCreateResponse of(FriendRequest request, Member target) {
        return new FriendRequestCreateResponse(
                request.getId(), target.getId(), target.getNickname(),
                request.getStatus(), CreatedAtConverter.toInstant(request.getCreatedAt()));
    }
}
