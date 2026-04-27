-- Backfill email_verified for legacy rows
UPDATE users
SET email_verified = 0
WHERE email_verified IS NULL;
