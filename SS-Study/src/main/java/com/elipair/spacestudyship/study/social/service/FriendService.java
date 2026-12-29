package com.elipair.spacestudyship.study.social.service;

import com.elipair.spacestudyship.common.exception.CustomException;
import com.elipair.spacestudyship.common.exception.ErrorCode;
import com.elipair.spacestudyship.member.entity.Member;
import com.elipair.spacestudyship.member.repository.MemberRepository;
import com.elipair.spacestudyship.study.social.constant.FriendRequestStatus;
import com.elipair.spacestudyship.study.social.constant.FriendStatus;
import com.elipair.spacestudyship.study.social.constant.RankingPeriod;
import com.elipair.spacestudyship.study.social.dto.FriendAcceptResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse;
import com.elipair.spacestudyship.study.social.dto.FriendRankingResponse.RankingEntry;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateRequest;
import com.elipair.spacestudyship.study.social.dto.FriendRequestCreateResponse;
import com.elipair.spacestudyship.study.social.dto.FriendResponse;
import com.elipair.spacestudyship.study.social.dto.ReceivedFriendRequestResponse;
import com.elipair.spacestudyship.study.social.dto.StudyTotalDto;
import com.elipair.spacestudyship.study.social.entity.FriendRequest;
import com.elipair.spacestudyship.study.social.entity.Friendship;
import com.elipair.spacestudyship.study.social.entity.UserActivity;
import com.elipair.spacestudyship.study.social.repository.FriendRequestRepository;
import com.elipair.spacestudyship.study.social.repository.FriendshipRepository;
import com.elipair.spacestudyship.study.social.repository.UserActivityRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FriendService {

    private static final ZoneId ZONE_KST = ZoneId.of("Asia/Seoul");

    private final MemberRepository memberRepository;
    private final FriendRequestRepository friendRequestRepository;
    private final FriendshipRepository friendshipRepository;
    private final UserActivityRepository userActivityRepository;
    private final Clock clock;

    public List<FriendResponse> getFriends(Long userId) {
        List<StudyTotalDto> friends = friendshipRepository
                .findStudyTotalsOfMeAndFriends(userId, periodStartUtc(RankingPeriod.WEEKLY)).stream()
                .filter(total -> !total.userId().equals(userId))
                .toList();

        Map<Long, LocalDateTime> lastActiveAts = userActivityRepository
                .findAllById(friends.stream().map(StudyTotalDto::userId).toList()).stream()
                .collect(Collectors.toMap(UserActivity::getUserId, UserActivity::getLastActiveAt));

        LocalDateTime now = LocalDateTime.now(clock);
        // 조회 결과가 이미 공부 시간 내림차순이고 정렬은 안정적이므로 상태로만 다시 정렬한다.
        return friends.stream()
                .map(total -> FriendResponse.of(total,
                        FriendStatus.fromLastActiveAt(lastActiveAts.get(total.userId()), now)))
                .sorted(Comparator.comparing(FriendResponse::status))
                .toList();
    }

    @Transactional
    public FriendRequestCreateResponse sendRequest(Long userId, FriendRequestCreateRequest request) {
        Member target = memberRepository.findByNickname(request.targetNickname().trim())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
        Long targetId = target.getId();
        if (targetId.equals(userId)) {
            throw new CustomException(ErrorCode.SELF_REQUEST);
        }

        lockMembers(userId, targetId);

        if (friendshipRepository.existsByUserIdAndFriendUserId(userId, targetId)) {
            throw new CustomException(ErrorCode.ALREADY_FRIENDS);
        }
        friendRequestRepository.findBetween(userId, targetId, FriendRequestStatus.PENDING).stream()
                .findFirst()
                .ifPresent(pending -> {
                    throw new CustomException(pending.getFromUserId().equals(userId)
                            ? ErrorCode.REQUEST_ALREADY_SENT
                            : ErrorCode.REQUEST_ALREADY_RECEIVED);
                });

        FriendRequest saved = friendRequestRepository.saveAndFlush(FriendRequest.send(userId, targetId));
        log.info("[Friend] 요청 전송 | requestId={}, fromUserId={}, toUserId={}",
                saved.getId(), userId, targetId);
        return FriendRequestCreateResponse.of(saved, target);
    }

    public List<ReceivedFriendRequestResponse> getReceivedRequests(Long userId) {
        List<FriendRequest> requests = friendRequestRepository
                .findByToUserIdAndStatusOrderByCreatedAtDescIdDesc(userId, FriendRequestStatus.PENDING);
        Map<Long, Member> senders = memberRepository
                .findAllById(requests.stream().map(FriendRequest::getFromUserId).toList()).stream()
                .collect(Collectors.toMap(Member::getId, Function.identity()));
        return requests.stream()
                .filter(request -> senders.containsKey(request.getFromUserId()))
                .map(request -> ReceivedFriendRequestResponse.of(request, senders.get(request.getFromUserId())))
                .toList();
    }

    @Transactional
    public FriendAcceptResponse accept(Long userId, Long requestId) {
        FriendRequest request = getMyReceivedRequest(userId, requestId);
        request.accept();

        Long friendId = request.getFromUserId();
        friendshipRepository.saveAll(List.of(
                Friendship.of(friendId, userId),
                Friendship.of(userId, friendId)));
        log.info("[Friend] 요청 수락 | requestId={}, userId={}, friendUserId={}", requestId, userId, friendId);
        return FriendAcceptResponse.from(memberRepository.getByMemberId(friendId));
    }

    @Transactional
    public void reject(Long userId, Long requestId) {
        getMyReceivedRequest(userId, requestId).reject();
        log.info("[Friend] 요청 거절 | requestId={}, userId={}", requestId, userId);
    }

    @Transactional
    public void deleteFriend(Long userId, Long friendUserId) {
        if (friendshipRepository.deleteBothDirections(userId, friendUserId) == 0) {
            throw new CustomException(ErrorCode.FRIEND_NOT_FOUND);
        }
        friendRequestRepository.findBetween(userId, friendUserId, FriendRequestStatus.PENDING)
                .forEach(FriendRequest::cancel);
        log.info("[Friend] 친구 삭제 | userId={}, friendUserId={}", userId, friendUserId);
    }

    public FriendRankingResponse getRanking(Long userId, RankingPeriod period) {
        List<StudyTotalDto> totals = friendshipRepository
                .findStudyTotalsOfMeAndFriends(userId, periodStartUtc(period));

        List<RankingEntry> rankings = new ArrayList<>(totals.size());
        Integer myRank = null;
        for (StudyTotalDto total : totals) {
            int rank = rankings.size() + 1;
            boolean isCurrentUser = total.userId().equals(userId);
            if (isCurrentUser) {
                myRank = rank;
            }
            rankings.add(new RankingEntry(rank, total.userId(), total.nickname(),
                    Math.toIntExact(total.studyDurationMinutes()), isCurrentUser));
        }
        if (myRank == null) {
            throw new CustomException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return new FriendRankingResponse(period, myRank, rankings);
    }

    /**
     * 두 유저가 동시에 서로에게 요청하면 양방향 PENDING이 생길 수 있어 두 회원 행을 잠근다.
     * 데드락을 피하려고 항상 ID 오름차순으로 잠근다.
     */
    private void lockMembers(Long userId, Long targetId) {
        memberRepository.findByIdForUpdate(Math.min(userId, targetId));
        memberRepository.findByIdForUpdate(Math.max(userId, targetId));
    }

    private FriendRequest getMyReceivedRequest(Long userId, Long requestId) {
        FriendRequest request = friendRequestRepository.getByIdForUpdate(requestId);
        if (!request.getToUserId().equals(userId)) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        return request;
    }

    private LocalDateTime periodStartUtc(RankingPeriod period) {
        LocalDate startKst = period.startDate(LocalDate.now(clock.withZone(ZONE_KST)));
        return startKst.atStartOfDay(ZONE_KST)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }
}
