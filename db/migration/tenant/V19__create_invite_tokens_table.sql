-- V19: one-time invite-acceptance tokens — lets an INVITED user set their name/password and activate
CREATE TABLE invite_tokens (
    token       UUID PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at  TIMESTAMP NOT NULL,
    used        BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_invite_tokens_user ON invite_tokens(user_id);
