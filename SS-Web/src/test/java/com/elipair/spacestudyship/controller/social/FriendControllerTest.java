package com.elipair.spacestudyship.controller.social;

import com.elipair.spacestudyship.auth.interceptor.LoginMember;
import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.common.exception.GlobalExceptionHandler;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.constant.FriendStatus;
import com.elipair.spacestudyship.study.social.constant.RankingPeriod;
import com.elipair.spacestudyship.study.social.dto.FriendAcceptResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateRequest;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateResponse;
import com.elipair.spacestudyship.study.social.dto.FriendResponse;
import com.elipair.spacestudyship.study.social.dto.ReceivedFriendRequestResponse;
import com.elipair.spacestudyship.study.social.service.FriendService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class FriendControllerTest {

    private static final Instant CREATED_AT = Instant.parse("2026-04-16T11:00:00Z");

    @Mock FriendService friendService;
    @InjectMocks FriendController controller;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        HandlerMethodArgumentResolver loginMemberStub = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().equals(LoginMember.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return new LoginMember(1L);
            }
        };
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(loginMemberStub)
                .build();
    }

    @Test
    @DisplayName("GET /api/friends — 200, 공부 중이 아니면 세션 필드는 null로 내려간다")
    void getFriends_200() throws Exception {
        given(friendService.getFriends(1L)).willReturn(List.of(
                new FriendResponse(12L, "최성운", FriendStatus.IDLE, null, null, 330)));

        mockMvc.perform(get("/api/friends"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(12))
                .andExpect(jsonPath("$[0].status").value("IDLE"))
                .andExpect(jsonPath("$[0].studyDurationMinutes").value(nullValue()))
                .andExpect(jsonPath("$[0].weeklyStudyDurationMinutes").value(330));
    }

    @Test
    @DisplayName("POST /api/friends/request — 201")
    void sendRequest_201() throws Exception {
        given(friendService.sendRequest(1L, new FriendRequestCreateRequest("김우주")))
                .willReturn(new FriendRequestCreateResponse(
                        1L, 42L, "김우주", FriendRequestStatus.PENDING, CREATED_AT));

        mockMvc.perform(post("/api/friends/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetNickname\":\"김우주\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestId").value(1))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("POST /api/friends/request — 닉네임이 비면 400, 중복이면 409")
    void sendRequest_errors() throws Exception {
        mockMvc.perform(post("/api/friends/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetNickname\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_VALUE"));
        verifyNoInteractions(friendService);

        given(friendService.sendRequest(1L, new FriendRequestCreateRequest("김우주")))
                .willThrow(new CustomException(ErrorCode.REQUEST_ALREADY_RECEIVED));
        mockMvc.perform(post("/api/friends/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetNickname\":\"김우주\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REQUEST_ALREADY_RECEIVED"));
    }

    @Test
    @DisplayName("GET /api/friends/requests/received — 200")
    void getReceivedRequests_200() throws Exception {
        given(friendService.getReceivedRequests(1L)).willReturn(List.of(
                new ReceivedFriendRequestResponse(2L, 15L, "이별자리", FriendRequestStatus.PENDING, CREATED_AT)));

        mockMvc.perform(get("/api/friends/requests/received"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fromNickname").value("이별자리"));
    }

    @Test
    @DisplayName("POST accept — 200, 남의 요청이면 403, 숫자가 아닌 ID면 400")
    void accept() throws Exception {
        given(friendService.accept(1L, 7L)).willReturn(new FriendAcceptResponse(10L, "박탐험"));
        given(friendService.accept(1L, 8L)).willThrow(new CustomException(ErrorCode.FORBIDDEN));

        mockMvc.perform(post("/api/friends/requests/7/accept"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.friendUserId").value(10));
        mockMvc.perform(post("/api/friends/requests/8/accept"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(post("/api/friends/requests/abc/accept"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_VALUE"));
    }

    @Test
    @DisplayName("POST reject — 204")
    void reject_204() throws Exception {
        mockMvc.perform(post("/api/friends/requests/7/reject")).andExpect(status().isNoContent());
        verify(friendService).reject(1L, 7L);
    }

    @Test
    @DisplayName("DELETE /api/friends/{id} — 204, 친구가 아니면 404")
    void deleteFriend() throws Exception {
        mockMvc.perform(delete("/api/friends/10")).andExpect(status().isNoContent());

        willThrow(new CustomException(ErrorCode.FRIEND_NOT_FOUND)).given(friendService).deleteFriend(1L, 11L);
        mockMvc.perform(delete("/api/friends/11"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FRIEND_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/friends/ranking — period 기본값 DAILY, 잘못된 값은 400")
    void getRanking() throws Exception {
        given(friendService.getRanking(1L, RankingPeriod.DAILY)).willReturn(new FriendRankingResponse(
                RankingPeriod.DAILY, 1,
                List.of(new FriendRankingResponse.RankingEntry(1, 1L, "나", 60, true))));

        mockMvc.perform(get("/api/friends/ranking"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("DAILY"))
                .andExpect(jsonPath("$.myRank").value(1))
                .andExpect(jsonPath("$.rankings[0].isCurrentUser").value(true));
        mockMvc.perform(get("/api/friends/ranking").param("period", "YEARLY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT_VALUE"));
    }
}
