SET NAMES utf8mb4;

-- Add the JWT authentication version to the existing member table.
ALTER TABLE member ADD COLUMN auth_version BIGINT NOT NULL DEFAULT 0;
