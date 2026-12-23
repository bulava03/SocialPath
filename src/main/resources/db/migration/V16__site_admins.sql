-- Site administrators, users' reports and the review tasks made of them.

-- Written only by the superadmin's program, never by the site. A removed
-- admin keeps the row, so the tasks they closed still have an owner.
-- Appointing again only moves appointed_at past removed_at. Both are UTC.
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

-- One task per reported thing, however many people report it. user_login is
-- who the report is about: the user, or the author of the post or comment.
-- When the post is deleted its id turns to NULL; an open task is then closed
-- as GONE by the next round of the distribution.
CREATE TABLE review_tasks (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    kind           VARCHAR(12) NOT NULL,
    publication_id BIGINT      NULL,
    user_login     VARCHAR(20) NOT NULL,
    status         VARCHAR(10) NOT NULL DEFAULT 'OPEN',
    assignee_login VARCHAR(20) NULL,
    created_at     DATETIME(6) NOT NULL,
    assigned_at    DATETIME(6) NULL,
    closed_at      DATETIME(6) NULL,
    -- Filled only while the task is open: the unique keys keep it to one
    -- open task per thing, and leave closed ones alone. Virtual, as a column
    -- a foreign key may set to NULL cannot be the base of a stored one.
    open_publication BIGINT AS (IF(status = 'OPEN', publication_id, NULL)) VIRTUAL,
    open_user VARCHAR(20) AS (IF(status = 'OPEN' AND kind = 'USER', user_login, NULL)) VIRTUAL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_tasks_open_publication (open_publication),
    UNIQUE KEY uk_review_tasks_open_user (open_user),
    KEY idx_review_tasks_assignee (assignee_login, status),
    KEY idx_review_tasks_status (status),
    CONSTRAINT fk_review_tasks_publication
        FOREIGN KEY (publication_id) REFERENCES publications (id) ON DELETE SET NULL,
    CONSTRAINT fk_review_tasks_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT fk_review_tasks_assignee
        FOREIGN KEY (assignee_login) REFERENCES users (login) ON DELETE SET NULL,
    CONSTRAINT chk_review_tasks_kind CHECK (kind IN ('PUBLICATION', 'USER')),
    CONSTRAINT chk_review_tasks_status
        CHECK (status IN ('OPEN', 'DELETED', 'BLOCKED', 'DISMISSED', 'GONE'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE reports (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    task_id        BIGINT       NOT NULL,
    reporter_login VARCHAR(20)  NOT NULL,
    reason         VARCHAR(15)  NOT NULL,
    comment        VARCHAR(500) NULL,
    created_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reports_task_reporter (task_id, reporter_login),
    CONSTRAINT fk_reports_task
        FOREIGN KEY (task_id) REFERENCES review_tasks (id) ON DELETE CASCADE,
    CONSTRAINT fk_reports_reporter
        FOREIGN KEY (reporter_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT chk_reports_reason
        CHECK (reason IN ('SPAM', 'ABUSE', 'INAPPROPRIATE', 'IMPERSONATION', 'OTHER'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
