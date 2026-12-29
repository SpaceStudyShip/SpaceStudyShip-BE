package com.elipair.spacestudyship.study.social.service;

import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.member.constant.SocialType;
import com.elipair.spacestudyship.member.entity.Member;
import com.elipair.spacestudyship.member.repository.MemberRepository;
import com.elipair.spacestudyship.study.StudyTestApplication;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateRequest;
import com.elipair.spacestudyship.study.social.repository.FriendRequestRepository;
import com.elipair.spacestudyship.study.social.repository.FriendshipRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** 커밋된 데이터로 경쟁 상황을 확인하므로 @Transactional을 쓰지 않고 직접 정리한다. */
@SpringBootTest(classes = {StudyTestApplication.class, SocialTestConfig.class})
class FriendServiceConcurrencyTest {

    @Autowired FriendService friendService;
    @Autowired MemberRepository memberRepository;
    @Autowired FriendRequestRepository friendRequestRepository;
    @Autowired FriendshipRepository friendshipRepository;

    @AfterEach
    void cleanUp() {
        friendshipRepository.deleteAll();
        friendRequestRepository.deleteAll();
        memberRepository.deleteAll();
    }

    private Member member(String nickname) {
        return memberRepository.saveAndFlush(
                Member.signUp(UUID.randomUUID().toString(), SocialType.values()[0], nickname));
    }

    private Callable<String> outcome(CountDownLatch start, Runnable action) {
        return () -> {
            start.await();
            try {
                action.run();
                return "OK";
            } catch (CustomException e) {
                return e.getErrorCode().name();
            }
        };
    }

    private List<String> runTogether(Runnable first, Runnable second) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<String> a = pool.submit(outcome(start, first));
            Future<String> b = pool.submit(outcome(start, second));
            start.countDown();
            return Stream.of(a.get(), b.get()).sorted().toList();
        }
    }

    @RepeatedTest(10)
    @DisplayName("동시에 서로에게 요청하면 한쪽만 성공하고 PENDING은 하나만 남는다")
    void crossingRequests() throws Exception {
        Member a = member("가");
        Member b = member("나");

        List<String> outcomes = runTogether(
                () -> friendService.sendRequest(a.getId(), new FriendRequestCreateRequest("나")),
                () -> friendService.sendRequest(b.getId(), new FriendRequestCreateRequest("가")));

        assertThat(outcomes).containsExactly("OK", ErrorCode.REQUEST_ALREADY_RECEIVED.name());
        assertThat(friendRequestRepository.count()).isEqualTo(1);
    }

    @RepeatedTest(10)
    @DisplayName("같은 요청을 동시에 두 번 수락하면 한 번만 처리되고 친구 행은 두 개다")
    void doubleAccept() throws Exception {
        Member a = member("가");
        Member b = member("나");
        Long requestId = friendService
                .sendRequest(a.getId(), new FriendRequestCreateRequest("나")).requestId();

        List<String> outcomes = runTogether(
                () -> friendService.accept(b.getId(), requestId),
                () -> friendService.accept(b.getId(), requestId));

        assertThat(outcomes).containsExactly("OK", ErrorCode.REQUEST_NOT_PENDING.name());
        assertThat(friendshipRepository.count()).isEqualTo(2);
    }
}
