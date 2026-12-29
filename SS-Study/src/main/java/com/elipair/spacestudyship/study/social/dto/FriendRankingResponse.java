package com.elipair.spacestudyship.study.social.dto;

import com.elipair.spacestudyship.study.social.constant.RankingPeriod;

import java.util.List;

public record FriendRankingResponse(
        RankingPeriod period,
        Integer myRank,
        List<RankingEntry> rankings
) {
    public record RankingEntry(
            Integer rank,
            Long userId,
            String nickname,
            Integer studyDurationMinutes,
            Boolean isCurrentUser
    ) {}
}
