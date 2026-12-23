SET NAMES utf8mb4;

-- Match the 50-character member name limit in API-20.
ALTER TABLE member MODIFY COLUMN nickname VARCHAR(50) NOT NULL;
