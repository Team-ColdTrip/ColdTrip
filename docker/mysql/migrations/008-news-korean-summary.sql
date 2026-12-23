SET NAMES utf8mb4;
-- W37: GOV.UK 본문 기반 한국어 제목·요약. 기존 원문과 URL은 그대로 유지한다.
ALTER TABLE travel_news
    ADD COLUMN title_ko VARCHAR(255) NULL AFTER title,
    ADD COLUMN summary_ko TEXT NULL AFTER title_ko;
