package com.elipair.spacestudyship.controller.social;

import com.elipair.spacestudyship.auth.interceptor.AuthMember;
import com.elipair.spacestudyship.auth.interceptor.LoginMember;
import com.elipair.spacestudyship.common.exception.ErrorResponse;
import com.elipair.spacestudyship.study.social.constant.RankingPeriod;
import com.elipair.spacestudyship.study.social.dto.FriendAcceptResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateRequest;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateResponse;
import com.elipair.spacestudyship.study.social.dto.FriendResponse;
import com.elipair.spacestudyship.study.social.dto.ReceivedFriendRequestResponse;
import com.elipair.spacestudyship.study.social.service.FriendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Social", description = "친구 및 랭킹 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/friends")
public class FriendController {

    private final FriendService friendService;

    @Operation(summary = "친구 목록 조회",
            description = """
                친구의 현재 상태와 이번 주(월~일, KST) 공부 시간을 반환합니다.
                정렬: status(STUDYING → IDLE → OFFLINE) → 주간 공부 시간 내림차순

                - IDLE: 5분 이내 API 호출 이력 있음 / OFFLINE: 그 외
                - STUDYING은 앱이 타이머 시작을 서버에 알리는 기능이 생기기 전까지 반환되지 않습니다.
                """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "401", description = "인증 필요",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<FriendResponse>> getFriends(@AuthMember LoginMember loginMember) {
        return ResponseEntity.ok(friendService.getFriends(loginMember.memberId()));
    }

    @Operation(summary = "친구 요청 보내기", description = "닉네임으로 친구 요청을 보냅니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "요청 성공"),
            @ApiResponse(responseCode = "400", description = "SELF_REQUEST / INVALID_INPUT_VALUE",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "USER_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409",
                    description = "ALREADY_FRIENDS / REQUEST_ALREADY_SENT / REQUEST_ALREADY_RECEIVED",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/request")
    public ResponseEntity<FriendRequestCreateResponse> sendRequest(
            @AuthMember LoginMember loginMember,
            @Valid @RequestBody FriendRequestCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(friendService.sendRequest(loginMember.memberId(), request));
    }

    @Operation(summary = "받은 친구 요청 목록",
            description = "대기 중(PENDING)인 요청만 최신순으로 반환합니다.")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @GetMapping("/requests/received")
    public ResponseEntity<List<ReceivedFriendRequestResponse>> getReceivedRequests(
            @AuthMember LoginMember loginMember) {
        return ResponseEntity.ok(friendService.getReceivedRequests(loginMember.memberId()));
    }

    @Operation(summary = "친구 요청 수락", description = "수락하면 양방향 친구 관계가 만들어집니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수락 성공"),
            @ApiResponse(responseCode = "400", description = "REQUEST_NOT_PENDING",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN (본인에게 온 요청이 아님)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "REQUEST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/requests/{requestId}/accept")
    public ResponseEntity<FriendAcceptResponse> accept(
            @AuthMember LoginMember loginMember,
            @PathVariable Long requestId) {
        return ResponseEntity.ok(friendService.accept(loginMember.memberId(), requestId));
    }

    @Operation(summary = "친구 요청 거절", description = "거절된 상대는 다시 요청을 보낼 수 있습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "거절 성공"),
            @ApiResponse(responseCode = "400", description = "REQUEST_NOT_PENDING",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "403", description = "FORBIDDEN (본인에게 온 요청이 아님)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "REQUEST_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/requests/{requestId}/reject")
    public ResponseEntity<Void> reject(
            @AuthMember LoginMember loginMember,
            @PathVariable Long requestId) {
        friendService.reject(loginMember.memberId(), requestId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "친구 삭제", description = "양방향 친구 관계를 모두 삭제합니다. 상대에게 알리지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "404", description = "FRIEND_NOT_FOUND",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @DeleteMapping("/{friendUserId}")
    public ResponseEntity<Void> deleteFriend(
            @AuthMember LoginMember loginMember,
            @PathVariable Long friendUserId) {
        friendService.deleteFriend(loginMember.memberId(), friendUserId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "친구 랭킹 조회",
            description = """
                나와 내 친구들의 공부 시간 랭킹입니다. 공부 시간 내림차순, 동점이면 userId 오름차순.

                - DAILY: 오늘 00:00(KST)부터 / WEEKLY: 이번 주 월요일부터 / MONTHLY: 이번 달 1일부터
                """)
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "허용되지 않은 period",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/ranking")
    public ResponseEntity<FriendRankingResponse> getRanking(
            @AuthMember LoginMember loginMember,
            @RequestParam(defaultValue = "DAILY") RankingPeriod period) {
        return ResponseEntity.ok(friendService.getRanking(loginMember.memberId(), period));
    }
}
