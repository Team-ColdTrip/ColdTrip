SET NAMES utf8mb4;

INSERT INTO spot (source, source_id, city_code, title, content_type, place_type, category, lat, lng)
VALUES ('SEED', 'fukuoka-teamlab-forest', 'FUKUOKA', 'teamLab Forest Fukuoka', 14, 'CULTURE', 'INDOOR', 33.595475, 130.363707)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    content_type = VALUES(content_type),
    place_type = VALUES(place_type),
    category = VALUES(category),
    lat = VALUES(lat),
    lng = VALUES(lng);
