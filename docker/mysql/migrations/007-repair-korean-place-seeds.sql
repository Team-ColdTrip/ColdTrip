SET NAMES utf8mb4;

-- Repair Korean REVIEW_PRESET text stored through a latin1 mysql client.
-- Only known display fixtures are updated. User-created content is not touched.

INSERT INTO spot (source, source_id, city_code, title, place_type, category, address, lat, lng)
VALUES
    ('REVIEW_PRESET', 'tyo-haneda', 'TOKYO', '도쿄 하네다 국제공항 (T3)', 'AIRPORT', 'REVIEW_ONLY', '도쿄 오타구 하네다공항', 35.68, 139.76),
    ('REVIEW_PRESET', 'tyo-ginza-clinic', 'TOKYO', '긴자 메디컬 내과·클리닉', 'PICKUP', 'REVIEW_ONLY', '도쿄 주오구 긴자 4초메', 35.68, 139.76),
    ('REVIEW_PRESET', 'tyo-shinjuku-hotel', 'TOKYO', '신주쿠 프린스·비즈니스 호텔', 'HOTEL', 'REVIEW_ONLY', '도쿄 신주쿠구 가부키초', 35.68, 139.76),
    ('REVIEW_PRESET', 'tyo-shibuya-sky', 'TOKYO', '시부야 스크램블 스퀘어 · 거리 산책', 'ATTRACTION', 'REVIEW_ONLY', '도쿄 시부야구 시부야 2초메', 35.68, 139.76),
    ('REVIEW_PRESET', 'osa-kix', 'OSAKA', '간사이 국제공항 (KIX T1)', 'AIRPORT', 'REVIEW_ONLY', '오사카 이즈미사노시 간사이공항', 34.67, 135.5),
    ('REVIEW_PRESET', 'osa-namba-clinic', 'OSAKA', '난바 웰니스 클리닉 · 약국', 'PICKUP', 'REVIEW_ONLY', '오사카 주오구 난바', 34.67, 135.5),
    ('REVIEW_PRESET', 'osa-umeda-hotel', 'OSAKA', '우메다 그랜드 스테이 호텔', 'HOTEL', 'REVIEW_ONLY', '오사카 기타구 우메다', 34.67, 135.5),
    ('REVIEW_PRESET', 'osa-dotonbori', 'OSAKA', '도톤보리 강변 산책', 'ATTRACTION', 'REVIEW_ONLY', '오사카 주오구 도톤보리', 34.67, 135.5),
    ('REVIEW_PRESET', 'bkk-airport', 'BANGKOK', '수완나품 국제공항 (BKK)', 'AIRPORT', 'REVIEW_ONLY', '태국 방콕 수완나품공항', 13.74, 100.53),
    ('REVIEW_PRESET', 'bkk-bumrungrad', 'BANGKOK', '범룽랏 국제병원', 'PICKUP', 'REVIEW_ONLY', '방콕 수쿰윗 소이 3', 13.74, 100.53),
    ('REVIEW_PRESET', 'bkk-siam-hotel', 'BANGKOK', '시암 센터 스테이 호텔', 'HOTEL', 'REVIEW_ONLY', '방콕 빠툼완 라마1로', 13.74, 100.53),
    ('REVIEW_PRESET', 'bkk-chatuchak', 'BANGKOK', '짜뚜짝 야외 마켓', 'ATTRACTION', 'REVIEW_ONLY', '방콕 깜팽펫 2로', 13.74, 100.53),
    ('REVIEW_PRESET', 'par-cdg', 'PARIS', '파리 샤를드골 공항 (CDG T2E)', 'AIRPORT', 'REVIEW_ONLY', '프랑스 파리 샤를드골 공항', 48.86, 2.34),
    ('REVIEW_PRESET', 'par-opera-hotel', 'PARIS', '오페라 부티크 호텔 파리', 'HOTEL', 'REVIEW_ONLY', '파리 오스만 대로', 48.86, 2.34),
    ('REVIEW_PRESET', 'par-louvre', 'PARIS', '루브르 · 튈르리 공원 산책', 'ATTRACTION', 'REVIEW_ONLY', '파리 리볼리 거리', 48.86, 2.34),
    ('REVIEW_PRESET', 'pus-gimhae', 'BUSAN', '김해국제공항 · 부산역 KTX', 'AIRPORT', 'REVIEW_ONLY', '부산광역시 강서구 공항진입로', 35.16, 129.06),
    ('REVIEW_PRESET', 'pus-seomyeon-clinic', 'BUSAN', '서면 메디컬 내과·처방 약국', 'PICKUP', 'REVIEW_ONLY', '부산광역시 부산진구 서면로', 35.16, 129.06),
    ('REVIEW_PRESET', 'pus-haeundae-hotel', 'BUSAN', '해운대 오션 프론트 호텔', 'HOTEL', 'REVIEW_ONLY', '부산광역시 해운대구 해운대해변로', 35.16, 129.06),
    ('REVIEW_PRESET', 'pus-haeundae-beach', 'BUSAN', '해운대 · 동백섬 해안 산책로', 'ATTRACTION', 'REVIEW_ONLY', '부산광역시 해운대구 동백로', 35.16, 129.06)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    address = VALUES(address),
    place_type = VALUES(place_type),
    category = VALUES(category);
