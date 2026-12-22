SET NAMES utf8mb4;

-- W24: review tags and warning classification. Existing rows use rule-based defaults.
ALTER TABLE place_review
    ADD COLUMN tags VARCHAR(255) NULL AFTER content,
    ADD COLUMN warning_flag TINYINT(1) NOT NULL DEFAULT 0 AFTER tags,
    ADD COLUMN classification_source VARCHAR(16) NOT NULL DEFAULT 'RULE' AFTER warning_flag;
