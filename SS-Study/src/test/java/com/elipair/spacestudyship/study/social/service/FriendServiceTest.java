package com.elipair.spacestudyship.study.social.service;

import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.member.constant.SocialType;
import com.elipair.spacestudyship.member.entity.Member;
import com.elipair.spacestudyship.member.repository.MemberRepository;
import com.elipair.spacestudyship.study.StudyTestApplication;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.constant.FriendStatus;
import com.elipair.spacestudyship.study.social.constant.RankingPeriod;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse.RankingEntry;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateRequest;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateResponse;
import com.elipair.spacestudyship.study.social.dto.FriendResponse;
import com.elipair.spacestudyship.study.social.dto.ReceivedFriendRequestResponse;
import com.elipair.spacestudyship.study.social.entity.FriendRequest;
import com.elipair.spacestudyship.study.social.repository.FriendRequestRepository;
import com.elipair.spacestudyship.study.social.repository.FriendshipRepository;
import com.elipair.spacestudyship.study.social.repository.UserActivityRepository;
import com.elipair.spacestudyship.study.timer.entity.TimerSession;
import com.elipair.spacestudyship.study.timer.repository.TimerSessionRepository;
import jakarta.persistence.EntityManager;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest(classes = {StudyTestApplication.class, SocialTestConfig.class})
@Transactional
class FriendServiceTest {

    private static final LocalDateTime NOW_UTC = LocalDateTime.parse("2026-05-27T12:00:00");

    @Autowired FriendService friendService;
    @Autowired UserActivityService userActivityService;
    @Autowired MemberRepository memberRepository;
    @Autowired FriendRequestRepository friendRequestRepository;
    @Autowired FriendshipRepository friendshipRepository;
    @Autowired UserActivityRepository userActivityRepository;
    @Autowired TimerSessionRepository timerSessionRepository;
    @Autowired EntityManager em;

    Long me;
    Long kim;
    Long park;

    @BeforeEach
    void setUp() {
        me = member("나");
        kim = member("김우주");
        park = member("박탐험");
    }

    private Long member(String nickname) {
        return memberRepository.saveAndFlush(
                Member.signUp(UUID.randomUUID().toString(), SocialType.values()[0], nickname)).getId();
    }

    private Long request(Long from, String targetNickname) {
        return friendService.sendRequest(from, new FriendRequestCreateRequest(targetNickname)).requestId();
    }

    private void befriend(Long from, Long to, String toNickname) {
        friendService.accept(to, request(from, toNickname));
        em.flush();
    }

    private void study(Long userId, String startedAtUtc, int minutes) {
        LocalDateTime start = LocalDateTime.parse(startedAtUtc);
        timerSessionRepository.saveAndFlush(TimerSession.of(UUID.randomUUID().toString(), userId,
                null, null, start, start.plusMinutes(minutes), minutes, null));
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(CustomException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    @Test
    @DisplayName("요청 전송: PENDING으로 저장되고 createdAt은 실제 시각(UTC)이다")
    void sendRequest() {
        FriendRequestCreateResponse response =
                friendService.sendRequest(me, new FriendRequestCreateRequest(" 김우주 "));

        assertThat(response.targetUserId()).isEqualTo(kim);
        assertThat(response.targetNickname()).isEqualTo("김우주");
        assertThat(response.status()).isEqualTo(FriendRequestStatus.PENDING);
        assertThat(Duration.between(response.createdAt(), Instant.now()).abs())
                .isLessThan(Duration.ofMinutes(1));
    }

    @Test
    @DisplayName("요청 전송 오류: 자기 자신, 없는 유저, 중복, 상대가 먼저 보냄, 이미 친구")
    void sendRequest_errors() {
        assertError(() -> request(me, "나"), ErrorCode.SELF_REQUEST);
        assertError(() -> request(me, "없는유저"), ErrorCode.USER_NOT_FOUND);

        Long requestId = request(me, "김우주");
        assertError(() -> request(me, "김우주"), ErrorCode.REQUEST_ALREADY_SENT);
        assertError(() -> request(kim, "나"), ErrorCode.REQUEST_ALREADY_RECEIVED);

        friendService.accept(kim, requestId);
        em.flush();
        assertError(() -> request(me, "김우주"), ErrorCode.ALREADY_FRIENDS);
        assertError(() -> request(kim, "나"), ErrorCode.ALREADY_FRIENDS);
    }

    @Test
    @DisplayName("부분 unique 인덱스: 같은 방향의 PENDING 두 건은 DB가 거부한다")
    void pendingUniqueIndex() {
        request(me, "김우주");
        assertThatThrownBy(() -> friendRequestRepository.saveAndFlush(FriendRequest.send(me, kim)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("받은 요청 목록: PENDING만, 최신순")
    void getReceivedRequests() {
        Long fromKim = request(kim, "나");
        Long fromPark = request(park, "나");
        assertThat(friendService.getReceivedRequests(me))
                .extracting(ReceivedFriendRequestResponse::requestId, ReceivedFriendRequestResponse::fromNickname)
                .containsExactly(
                        tuple(fromPark, "박탐험"),
                        tuple(fromKim, "김우주"));

        friendService.reject(me, fromPark);
        em.flush();
        assertThat(friendService.getReceivedRequests(me))
                .extracting(ReceivedFriendRequestResponse::requestId).containsExactly(fromKim);
        assertThat(friendService.getReceivedRequests(kim)).isEmpty();
    }

    @Test
    @DisplayName("수락: 양방향 두 행이 생긴다")
    void accept() {
        assertThat(friendService.accept(kim, request(me, "김우주")).friendNickname()).isEqualTo("나");
        em.flush();

        assertThat(friendshipRepository.count()).isEqualTo(2);
        assertThat(friendshipRepository.existsByUserIdAndFriendUserId(me, kim)).isTrue();
        assertThat(friendshipRepository.existsByUserIdAndFriendUserId(kim, me)).isTrue();
    }

    @Test
    @DisplayName("수락/거절 오류: 없는 요청, 내게 온 요청이 아님, 이미 처리됨")
    void acceptReject_errors() {
        Long requestId = request(me, "김우주");

        assertError(() -> friendService.accept(kim, 999_999L), ErrorCode.REQUEST_NOT_FOUND);
        assertError(() -> friendService.reject(kim, 999_999L), ErrorCode.REQUEST_NOT_FOUND);
        assertError(() -> friendService.accept(me, requestId), ErrorCode.FORBIDDEN);
        assertError(() -> friendService.reject(park, requestId), ErrorCode.FORBIDDEN);

        friendService.reject(kim, requestId);
        assertError(() -> friendService.accept(kim, requestId), ErrorCode.REQUEST_NOT_PENDING);
        assertError(() -> friendService.reject(kim, requestId), ErrorCode.REQUEST_NOT_PENDING);
        assertThat(friendshipRepository.count()).isZero();
    }

    @Test
    @DisplayName("거절된 요청은 다시 보낼 수 있다")
    void resendAfterReject() {
        Long first = request(me, "김우주");
        friendService.reject(kim, first);
        em.flush();

        assertThat(request(me, "김우주")).isNotEqualTo(first);
    }

    @Test
    @DisplayName("삭제: 상대 쪽에서 지워도 두 행이 모두 사라지고, 다시 요청할 수 있다")
    void deleteFriend() {
        befriend(me, kim, "김우주");

        friendService.deleteFriend(kim, me);

        assertThat(friendshipRepository.count()).isZero();
        assertThat(friendService.getFriends(me)).isEmpty();
        assertError(() -> friendService.deleteFriend(me, kim), ErrorCode.FRIEND_NOT_FOUND);
        assertThat(request(me, "김우주")).isNotNull();
    }

    @Test
    @DisplayName("삭제: 둘 사이에 남아 있던 PENDING 요청은 CANCELLED가 된다")
    void deleteFriend_cancelsPending() {
        befriend(me, kim, "김우주");
        FriendRequest leftover = friendRequestRepository.saveAndFlush(FriendRequest.send(kim, me));

        friendService.deleteFriend(me, kim);
        em.flush();

        assertThat(friendRequestRepository.findById(leftover.getId()).orElseThrow().getStatus())
                .isEqualTo(FriendRequestStatus.CANCELLED);
    }

    @Test
    @DisplayName("친구 목록: 상태(IDLE → OFFLINE) 다음 주간 공부 시간 내림차순")
    void getFriends() {
        Long lee = member("이별자리");
        befriend(me, kim, "김우주");
        befriend(me, park, "박탐험");
        befriend(lee, me, "나");
        study(kim, "2026-05-26T01:00:00", 100);   // OFFLINE, 100분
        study(lee, "2026-05-26T01:00:00", 300);   // OFFLINE, 300분
        study(park, "2026-05-26T01:00:00", 10);   // IDLE, 10분
        study(kim, "2026-05-24T14:59:00", 500);   // 일요일 23:59 KST → 지난주
        userActivityRepository.upsertLastActiveAt(park, NOW_UTC.minusMinutes(3), NOW_UTC.minusMinutes(4));
        userActivityRepository.upsertLastActiveAt(kim, NOW_UTC.minusMinutes(30), NOW_UTC.minusMinutes(31));

        assertThat(friendService.getFriends(me))
                .extracting(FriendResponse::nickname, FriendResponse::status,
                        FriendResponse::weeklyStudyDurationMinutes)
                .containsExactly(
                        tuple("박탐험", FriendStatus.IDLE, 10),
                        tuple("이별자리", FriendStatus.OFFLINE, 300),
                        tuple("김우주", FriendStatus.OFFLINE, 100));
    }

    @Test
    @DisplayName("랭킹: KST 기간 경계, 동점은 userId 순, 친구가 아닌 유저 제외")
    void getRanking() {
        Long stranger = member("모르는사람");
        befriend(me, kim, "김우주");
        befriend(park, me, "나");
        study(stranger, "2026-05-27T01:00:00", 999);
        study(me,   "2026-05-26T15:00:00", 60);   // 수요일 00:00 KST → 오늘
        study(kim,  "2026-05-26T14:59:00", 200);  // 화요일 23:59 KST → 어제
        study(park, "2026-05-27T03:00:00", 60);   // 오늘, 나와 동점
        study(kim,  "2026-05-10T03:00:00", 70);   // 이번 달
        study(park, "2026-04-30T14:59:00", 900);  // 4월 30일 23:59 KST → 지난달

        FriendRankingResponse daily = friendService.getRanking(me, RankingPeriod.DAILY);
        assertThat(daily.rankings())
                .extracting(RankingEntry::rank, RankingEntry::userId,
                        RankingEntry::studyDurationMinutes, RankingEntry::isCurrentUser)
                .containsExactly(
                        tuple(1, me, 60, true),
                        tuple(2, park, 60, false),
                        tuple(3, kim, 0, false));
        assertThat(daily.myRank()).isEqualTo(1);

        FriendRankingResponse weekly = friendService.getRanking(me, RankingPeriod.WEEKLY);
        assertThat(weekly.rankings()).extracting(RankingEntry::studyDurationMinutes)
                .containsExactly(200, 60, 60);
        assertThat(weekly.myRank()).isEqualTo(2);

        FriendRankingResponse monthly = friendService.getRanking(me, RankingPeriod.MONTHLY);
        assertThat(monthly.rankings()).extracting(RankingEntry::studyDurationMinutes)
                .containsExactly(270, 60, 60);
    }

    @Test
    @DisplayName("랭킹: 친구가 없으면 나만 1위")
    void getRanking_alone() {
        FriendRankingResponse response = friendService.getRanking(me, RankingPeriod.DAILY);
        assertThat(response.myRank()).isEqualTo(1);
        assertThat(response.rankings()).hasSize(1);
    }

    @Test
    @DisplayName("활동 기록: 1분 안에는 다시 쓰지 않고, 탈퇴한 유저는 기록하지 않는다")
    void recordActivity() {
        userActivityService.recordActivity(me);
        assertThat(userActivityRepository.findById(me).orElseThrow().getLastActiveAt()).isEqualTo(NOW_UTC);

        assertThat(userActivityRepository.upsertLastActiveAt(
                me, NOW_UTC.plusSeconds(59), NOW_UTC.minusSeconds(1))).isZero();
        assertThat(userActivityRepository.upsertLastActiveAt(
                me, NOW_UTC.plusSeconds(61), NOW_UTC.plusSeconds(1))).isEqualTo(1);

        userActivityService.recordActivity(999_999L);
        assertThat(userActivityRepository.existsById(999_999L)).isFalse();
    }
}
