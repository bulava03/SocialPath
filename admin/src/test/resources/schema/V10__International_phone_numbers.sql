-- Stands in for the site's Java migration V10, which needs the site's
-- libraries: the same tables, without converting old phone numbers.
ALTER TABLE users
    ADD COLUMN phone VARCHAR(16) NULL,
    ADD COLUMN phone_legacy VARCHAR(20) NULL,
    ADD COLUMN phone_visibility VARCHAR(10) NOT NULL DEFAULT 'FRIENDS',
    DROP COLUMN phone_number;
