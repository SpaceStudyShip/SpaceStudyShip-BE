package com.elipair.spacestudyship.config;

import com.elipair.spacestudyship.auth.interceptor.AuthInterceptor;
import com.elipair.spacestudyship.auth.interceptor.LoginMemberArgumentResolver;
import com.elipair.spacestudyship.interceptor.UserActivityInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final UserActivityInterceptor userActivityInterceptor;
    private final LoginMemberArgumentResolver loginMemberArgumentResolver;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/reissue",
                        "/api/auth/logout",
                        "/actuator/health"
                );
        // AuthInterceptor가 채운 loginMember를 읽으므로 반드시 그 뒤에 등록한다
        registry.addInterceptor(userActivityInterceptor)
                .addPathPatterns("/api/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(loginMemberArgumentResolver);
    }
}
