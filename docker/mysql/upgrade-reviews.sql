-- 기존 DB에서 누락된 열만 추가합니다.
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'place_review' AND column_name = 'tags'), 'SELECT 1', 'ALTER TABLE place_review ADD COLUMN tags VARCHAR(255) NULL');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'place_review' AND column_name = 'warning_flag'), 'SELECT 1', 'ALTER TABLE place_review ADD COLUMN warning_flag TINYINT(1) NOT NULL DEFAULT 0');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
SET @ddl = IF(EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'place_review' AND column_name = 'classification_source'), 'SELECT 1', 'ALTER TABLE place_review ADD COLUMN classification_source VARCHAR(16) NOT NULL DEFAULT ''RULE''');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
CREATE TABLE IF NOT EXISTS place_review_summary (
    spot_id BIGINT UNSIGNED PRIMARY KEY,
    revision CHAR(64) NOT NULL,
    summary VARCHAR(300) NOT NULL,
    FOREIGN KEY (spot_id) REFERENCES spot(id) ON DELETE CASCADE
);
