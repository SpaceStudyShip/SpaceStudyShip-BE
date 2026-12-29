package com.elipair.spacestudyship.study.social.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record FriendRequestCreateRequest(
        @Schema(description = "친구로 추가할 대상의 닉네임", example = "김우주")
        @NotBlank String targetNickname
) {}
