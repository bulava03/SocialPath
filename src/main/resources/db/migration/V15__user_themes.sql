-- How the site looks to each user, one row per user: created with the account,
-- and here for everyone who already has one, as Classic, the look so far.
--
-- * theme: the chosen theme by name; its colors are in the code.
-- * follow_device: show Classic or Dark as the device is set, not the theme.
-- * the rest: the user's own theme (CUSTOM). It is kept while another theme is
--   chosen, so coming back to it loses nothing.
CREATE TABLE user_themes (
    user_login    VARCHAR(20) NOT NULL,
    theme         VARCHAR(10) NOT NULL DEFAULT 'CLASSIC',
    follow_device BOOLEAN     NOT NULL DEFAULT FALSE,
    dark          BOOLEAN     NOT NULL DEFAULT TRUE,
    accent        CHAR(7)     NOT NULL DEFAULT '#4fb3a5',
    background    VARCHAR(10) NOT NULL DEFAULT 'PICTURE',
    fill          CHAR(7)     NOT NULL DEFAULT '#22333b',
    photo_id      VARCHAR(64) NULL,
    panel_opacity TINYINT     NOT NULL DEFAULT 92,
    corner_radius TINYINT     NOT NULL DEFAULT 22,
    PRIMARY KEY (user_login),
    CONSTRAINT fk_user_themes_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT chk_user_themes_theme
        CHECK (theme IN ('CLASSIC', 'DARK', 'OCEAN', 'FOREST', 'ROSE', 'CUSTOM')),
    CONSTRAINT chk_user_themes_background
        CHECK (background IN ('PICTURE', 'COLOR', 'PHOTO'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

INSERT INTO user_themes (user_login)
SELECT login
FROM users;
