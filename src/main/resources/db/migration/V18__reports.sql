-- Users' reports. The site only adds them; what becomes of them is the
-- business of the admin server. user_login is who the report is about: the
-- user, or the author of the post or comment. The times are UTC.
CREATE TABLE reports (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    kind           VARCHAR(12)  NOT NULL,
    -- NULL for a report about a user, and once the post is deleted.
    publication_id BIGINT       NULL,
    user_login     VARCHAR(20)  NOT NULL,
    reporter_login VARCHAR(20)  NOT NULL,
    reason         VARCHAR(15)  NOT NULL,
    comment        VARCHAR(500) NULL,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    -- A post is reported by a person once.
    UNIQUE KEY uk_reports_publication (publication_id, reporter_login),
    KEY idx_reports_user (user_login, reporter_login),
    CONSTRAINT fk_reports_publication
        FOREIGN KEY (publication_id) REFERENCES publications (id) ON DELETE SET NULL,
    CONSTRAINT fk_reports_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT fk_reports_reporter
        FOREIGN KEY (reporter_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT chk_reports_kind CHECK (kind IN ('PUBLICATION', 'USER')),
    CONSTRAINT chk_reports_reason
        CHECK (reason IN ('SPAM', 'ABUSE', 'INAPPROPRIATE', 'IMPERSONATION', 'OTHER'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
