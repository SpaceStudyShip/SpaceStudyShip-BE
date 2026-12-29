package com.elipair.spacestudyship.study.social.dto;

public record StudyTotalDto(
        Long userId,
        String nickname,
        Long studyDurationMinutes
) {}
