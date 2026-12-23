-- Administrators of the site, not to be confused with the admins of a group.
-- Only the superadmin's program writes here: the site's own account in MySQL
-- may do no more than read this table (DatabaseSetup).
-- A removed administrator keeps the row; appointing them again only moves
-- appointed_at past removed_at. The times are UTC.
CREATE TABLE site_admins (
    login        VARCHAR(20) NOT NULL,
    appointed_at DATETIME(6) NOT NULL,
    removed_at   DATETIME(6) NULL,
    active       BOOLEAN AS (removed_at IS NULL OR appointed_at > removed_at) STORED NOT NULL,
    PRIMARY KEY (login),
    CONSTRAINT fk_site_admins_user
        FOREIGN KEY (login) REFERENCES users (login) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- The log on its way to MongoDB. A row is written in the same transaction as
-- the action it tells about, so neither exists without the other, and is
-- deleted once MongoDB has confirmed it. In normal work the table is empty.
CREATE TABLE log_outbox (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    -- The id in MongoDB: an event sent twice is stored once.
    event_id    CHAR(36)    NOT NULL,
    -- Which collection it goes to.
    journal     VARCHAR(20) NOT NULL,
    happened_at DATETIME(6) NOT NULL,
    actor       VARCHAR(20) NULL,
    action      VARCHAR(20) NOT NULL,
    details     JSON        NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_log_outbox_event (event_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
