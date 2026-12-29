CREATE UNIQUE INDEX IF NOT EXISTS uq_timer_sessions_user_idem ON timer_sessions (user_id, idempotency_key) WHERE idempotency_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_friend_requests_pending ON friend_requests (from_user_id, to_user_id) WHERE status = 'PENDING';
