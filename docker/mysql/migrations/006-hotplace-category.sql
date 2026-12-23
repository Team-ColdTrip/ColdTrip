SET NAMES utf8mb4;

-- W25: hotplace city/type filters and edit timestamps.
ALTER TABLE hotplace
    ADD COLUMN category VARCHAR(24) NOT NULL DEFAULT 'ATTRACTION' AFTER description,
    ADD COLUMN updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6) AFTER created_at,
    ADD INDEX idx_hotplace_city_category (city_code, category);
