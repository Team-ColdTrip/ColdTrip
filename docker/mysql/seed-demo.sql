-- 시연용 가상 공지사항 게시물 및 도시별 장소 리뷰 시드 (idempotent)
-- 실행 예: mysql --default-character-set=utf8mb4 -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" "$MYSQL_DATABASE" < docker/mysql/seed-demo.sql
SET NAMES utf8mb4;

-- 1. 가상 후기 작성용 데모 회원 (로그인용이 아닌 표시 전용)
INSERT INTO member (email, password_hash, nickname, role)
VALUES
    ('demo-admin@coldtrip.kr', '{noop}disabled-demo-account', 'ColdTrip 운영팀', 'ADMIN'),
    ('demo-minji@coldtrip.kr', '{noop}disabled-demo-account', '여행자민지', 'MEMBER'),
    ('demo-osaka@coldtrip.kr', '{noop}disabled-demo-account', '오사카러버', 'MEMBER'),
    ('demo-busan@coldtrip.kr', '{noop}disabled-demo-account', '부산트래블', 'MEMBER')
ON DUPLICATE KEY UPDATE nickname = VALUES(nickname);

SET @admin = (SELECT id FROM member WHERE email = 'demo-admin@coldtrip.kr' LIMIT 1);
SET @m1 = (SELECT id FROM member WHERE email = 'demo-minji@coldtrip.kr' LIMIT 1);
SET @m2 = (SELECT id FROM member WHERE email = 'demo-osaka@coldtrip.kr' LIMIT 1);
SET @m3 = (SELECT id FROM member WHERE email = 'demo-busan@coldtrip.kr' LIMIT 1);

-- 2. 시연용 공지사항 게시물 5건
INSERT INTO notice (author_id, title, content)
SELECT @admin, t.title, t.content
FROM (
    SELECT '[안내] ColdTrip 여행 안전 체크 서비스 이용 가이드' AS title,
           '여행 도시와 출발 시각, 약 종류·개봉 여부·보냉 장비를 입력하면 이동 구간별 예상 약 온도와 주의 시점을 한눈에 확인할 수 있어요.\n\nAI 대화로 한 문장에 조건을 입력하거나, 직접 장소를 검색해 동선을 세세하게 조정할 수 있습니다.' AS content
    UNION ALL
    SELECT '[규정] 냉장 주사제 기내 휴대 반입 시 준비할 서류 안내',
           '냉장 주사제는 화물칸 동결 위험을 피하기 위해 반드시 기내 수하물로 휴대하는 것이 안전합니다.\n\n보안검색대 통과 시 영문 처방전 또는 의사 소견서와 원래 약 포장지를 함께 지참하면 안내가 훨씬 원활합니다. 출발 전 이용 항공사의 세부 규정도 함께 확인해 주세요.'
    UNION ALL
    SELECT '[주의] 아이스팩 과냉각(0℃ 이하) 동결 사고 예방 팁',
           '냉동실에서 바로 꺼낸 일반 아이스팩이 주사제와 직접 닿으면 약이 0℃ 이하로 얼어 변질될 수 있어요.\n\n수건이나 파우치 칸막이로 냉매와 약을 분리하고, 장거리 이동 시에는 온도 유지 시간이 안정적인 의료용 보냉백 사용을 권장합니다.'
    UNION ALL
    SELECT '[해외] 일본·태국·유럽 여행 시 현지 약국·병원 이용 참고',
           '해외 체류 중 약 보관이나 추가 처방이 필요한 경우, 방문 전에 외국인 초진 가능 여부와 영문 소견서 필요 여부를 꼭 확인하세요.\n\n현장 후기 탭에서 각 도시 주요 병원·숙소 냉장고·공항 검색대의 실제 이용 후기를 모아 볼 수 있습니다.'
    UNION ALL
    SELECT '[업데이트] AI 후기 요약 자동 생성 및 도시별 장소 630곳 추가 안내',
           '도쿄·오사카·후쿠오카·부산·방콕·파리 6개 도시의 주요 관광지·병원·숙소·역·공항 총 630곳이 여행 안전 체크 검색에 추가됐습니다.\n\n이제 장소별 실제 회원 후기가 3건 이상 모이면 AI가 최근 후기를 자동으로 요약해 보여줍니다.'
) t
WHERE NOT EXISTS (SELECT 1 FROM notice n WHERE n.title = t.title);

-- 3. 도시별 핵심 장소 가상 회원 리뷰 (주요 장소당 3건 이상 -> Spring Batch AI 요약 자동 트리거)
INSERT INTO place_review (spot_id, member_id, content, tags, warning_flag, classification_source)
SELECT s.id, v.member_id, v.content, v.tags, v.warning_flag, 'RULE'
FROM (
    -- 오사카 간사이 국제공항
    SELECT 'osa-kix' AS sid, @m1 AS member_id, '보안검색대에서 냉장 주사제와 보냉팩이라고 먼저 말씀드리니 영문 소견서만 확인하고 빠르게 통과했어요.' AS content, '보안검색,서류확인' AS tags, 0 AS warning_flag
    UNION ALL SELECT 'osa-kix', @m2, '오전 출국 시간대에는 보안검색 대기가 길어 20분 정도 여유를 두고 도착하는 게 좋습니다.', '보안검색,대기시간', 0
    UNION ALL SELECT 'osa-kix', @m3, '아이스팩이 완전히 녹기 전에 도착했지만 기내에서 사용할 파우치는 겉주머니에 따로 넣으니 확인이 편했어요.', '보냉팩,기내반입', 0

    -- 오사카 난바 웰니스 클리닉
    UNION ALL SELECT 'osa-namba-clinic', @m1, '접수 시 영문 소견서를 보여드리니 대기 시간이 짧고 안내도 친절했어요.', '영문서류,친절', 0
    UNION ALL SELECT 'osa-namba-clinic', @m2, '점심시간 직후에는 혼잡해서 사전 전화 확인 후 방문하는 걸 추천합니다.', '예약,대기시간', 1
    UNION ALL SELECT 'osa-namba-clinic', @m3, '난바역에서 도보 5분 거리라 이동 중 보냉 상태를 유지하기 수월했어요.', '접근성,난바역', 0

    -- 오사카 우메다 그랜드 스테이 호텔
    UNION ALL SELECT 'osa-umeda-hotel', @m2, '객실 냉장고 안쪽 벽이 꽤 차가워 약이 얼까 봐 문 쪽 선반에 넣어 두었어요.', '냉장고,동결주의', 1
    UNION ALL SELECT 'osa-umeda-hotel', @m1, '프런트에 냉장 보관 요청을 드렸더니 체크인 전까지 따로 보관해 주셨어요.', '냉장보관,프런트', 0
    UNION ALL SELECT 'osa-umeda-hotel', @m3, '미니 냉장고 소음이 적고 온도도 일정하게 유지돼 안심하고 머물렀어요.', '냉장고,보관양호', 0

    -- 오사카 도톤보리 강변 산책
    UNION ALL SELECT 'osa-dotonbori', @m1, '한낮에 야외를 오래 걸으면 가방 안 온도가 빨리 올라 중간에 카페 그늘에서 쉬었어요.', '야외노출,더위주의', 1
    UNION ALL SELECT 'osa-dotonbori', @m2, '저녁 시간대에는 선선해서 보냉백 지퍼만 잘 닫아 두면 부담 없었어요.', '저녁산책,보냉백', 0
    UNION ALL SELECT 'osa-dotonbori', @m3, '사람이 붐비는 구간이라 딱딱한 케이스로 주사펜이 눌리지 않게 챙기는 게 좋아요.', '혼잡,파우치', 0

    -- 도쿄 하네다 국제공항 (T3)
    UNION ALL SELECT 'tyo-haneda', @m1, 'T3 보안검색대에서 의료용 파우치를 꺼내 보여드리니 바로 통과 안내를 받았어요.', '보안검색,원활', 0
    UNION ALL SELECT 'tyo-haneda', @m2, '젤 아이스팩은 단단히 얼린 상태로 보여드리니 문제 없이 기내 반입 가능했습니다.', '아이스팩,기내반입', 0
    UNION ALL SELECT 'tyo-haneda', @m3, '출국 전 편의점에서 생수 사지 말고 공항 내부 정수기를 이용하면 가방 무게도 줄어요.', '편의팁,출국', 0

    -- 도쿄 긴자 메디컬 내과·클리닉
    UNION ALL SELECT 'tyo-ginza-clinic', @m1, '외국인 초진 안내가 깔끔했고 영문 확인서 발급 절차도 명확했어요.', '영문서류,초진', 0
    UNION ALL SELECT 'tyo-ginza-clinic', @m3, '예약 없이 갔다가 대기가 길었어요. 방문 전 꼭 확인하시는 게 좋아요.', '대기시간,주의', 1
    UNION ALL SELECT 'tyo-ginza-clinic', @m2, '근처 약국과 바로 연결돼 있어 이동 시간이 짧은 편이었어요.', '약국연계,접근성', 0

    -- 부산 김해국제공항
    UNION ALL SELECT 'pus-gimhae', @m3, '국내선·국제선 모두 냉장 주사제라고 미리 설명드리면 별도 확인만 하고 금방 지나갔어요.', '보안검색,국내선', 0
    UNION ALL SELECT 'pus-gimhae', @m1, '여름철 공항 버스 대기할 때 그늘이 적어서 보냉백을 품에 안고 있었어요.', '여름,야외대기', 1
    UNION ALL SELECT 'pus-gimhae', @m2, '의료용 젤팩은 완전히 얼린 상태여야 검색대에서 수월하게 확인됩니다.', '젤팩,보안검색', 0

    -- 부산 해운대 오션 프론트 호텔
    UNION ALL SELECT 'pus-haeundae-hotel', @m3, '객실 냉장고 온도 조절 다이얼이 강하게 설정돼 있어 중으로 낮추고 사용했어요.', '냉장고,동결주의', 1
    UNION ALL SELECT 'pus-haeundae-hotel', @m1, '체크아웃 후에도 요청하면 프런트 냉장고에 잠시 맡길 수 있어 편했어요.', '냉장보관,프런트', 0
    UNION ALL SELECT 'pus-haeundae-hotel', @m2, '해변 바로 앞이라 산책 전 냉장고에 약을 두고 나갔다가 돌아와 챙기기 좋았습니다.', '접근성,보관양호', 0

    -- 후쿠오카 공항
    UNION ALL SELECT 'fukuoka-airport', @m1, '시내까지 이동이 15분 내외로 짧아 보냉 관리 부담이 훨씬 적었어요.', '접근성,단거리', 0
    UNION ALL SELECT 'fukuoka-airport', @m2, '주말 오후에는 출국 줄이 길어 여유 있게 보안검색대로 이동했습니다.', '보안검색,대기시간', 0
    UNION ALL SELECT 'fukuoka-airport', @m3, '검색대에서 약 파우치를 트레이에 따로 올려두니 빠르게 확인해 주셨어요.', '보안검색,원활', 0

    -- 방콕 수완나품 국제공항
    UNION ALL SELECT 'bkk-airport', @m1, '실내는 시원하지만 공항 밖 택시 승강장이 매우 더워 바로 차 안으로 이동했어요.', '고온주의,이동', 1
    UNION ALL SELECT 'bkk-airport', @m2, '영문 소견서를 미리 출력해 갔더니 보안검색에서 추가 질문 없이 통과했어요.', '영문서류,보안검색', 0
    UNION ALL SELECT 'bkk-airport', @m3, '더운 날씨라 일반 아이스팩 대신 의료용 보냉백을 챙긴 게 큰 도움이 됐어요.', '의료용보냉백,고온주의', 0

    -- 파리 샤를드골 공항
    UNION ALL SELECT 'par-cdg', @m1, '보안검색 직원이 의료용 냉장 파우치에 익숙해 보여 설명 후 바로 통과했어요.', '보안검색,원활', 0
    UNION ALL SELECT 'par-cdg', @m2, '터미널 간 이동 거리가 길어 실내 냉방 구간 위주로 천천히 이동했습니다.', '터미널,이동시간', 0
    UNION ALL SELECT 'par-cdg', @m3, '환승 대기가 길어질 수 있어 여분 냉매나 온도 확인용 온도계를 함께 챙기세요.', '환승,온도계', 1
) v
JOIN spot s ON s.source_id = v.sid
WHERE NOT EXISTS (
    SELECT 1 FROM place_review r
    WHERE r.spot_id = s.id AND r.member_id = v.member_id AND r.content = v.content
);
