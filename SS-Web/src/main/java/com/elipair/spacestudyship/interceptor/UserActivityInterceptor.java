package com.elipair.spacestudyship.interceptor;

import com.elipair.spacestudyship.auth.interceptor.LoginMember;
import com.elipair.spacestudyship.study.social.service.UserActivityService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 인증된 API 호출이 끝날 때 유저의 마지막 활동 시각을 기록한다.
 * 부가 기능이므로 기록에 실패해도 원래 응답에 영향을 주지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserActivityInterceptor implements HandlerInterceptor {

    private final UserActivityService userActivityService;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (!(request.getAttribute("loginMember") instanceof LoginMember loginMember)) {
            return;
        }
        try {
            userActivityService.recordActivity(loginMember.memberId());
        } catch (RuntimeException e) {
            log.warn("[Activity] 활동 시각 기록 실패 | memberId={}, error={}",
                    loginMember.memberId(), e.getMessage());
        }
    }
}
