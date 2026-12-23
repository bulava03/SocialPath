-- What the admin server makes of the reports: one task per reported thing,
-- however many people report it. When the post is deleted its id turns to
-- NULL; an open task is then closed as GONE by the next round of the
-- distribution. The times are UTC. The site has no right to this table.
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
        FOREIGN KEY (assignee_login) REFERENCES site_admins (login) ON DELETE SET NULL,
    CONSTRAINT chk_review_tasks_kind CHECK (kind IN ('PUBLICATION', 'USER')),
    CONSTRAINT chk_review_tasks_status
        CHECK (status IN ('OPEN', 'DELETED', 'BLOCKED', 'DISMISSED', 'GONE'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- NULL until the admin server has seen the report.
ALTER TABLE reports
    ADD COLUMN task_id BIGINT NULL,
    ADD CONSTRAINT fk_reports_task
        FOREIGN KEY (task_id) REFERENCES review_tasks (id) ON DELETE SET NULL;

-- Files of posts deleted by administrators. Their server may not touch the
-- files; the site removes them and then the rows.
CREATE TABLE deleted_files (
    file_id VARCHAR(64) NOT NULL,
    PRIMARY KEY (file_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
