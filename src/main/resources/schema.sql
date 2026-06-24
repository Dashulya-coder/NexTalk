CREATE TABLE IF NOT EXISTS users (
    id           SERIAL PRIMARY KEY,
    nickname     VARCHAR(50)  UNIQUE NOT NULL,
    email        VARCHAR(100) UNIQUE NOT NULL,
    password_hash VARCHAR(64) NOT NULL,
    role         VARCHAR(10)  NOT NULL DEFAULT 'USER',
    status       VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- user1_id завжди менший за user2_id — гарантує унікальність пари незалежно від порядку
CREATE TABLE IF NOT EXISTS chats (
    id         SERIAL PRIMARY KEY,
    user1_id   INT NOT NULL REFERENCES users(id),
    user2_id   INT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (user1_id < user2_id),
    UNIQUE (user1_id, user2_id)
);

CREATE TABLE IF NOT EXISTS messages (
    id           SERIAL PRIMARY KEY,
    chat_id      INT   NOT NULL REFERENCES chats(id),
    sender_id    INT   NOT NULL REFERENCES users(id),
    content      BYTEA NOT NULL,
    status       VARCHAR(10) NOT NULL DEFAULT 'SENT',
    sent_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    delivered_at TIMESTAMP,
    read_at      TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_messages_chat_id  ON messages(chat_id);
CREATE INDEX IF NOT EXISTS idx_messages_sender_id ON messages(sender_id);
