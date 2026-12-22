SET NAMES utf8mb4;

-- Apply once to an existing develop schema whose member table predates social login.
ALTER TABLE member
    MODIFY COLUMN email VARCHAR(254) NULL,
    MODIFY COLUMN password_hash VARCHAR(255) NULL,
    ADD COLUMN provider VARCHAR(10) COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'email' AFTER nickname,
    ADD COLUMN provider_subject VARCHAR(255) COLLATE utf8mb4_0900_bin AFTER provider,
    ADD CONSTRAINT uq_member_provider_identity UNIQUE (provider, provider_subject),
    ADD CONSTRAINT chk_member_credentials CHECK (
        (provider = 'email' AND email IS NOT NULL AND password_hash IS NOT NULL AND provider_subject IS NULL)
        OR (provider IN ('google', 'kakao', 'naver') AND email IS NULL AND password_hash IS NULL
            AND provider_subject IS NOT NULL)
    );
