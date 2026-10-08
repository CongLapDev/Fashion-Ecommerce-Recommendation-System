-- =============================================================================
-- Migration V16: Search Enhancement & User Avatar Support
-- =============================================================================

-- 1. Enable unaccent extension for accent-insensitive search in Vietnamese
CREATE EXTENSION IF NOT EXISTS unaccent;

-- 2. Add avatar_public_id column to users for tracking Cloudinary avatar assets
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_public_id VARCHAR(255);
