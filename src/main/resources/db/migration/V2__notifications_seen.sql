-- Per-row seen state for in-app bell / unread badge (default: unseen).
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS seen BOOLEAN NOT NULL DEFAULT FALSE;
