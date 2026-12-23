SET NAMES utf8mb4;

-- Run in the target schema. Docker Compose selects MYSQL_DATABASE for this script.
CREATE TABLE IF NOT EXISTS member (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NULL,
    password_hash VARCHAR(255) NULL,
    nickname VARCHAR(50) NOT NULL,
    provider VARCHAR(10) COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'email',
    provider_subject VARCHAR(255) COLLATE utf8mb4_0900_bin,
    role VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    default_gear_code VARCHAR(32),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    auth_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_member_email UNIQUE (email),
    CONSTRAINT uq_member_provider_identity UNIQUE (provider, provider_subject),
    CONSTRAINT chk_member_credentials CHECK (
        (provider = 'email' AND email IS NOT NULL AND password_hash IS NOT NULL AND provider_subject IS NULL)
        OR (provider IN ('google', 'kakao', 'naver') AND email IS NULL AND password_hash IS NULL
            AND provider_subject IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS spot (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    city_code VARCHAR(16) NOT NULL,
    title VARCHAR(180) NOT NULL,
    content_type SMALLINT UNSIGNED,
    place_type VARCHAR(24) NOT NULL,
    category VARCHAR(16) NOT NULL,
    lat DECIMAL(9, 6) NOT NULL,
    lng DECIMAL(9, 6) NOT NULL,
    address VARCHAR(255),
    image_url VARCHAR(2048),
    source VARCHAR(24) NOT NULL,
    source_id VARCHAR(80) NOT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_spot_source UNIQUE (source, source_id),
    INDEX idx_spot_city_type (city_code, content_type),
    INDEX idx_spot_city_category (city_code, category)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS trip_plan (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(120) NOT NULL,
    city_code VARCHAR(16) NOT NULL,
    mode VARCHAR(20) NOT NULL,
    starts_at DATETIME(6),
    ends_at DATETIME(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_trip_plan_mode CHECK (mode IN ('BRING_RETURN', 'PICKUP_RETURN')),
    CONSTRAINT fk_trip_plan_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS trip_stop (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    trip_plan_id BIGINT UNSIGNED NOT NULL,
    spot_id BIGINT UNSIGNED NOT NULL,
    order_no SMALLINT UNSIGNED NOT NULL,
    stay_minutes INT UNSIGNED NOT NULL,
    CONSTRAINT uq_trip_stop_order UNIQUE (trip_plan_id, order_no),
    CONSTRAINT chk_trip_stop_order CHECK (order_no > 0),
    CONSTRAINT fk_trip_stop_plan FOREIGN KEY (trip_plan_id) REFERENCES trip_plan (id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_stop_spot FOREIGN KEY (spot_id) REFERENCES spot (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS saved_trip (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    trip_plan_id BIGINT UNSIGNED,
    member_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(120) NOT NULL,
    input_snapshot JSON NOT NULL,
    result_snapshot JSON NOT NULL,
    version INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_saved_trip_member_created (member_id, created_at),
    CONSTRAINT fk_saved_trip_plan FOREIGN KEY (trip_plan_id) REFERENCES trip_plan (id) ON DELETE SET NULL,
    CONSTRAINT fk_saved_trip_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS hotplace (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT UNSIGNED NOT NULL,
    city_code VARCHAR(16) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    category VARCHAR(24) NOT NULL DEFAULT 'ATTRACTION',
    lat DECIMAL(9, 6) NOT NULL,
    lng DECIMAL(9, 6) NOT NULL,
    image_url VARCHAR(2048),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_hotplace_city_created (city_code, created_at),
    INDEX idx_hotplace_city_category (city_code, category),
    CONSTRAINT fk_hotplace_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS place_review (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    spot_id BIGINT UNSIGNED NOT NULL,
    member_id BIGINT UNSIGNED NOT NULL,
    rating TINYINT UNSIGNED NULL,
    content TEXT NOT NULL,
    tags VARCHAR(255) NULL,
    warning_flag TINYINT(1) NOT NULL DEFAULT 0,
    classification_source VARCHAR(16) NOT NULL DEFAULT 'RULE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_place_review_rating CHECK (rating BETWEEN 1 AND 5),
    INDEX idx_place_review_spot_created (spot_id, created_at),
    CONSTRAINT fk_place_review_spot FOREIGN KEY (spot_id) REFERENCES spot (id) ON DELETE CASCADE,
    CONSTRAINT fk_place_review_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS notice (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT UNSIGNED,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notice_author FOREIGN KEY (author_id) REFERENCES member (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS post (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_post_author FOREIGN KEY (author_id) REFERENCES member (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS travel_news (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    city_code VARCHAR(16),
    title VARCHAR(255) NOT NULL,
    title_ko VARCHAR(255) NULL,
    summary_ko TEXT NULL,
    url VARCHAR(700) COLLATE utf8mb4_bin NOT NULL,
    source VARCHAR(120) NOT NULL,
    published_at DATETIME(6),
    collected_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_travel_news_url UNIQUE (url)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Seed coordinates are approximate. Pickup points are fixtures and carry no availability claim.
INSERT INTO spot (source, source_id, city_code, title, content_type, place_type, category, lat, lng)
VALUES
    ('SEED', 'busan-gimhae', 'BUSAN', '김해국제공항', NULL, 'AIRPORT', 'INDOOR', 35.171000, 128.946000),
    ('SEED', 'busan-seomyeon-pickup', 'BUSAN', '서면 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 35.157800, 129.059600),
    ('SEED', 'busan-haeundae', 'BUSAN', '해운대해수욕장', 12, 'ATTRACTION', 'OUTDOOR', 35.158700, 129.160400),
    ('SEED', 'busan-museum', 'BUSAN', '부산시립미술관', 14, 'CULTURE', 'INDOOR', 35.166600, 129.137200),
    ('SEED', 'busan-market', 'BUSAN', '부평깡통시장', 38, 'SHOPPING', 'OUTDOOR', 35.101900, 129.026900),
    ('SEED', 'fukuoka-airport', 'FUKUOKA', '후쿠오카 공항', NULL, 'AIRPORT', 'INDOOR', 33.585900, 130.450700),
    ('SEED', 'fukuoka-hakata-pickup', 'FUKUOKA', '하카타 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 33.590300, 130.420600),
    ('SEED', 'fukuoka-ohori', 'FUKUOKA', '오호리 공원', 12, 'ATTRACTION', 'OUTDOOR', 33.585900, 130.376300),
    ('SEED', 'fukuoka-canal-city', 'FUKUOKA', '캐널시티 하카타', 38, 'SHOPPING', 'INDOOR', 33.589700, 130.410900),
    ('SEED', 'fukuoka-teamlab-forest', 'FUKUOKA', 'teamLab Forest Fukuoka', 14, 'CULTURE', 'INDOOR', 33.595475, 130.363707),
    ('SEED', 'tokyo-haneda', 'TOKYO', '도쿄 하네다 공항', NULL, 'AIRPORT', 'INDOOR', 35.549400, 139.779800),
    ('SEED', 'tokyo-ginza-pickup', 'TOKYO', '긴자 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 35.671800, 139.765000),
    ('SEED', 'tokyo-shibuya', 'TOKYO', '시부야 스크램블 교차로', 12, 'ATTRACTION', 'OUTDOOR', 35.659500, 139.700600),
    ('SEED', 'tokyo-museum', 'TOKYO', '도쿄 국립박물관', 14, 'CULTURE', 'INDOOR', 35.718800, 139.776500),
    ('SEED', 'osaka-kansai', 'OSAKA', '간사이 국제공항', NULL, 'AIRPORT', 'INDOOR', 34.434700, 135.244100),
    ('SEED', 'osaka-namba-pickup', 'OSAKA', '난바 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 34.665400, 135.501000),
    ('SEED', 'osaka-dotonbori', 'OSAKA', '도톤보리 강변', 12, 'ATTRACTION', 'OUTDOOR', 34.669000, 135.501900),
    ('SEED', 'osaka-history-museum', 'OSAKA', '오사카 역사박물관', 14, 'CULTURE', 'INDOOR', 34.682700, 135.520400),
    ('SEED', 'bangkok-suvarnabhumi', 'BANGKOK', '수완나품 공항', NULL, 'AIRPORT', 'INDOOR', 13.690000, 100.750100),
    ('SEED', 'bangkok-siam-pickup', 'BANGKOK', '시암 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 13.745500, 100.534000),
    ('SEED', 'bangkok-chatuchak', 'BANGKOK', '짜뚜짝 주말시장', 38, 'SHOPPING', 'OUTDOOR', 13.799800, 100.550700),
    ('SEED', 'bangkok-paragon', 'BANGKOK', '시암 파라곤', 38, 'SHOPPING', 'INDOOR', 13.746300, 100.534700),
    ('SEED', 'paris-cdg', 'PARIS', '샤를드골 공항', NULL, 'AIRPORT', 'INDOOR', 49.009700, 2.547900),
    ('SEED', 'paris-opera-pickup', 'PARIS', '오페라 샘플 수령지', NULL, 'PICKUP', 'INDOOR', 48.871900, 2.331600),
    ('SEED', 'paris-tuileries', 'PARIS', '튈르리 정원', 12, 'ATTRACTION', 'OUTDOOR', 48.863600, 2.327000),
    ('SEED', 'paris-louvre', 'PARIS', '루브르 박물관', 14, 'CULTURE', 'INDOOR', 48.860600, 2.337600)
ON DUPLICATE KEY UPDATE source_id = spot.source_id;

-- W07 display fixtures. Coordinates are city-level approximations, not route inputs.
INSERT INTO spot (source, source_id, city_code, title, place_type, category, address, lat, lng)
VALUES
    ('REVIEW_PRESET', 'tyo-haneda', 'TOKYO', '도쿄 하네다 국제공항 (T3)', 'AIRPORT', 'REVIEW_ONLY', '도쿄 오타구 하네다공항', 35.549400, 139.779800),
    ('REVIEW_PRESET', 'tyo-ginza-clinic', 'TOKYO', '긴자 메디컬 내과·클리닉', 'PICKUP', 'REVIEW_ONLY', '도쿄 주오구 긴자 4초메', 35.671800, 139.765000),
    ('REVIEW_PRESET', 'tyo-shinjuku-hotel', 'TOKYO', '신주쿠 프린스·비즈니스 호텔', 'HOTEL', 'REVIEW_ONLY', '도쿄 신주쿠구 가부키초', 35.695400, 139.701100),
    ('REVIEW_PRESET', 'tyo-shibuya-sky', 'TOKYO', '시부야 스크램블 스퀘어 · 거리 산책', 'ATTRACTION', 'REVIEW_ONLY', '도쿄 시부야구 시부야 2초메', 35.659500, 139.700600),
    ('REVIEW_PRESET', 'osa-kix', 'OSAKA', '간사이 국제공항 (KIX T1)', 'AIRPORT', 'REVIEW_ONLY', '오사카 이즈미사노시 간사이공항', 34.434700, 135.244100),
    ('REVIEW_PRESET', 'osa-namba-clinic', 'OSAKA', '난바 웰니스 클리닉 · 약국', 'PICKUP', 'REVIEW_ONLY', '오사카 주오구 난바', 34.665400, 135.501000),
    ('REVIEW_PRESET', 'osa-umeda-hotel', 'OSAKA', '우메다 그랜드 스테이 호텔', 'HOTEL', 'REVIEW_ONLY', '오사카 기타구 우메다', 34.702500, 135.495900),
    ('REVIEW_PRESET', 'osa-dotonbori', 'OSAKA', '도톤보리 강변 산책', 'ATTRACTION', 'REVIEW_ONLY', '오사카 주오구 도톤보리', 34.669000, 135.501900),
    ('REVIEW_PRESET', 'bkk-airport', 'BANGKOK', '수완나품 국제공항 (BKK)', 'AIRPORT', 'REVIEW_ONLY', '태국 방콕 수완나품공항', 13.690000, 100.750100),
    ('REVIEW_PRESET', 'bkk-bumrungrad', 'BANGKOK', '범룽랏 국제병원', 'PICKUP', 'REVIEW_ONLY', '방콕 수쿰윗 소이 3', 13.746000, 100.552900),
    ('REVIEW_PRESET', 'bkk-siam-hotel', 'BANGKOK', '시암 센터 스테이 호텔', 'HOTEL', 'REVIEW_ONLY', '방콕 빠툼완 라마1로', 13.746300, 100.534700),
    ('REVIEW_PRESET', 'bkk-chatuchak', 'BANGKOK', '짜뚜짝 야외 마켓', 'ATTRACTION', 'REVIEW_ONLY', '방콕 깜팽펫 2로', 13.799800, 100.550700),
    ('REVIEW_PRESET', 'par-cdg', 'PARIS', '파리 샤를드골 공항 (CDG T2E)', 'AIRPORT', 'REVIEW_ONLY', '프랑스 파리 샤를드골 공항', 49.009700, 2.547900),
    ('REVIEW_PRESET', 'par-opera-hotel', 'PARIS', '오페라 부티크 호텔 파리', 'HOTEL', 'REVIEW_ONLY', '파리 오스만 대로', 48.871900, 2.331600),
    ('REVIEW_PRESET', 'par-louvre', 'PARIS', '루브르 · 튈르리 공원 산책', 'ATTRACTION', 'REVIEW_ONLY', '파리 리볼리 거리', 48.860600, 2.337600),
    ('REVIEW_PRESET', 'pus-gimhae', 'BUSAN', '김해국제공항 · 부산역 KTX', 'AIRPORT', 'REVIEW_ONLY', '부산광역시 강서구 공항진입로', 35.171000, 128.946000),
    ('REVIEW_PRESET', 'pus-seomyeon-clinic', 'BUSAN', '서면 메디컬 내과·처방 약국', 'PICKUP', 'REVIEW_ONLY', '부산광역시 부산진구 서면로', 35.157800, 129.059600),
    ('REVIEW_PRESET', 'pus-haeundae-hotel', 'BUSAN', '해운대 오션 프론트 호텔', 'HOTEL', 'REVIEW_ONLY', '부산광역시 해운대구 해운대해변로', 35.158700, 129.160400),
    ('REVIEW_PRESET', 'pus-haeundae-beach', 'BUSAN', '해운대 · 동백섬 해안 산책로', 'ATTRACTION', 'REVIEW_ONLY', '부산광역시 해운대구 동백로', 35.156300, 129.152000)
ON DUPLICATE KEY UPDATE category = VALUES(category);

CREATE TABLE IF NOT EXISTS place_review_summary (
    spot_id BIGINT UNSIGNED PRIMARY KEY,
    revision CHAR(64) NOT NULL,
    summary VARCHAR(300) NOT NULL,
    FOREIGN KEY (spot_id) REFERENCES spot(id) ON DELETE CASCADE
);
