-- How administrators sign in to the admin server. This has nothing to do with
-- their accounts on the site: the site's own account in MySQL has no right to
-- these tables, nor to site_admins, at all (MySqlAccounts).
CREATE TABLE admin_accounts (
    login           VARCHAR(20) NOT NULL,
    -- BCrypt; NULL until the administrator chooses one with the code.
    password        VARCHAR(72) NULL,
    -- SHA-256 of the one-time code from the superadmin's program.
    code_hash       CHAR(64)    NULL,
    code_expires_at DATETIME(6) NULL,
    failed_attempts INT         NOT NULL DEFAULT 0,
    locked_until    DATETIME(6) NULL,
    -- For the superadmin's program, which may not read the password itself.
    has_password    BOOLEAN AS (password IS NOT NULL) STORED NOT NULL,
    PRIMARY KEY (login),
    CONSTRAINT fk_admin_accounts_admin
        FOREIGN KEY (login) REFERENCES site_admins (login) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- One row per signed-in browser. The browser has the token, the table only
-- its SHA-256, so reading the table does not let anybody in. Times are UTC.
CREATE TABLE admin_sessions (
    token_hash   CHAR(64)    NOT NULL,
    login        VARCHAR(20) NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    last_seen_at DATETIME(6) NOT NULL,
    PRIMARY KEY (token_hash),
    KEY idx_admin_sessions_login (login),
    CONSTRAINT fk_admin_sessions_account
        FOREIGN KEY (login) REFERENCES admin_accounts (login) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
