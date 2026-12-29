package com.elipair.spacestudyship.study.social.dto;

import com.elipair.spacestudyship.study.social.constant.FriendStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "친구 한 명의 상태")
public record FriendResponse(
        @Schema(description = "친구의 유저 ID", example = "10") Long userId,
        @Schema(description = "닉네임", example = "김우주") String nickname,
        @Schema(description = "현재 상태") FriendStatus status,
        @Schema(description = "현재 공부 세션 경과 시간 (분). STUDYING일 때만 값 있음", nullable = true)
        Integer studyDurationMinutes,
        @Schema(description = "현재 공부 과목. STUDYING일 때만 값 있음", nullable = true)
        String currentSubject,
        @Schema(description = "이번 주(월~일) 총 공부 시간 (분)", example = "330")
        Integer weeklyStudyDurationMinutes
) {
    public static FriendResponse of(StudyTotalDto weekly, FriendStatus status) {
        return new FriendResponse(weekly.userId(), weekly.nickname(), status,
                null, null, Math.toIntExact(weekly.studyDurationMinutes()));
    }
}
