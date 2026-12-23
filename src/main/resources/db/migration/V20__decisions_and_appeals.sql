-- What administrators have decided about users, each decision a row of its
-- own: "delete and block" makes two. The user sees them on the site, though
-- not who decided, and can appeal against any, however old. Times are UTC.
CREATE TABLE decisions (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    kind          VARCHAR(12) NOT NULL,
    user_login    VARCHAR(20) NOT NULL,
    admin_login   VARCHAR(20) NULL,
    -- The task it was made on; decisions with the same one are one case.
    task_id       BIGINT      NULL,
    reason        VARCHAR(15) NOT NULL,
    -- The text of the deleted post, which is gone.
    post_text     TEXT        NULL,
    made_at       DATETIME(6) NOT NULL,
    -- The end of a block; NULL for one without an end.
    blocked_until DATETIME(6) NULL,
    -- When a block was lifted before its end, for whatever reason.
    lifted_at     DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_decisions_user (user_login),
    KEY idx_decisions_admin (admin_login),
    CONSTRAINT fk_decisions_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT fk_decisions_admin
        FOREIGN KEY (admin_login) REFERENCES site_admins (login) ON DELETE SET NULL,
    CONSTRAINT fk_decisions_task
        FOREIGN KEY (task_id) REFERENCES review_tasks (id) ON DELETE SET NULL,
    CONSTRAINT chk_decisions_kind CHECK (kind IN ('DELETE_POST', 'BLOCK'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- One appeal per decision. It is considered to the end even when the block is
-- over or lifted: then only the conclusion matters.
CREATE TABLE appeals (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    decision_id    BIGINT        NOT NULL,
    text           VARCHAR(1000) NOT NULL,
    created_at     DATETIME(6)   NOT NULL,
    status         VARCHAR(10)   NOT NULL DEFAULT 'OPEN',
    assignee_login VARCHAR(20)   NULL,
    assigned_at    DATETIME(6)   NULL,
    -- What the administrator answered; the user reads it.
    conclusion     VARCHAR(1000) NULL,
    closed_at      DATETIME(6)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_appeals_decision (decision_id),
    KEY idx_appeals_assignee (assignee_login, status),
    KEY idx_appeals_status (status),
    CONSTRAINT fk_appeals_decision
        FOREIGN KEY (decision_id) REFERENCES decisions (id) ON DELETE CASCADE,
    CONSTRAINT fk_appeals_assignee
        FOREIGN KEY (assignee_login) REFERENCES site_admins (login) ON DELETE SET NULL,
    CONSTRAINT chk_appeals_status CHECK (status IN ('OPEN', 'UPHELD', 'OVERTURNED')),
    CONSTRAINT chk_appeals_conclusion CHECK (status = 'OPEN' OR conclusion IS NOT NULL)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- The appeal that found the decision mistaken: its own one, or one against
-- another decision of the same chain.
ALTER TABLE decisions
    ADD COLUMN overturned_by BIGINT NULL,
    ADD CONSTRAINT fk_decisions_overturned
        FOREIGN KEY (overturned_by) REFERENCES appeals (id) ON DELETE SET NULL;
