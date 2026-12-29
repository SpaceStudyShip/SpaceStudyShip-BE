package com.elipair.spacestudyship.study.social.dto;

import com.elipair.spacestudyship.member.entity.Member;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.entity.FriendRequest;

import java.time.Instant;

public record ReceivedFriendRequestResponse(
        Long requestId,
        Long fromUserId,
        String fromNickname,
        FriendRequestStatus status,
        Instant createdAt
) {
    public static ReceivedFriendRequestResponse of(FriendRequest request, Member from) {
        return new ReceivedFriendRequestResponse(
                request.getId(), from.getId(), from.getNickname(),
                request.getStatus(), CreatedAtConverter.toInstant(request.getCreatedAt()));
    }
}
