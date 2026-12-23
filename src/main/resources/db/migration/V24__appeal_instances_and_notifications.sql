-- A decision is final once three different administrators agree on it: the
-- one who made it and two who rejected appeals. An appeal is therefore of the
-- second or the third instance; the earlier ones were all of the second.
ALTER TABLE appeals
    ADD COLUMN instance TINYINT NOT NULL DEFAULT 2 AFTER decision_id,
    -- The foreign key needs an index that begins with the decision all the time.
    ADD UNIQUE KEY uk_appeals_instance (decision_id, instance),
    ADD CONSTRAINT chk_appeals_instance CHECK (instance IN (2, 3));
ALTER TABLE appeals
    DROP KEY uk_appeals_decision,
    ALTER COLUMN instance DROP DEFAULT;

-- Why a decision about a comment has lost its subject: what it answered was
-- deleted by its author, could not be put back in time, or stays deleted by
-- a final decision.
ALTER TABLE decisions
    ADD COLUMN moot_reason VARCHAR(15) NULL;
UPDATE decisions SET moot_reason = 'PARENT_GONE' WHERE moot_at IS NOT NULL;
ALTER TABLE decisions
    ADD CONSTRAINT chk_decisions_moot
        CHECK (moot_reason IN ('PARENT_GONE', 'PARENT_EXPIRED', 'PARENT_FINAL') AND moot_at IS NOT NULL
            OR moot_reason IS NULL AND moot_at IS NULL);

-- What has happened to a user's posts, appeals and reports without them.
-- Written by the admin server, read by the site. The times are UTC.
CREATE TABLE notifications (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_login  VARCHAR(20) NOT NULL,
    kind        VARCHAR(20) NOT NULL,
    -- What it is about: a decision about this very user, a report of theirs, or neither.
    decision_id BIGINT      NULL,
    report_id   BIGINT      NULL,
    created_at  DATETIME(6) NOT NULL,
    read_at     DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_notifications_user (user_login, read_at),
    CONSTRAINT fk_notifications_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_decision
        FOREIGN KEY (decision_id) REFERENCES decisions (id) ON DELETE CASCADE,
    CONSTRAINT fk_notifications_report
        FOREIGN KEY (report_id) REFERENCES reports (id) ON DELETE CASCADE,
    CONSTRAINT chk_notifications_kind CHECK (kind IN ('POST_DELETED', 'POST_RESTORED', 'BLOCKED', 'UNBLOCKED',
        'APPEAL_REJECTED', 'APPEAL_ACCEPTED', 'APPEAL_CLOSED', 'FOUND_MISTAKEN', 'REPORT_CLOSED'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
