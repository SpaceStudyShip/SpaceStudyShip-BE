package com.elipair.spacestudyship.study.social.dto;

import com.elipair.spacestudyship.member.entity.Member;

public record FriendAcceptResponse(
        Long friendUserId,
        String friendNickname
) {
    public static FriendAcceptResponse from(Member friend) {
        return new FriendAcceptResponse(friend.getId(), friend.getNickname());
    }
}
