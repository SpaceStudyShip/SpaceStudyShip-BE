#!/bin/bash
# 띄운 서버에 실제 HTTP로 친구 API 7개를 호출한다.
set -uo pipefail
API=http://localhost:8080; FAIL=0
q(){ psql -h localhost -U postgres -d ss -tAc "$1"; }
b64(){ openssl base64 -A | tr '+/' '-_' | tr -d '='; }
tok(){ local n=$(date +%s) h p; h=$(printf '{"alg":"HS256"}'|b64); p=$(printf '{"sub":"%s","iat":%s,"exp":%s}' "$1" "$n" "$((n+3600))"|b64)
 printf '%s.%s.%s' "$h" "$p" "$(printf '%s' "$h.$p"|openssl dgst -sha256 -mac HMAC -macopt hexkey:"$(printf %s "$ACCESS_SECRET"|base64 -d|xxd -p -c 256)" -binary|b64)"; }
call(){ # 설명 기대코드 유저 메서드 경로 [본문]
 local out code; out=$(curl -s -w '\n%{http_code}' -X "$4" -H "Authorization: Bearer $(tok "$3")" -H 'Content-Type: application/json' ${6:+-d "$6"} "$API$5"); code=${out##*$'\n'}; BODY=${out%$'\n'*}
 local r=PASS; [ "$code" = "$2" ] || { r=FAIL; FAIL=1; }
 echo "[$r] $1 | $4 $5 -> $code"; [ -n "$BODY" ] && echo "       $BODY"; return 0; }
want(){ if [ "$2" = "$3" ]; then echo "[PASS] $1 = $3"; else echo "[FAIL] $1: 기대 $2, 실제 $3"; FAIL=1; fi; }
q "INSERT INTO members(id,social_id,social_type,nickname,created_at,updated_at) VALUES (101,'a','GOOGLE','나',now(),now()),(102,'b','GOOGLE','김우주',now(),now()),(103,'c','GOOGLE','박탐험',now(),now()),(104,'d','GOOGLE','이별자리',now(),now())" >/dev/null
q "INSERT INTO user_fuel(user_id,created_at,updated_at) SELECT id,now(),now() FROM members WHERE id BETWEEN 101 AND 104" >/dev/null
echo "== 마이그레이션 =="; q "SELECT version,description,success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1"
echo "== 친구 요청 =="
call "친구가 없을 때 목록" 200 101 GET /api/friends
call "요청 보내기" 201 102 POST /api/friends/request '{"targetNickname":"나"}'; R1=$(jq .requestId <<<"$BODY")
D=$(( $(date +%s) - $(date -d "$(jq -r .createdAt <<<"$BODY")" +%s) )); [ ${D#-} -lt 60 ] && echo "[PASS] createdAt이 실제 시각과 일치 (서버 시간대 Asia/Seoul)" || { echo "[FAIL] createdAt 차이 ${D}초"; FAIL=1; }
call "같은 요청 다시" 409 102 POST /api/friends/request '{"targetNickname":"나"}'
call "상대가 이미 보낸 상태" 409 101 POST /api/friends/request '{"targetNickname":"김우주"}'
call "자기 자신" 400 101 POST /api/friends/request '{"targetNickname":"나"}'
call "없는 닉네임" 404 101 POST /api/friends/request '{"targetNickname":"없는사람"}'
call "빈 닉네임" 400 101 POST /api/friends/request '{"targetNickname":""}'
call "박탐험도 나에게 요청" 201 103 POST /api/friends/request '{"targetNickname":"나"}'; R2=$(jq .requestId <<<"$BODY")
call "내가 이별자리에게 요청" 201 101 POST /api/friends/request '{"targetNickname":"이별자리"}'; R3=$(jq .requestId <<<"$BODY")
call "받은 요청 목록(최신순)" 200 101 GET /api/friends/requests/received; want "받은 요청 순서" "박탐험,김우주" "$(jq -r '[.[].fromNickname]|join(",")' <<<"$BODY")"
echo "== 수락 / 거절 =="
call "남에게 온 요청 수락 시도" 403 101 POST /api/friends/requests/$R3/accept
call "없는 요청" 404 101 POST /api/friends/requests/99999/accept
call "숫자가 아닌 ID" 400 101 POST /api/friends/requests/abc/accept
call "김우주 수락" 200 101 POST /api/friends/requests/$R1/accept
call "두 번 수락" 400 101 POST /api/friends/requests/$R1/accept
want "친구 관계 행 수" 2 "$(q 'SELECT count(*) FROM friendships')"
call "박탐험 거절" 204 101 POST /api/friends/requests/$R2/reject
call "거절 뒤 재요청" 201 103 POST /api/friends/request '{"targetNickname":"나"}'; R4=$(jq .requestId <<<"$BODY")
call "박탐험 수락" 200 101 POST /api/friends/requests/$R4/accept
call "이별자리가 수락" 200 104 POST /api/friends/requests/$R3/accept
call "이미 친구" 409 101 POST /api/friends/request '{"targetNickname":"이별자리"}'
echo "== 목록 / 랭킹 =="
S=$(TZ=Asia/Seoul date -d 'today 00:00' +%s); T=$(date -u -d @$((S+1)) +%FT%TZ); U=$(date -u -d @$((S+3601)) +%FT%TZ)
call "오늘 30분 공부 저장(이별자리)" 201 104 POST /api/timer-sessions "{\"startedAt\":\"$T\",\"endedAt\":\"$U\",\"durationMinutes\":30}"
call "오늘 20분 공부 저장(나)" 201 101 POST /api/timer-sessions "{\"startedAt\":\"$T\",\"endedAt\":\"$U\",\"durationMinutes\":20}"
q "UPDATE user_activities SET last_active_at = last_active_at - interval '10 minutes' WHERE user_id = 104" >/dev/null
call "친구 목록" 200 101 GET /api/friends
want "이별자리(10분 전 활동)는 OFFLINE" "OFFLINE 30" "$(jq -r '.[]|select(.userId==104)|"\(.status) \(.weeklyStudyDurationMinutes)"' <<<"$BODY")"
want "박탐험(방금 활동)은 IDLE" "IDLE 0" "$(jq -r '.[]|select(.userId==103)|"\(.status) \(.weeklyStudyDurationMinutes)"' <<<"$BODY")"
want "IDLE이 OFFLINE보다 먼저" "IDLE,IDLE,OFFLINE" "$(jq -r '[.[].status]|join(",")' <<<"$BODY")"
for p in DAILY WEEKLY MONTHLY; do call "랭킹 $p" 200 101 GET "/api/friends/ranking?period=$p"; want "$p 순위" "104:30,101:20,102:0,103:0 내순위 2" "$(jq -r '([.rankings[]|"\(.userId):\(.studyDurationMinutes)"]|join(","))+" 내순위 \(.myRank)"' <<<"$BODY")"; done
call "잘못된 기간" 400 101 GET "/api/friends/ranking?period=YEARLY"
echo "== 삭제 =="
call "상대 쪽에서 삭제" 204 102 DELETE /api/friends/101
call "내 쪽에서도 사라짐" 404 101 DELETE /api/friends/102
want "남은 친구 관계 행 수" 4 "$(q 'SELECT count(*) FROM friendships')"
q "DELETE FROM members WHERE id=104" >/dev/null; want "탈퇴하면 친구 관계와 활동 기록도 삭제" "2 0" "$(q "SELECT (SELECT count(*) FROM friendships)||' '||(SELECT count(*) FROM user_activities WHERE user_id=104)")"
code=$(curl -s -o /dev/null -w '%{http_code}' $API/api/friends); want "토큰 없이 호출" 401 "$code"
exit $FAIL
