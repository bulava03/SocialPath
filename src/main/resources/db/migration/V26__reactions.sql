-- Reactions to posts and comments, one of a person to each. Who reacted is
-- kept for a limited time after the post; then only the numbers stay
-- (forget_reactions), and the post takes no more reactions: without the names
-- nobody could be kept from reacting twice.
CREATE TABLE publication_reactions (
    -- Grows with time, so the list of people goes by it, newest first.
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    publication_id BIGINT      NOT NULL,
    user_login     VARCHAR(20) NOT NULL,
    kind           VARCHAR(10) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_reactions_person (publication_id, user_login),
    CONSTRAINT fk_reactions_publication
        FOREIGN KEY (publication_id) REFERENCES publications (id) ON DELETE CASCADE,
    CONSTRAINT fk_reactions_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT chk_reactions_kind CHECK (kind IN ('LIKE', 'LOVE', 'LAUGH', 'WOW', 'SAD'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE publication_reaction_totals (
    publication_id BIGINT      NOT NULL,
    kind           VARCHAR(10) NOT NULL,
    total          INT         NOT NULL,
    PRIMARY KEY (publication_id, kind),
    CONSTRAINT fk_reaction_totals_publication
        FOREIGN KEY (publication_id) REFERENCES publications (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- The same for posts deleted by administrators, which may be restored.
CREATE TABLE deleted_publication_reactions (
    -- Grows with time, so the list of people goes by it, newest first.
    id             BIGINT      NOT NULL,
    publication_id BIGINT      NOT NULL,
    user_login     VARCHAR(20) NOT NULL,
    kind           VARCHAR(10) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_deleted_reactions_person (publication_id, user_login),
    CONSTRAINT fk_deleted_reactions_publication
        FOREIGN KEY (publication_id) REFERENCES deleted_publications (id) ON DELETE CASCADE,
    CONSTRAINT fk_deleted_reactions_user
        FOREIGN KEY (user_login) REFERENCES users (login) ON DELETE CASCADE,
    CONSTRAINT chk_deleted_reactions_kind CHECK (kind IN ('LIKE', 'LOVE', 'LAUGH', 'WOW', 'SAD'))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE deleted_publication_reaction_totals (
    publication_id BIGINT      NOT NULL,
    kind           VARCHAR(10) NOT NULL,
    total          INT         NOT NULL,
    PRIMARY KEY (publication_id, kind),
    CONSTRAINT fk_deleted_reaction_totals_publication
        FOREIGN KEY (publication_id) REFERENCES deleted_publications (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

DROP PROCEDURE archive_kept;
DROP PROCEDURE restore_thread;

DELIMITER //

-- As in V25, with the reactions.
CREATE PROCEDURE archive_kept(IN p_decision_id BIGINT)
BEGIN
    DECLARE v_step INT DEFAULT 0;
    DECLARE v_frontier INT DEFAULT 1;
    DECLARE v_id BIGINT;

    DROP TEMPORARY TABLE IF EXISTS kept_rows;
    CREATE TEMPORARY TABLE kept_rows (
        id    BIGINT NOT NULL PRIMARY KEY,
        step  INT    NOT NULL,
        depth INT    NOT NULL
    );

    WHILE v_frontier > 0 DO
        INSERT IGNORE INTO kept_rows (id, step, depth)
        WITH RECURSIVE tree (id, depth) AS (
            SELECT id, 0 FROM kept_start
            UNION ALL
            SELECT p.id, t.depth + 1
            FROM publications p
            JOIN tree t ON p.parent_id = t.id
            WHERE t.depth < 999
        )
        SELECT id, v_step, depth FROM tree;

        DELETE FROM kept_start;
        INSERT INTO kept_start SELECT id FROM kept_rows WHERE step = v_step AND depth = 999;
        SET v_frontier = ROW_COUNT();
        SET v_step = v_step + 1;
    END WHILE;

    INSERT INTO deleted_publications (id, decision_id, author_login, group_id, parent_id, root_id, text, created_at)
    SELECT p.id, p_decision_id, p.author_login, p.group_id, p.parent_id, p.root_id, p.text, p.created_at
    FROM kept_rows k STRAIGHT_JOIN publications p ON p.id = k.id;

    INSERT INTO deleted_publication_media (publication_id, media_order, file_id)
    SELECT m.publication_id, m.media_order, m.file_id
    FROM kept_rows k STRAIGHT_JOIN publication_media m ON m.publication_id = k.id;

    INSERT INTO deleted_publication_reactions (id, publication_id, user_login, kind)
    SELECT r.id, r.publication_id, r.user_login, r.kind
    FROM kept_rows k STRAIGHT_JOIN publication_reactions r ON r.publication_id = k.id;

    INSERT INTO deleted_publication_reaction_totals (publication_id, kind, total)
    SELECT t.publication_id, t.kind, t.total
    FROM kept_rows k STRAIGHT_JOIN publication_reaction_totals t ON t.publication_id = k.id;

    INSERT IGNORE INTO deleted_files (file_id)
    SELECT m.file_id FROM kept_rows k STRAIGHT_JOIN publication_media m ON m.publication_id = k.id;

    -- One row at a time, each found by its key, newest first (see delete_thread).
    SELECT MAX(id) INTO v_id FROM kept_rows;
    WHILE v_id IS NOT NULL DO
        DELETE FROM publications WHERE id = v_id;
        SELECT MAX(id) INTO v_id FROM kept_rows WHERE id < v_id;
    END WHILE;

    DROP TEMPORARY TABLE kept_rows, kept_start;
END //

-- As in V25, with the reactions.
CREATE PROCEDURE restore_thread(IN p_decision_id BIGINT)
BEGIN
    DECLARE v_id BIGINT;
    DECLARE v_parent BIGINT;
    DECLARE v_group BIGINT;
    DECLARE v_restored INT DEFAULT 0;

    SELECT MIN(id) INTO v_id FROM deleted_publications WHERE decision_id = p_decision_id;
    WHILE v_id IS NOT NULL DO
        SELECT parent_id, group_id INTO v_parent, v_group FROM deleted_publications WHERE id = v_id;
        -- Shared locks keep both in place until the end of the transaction.
        IF (v_parent IS NULL OR EXISTS (SELECT 1 FROM publications WHERE id = v_parent FOR SHARE))
            AND (v_group IS NULL OR EXISTS (SELECT 1 FROM social_groups WHERE id = v_group FOR SHARE)) THEN
            INSERT INTO publications (id, author_login, group_id, parent_id, root_id, text, created_at)
            SELECT id, author_login, group_id, parent_id, root_id, text, created_at
            FROM deleted_publications WHERE id = v_id;
            INSERT INTO publication_media (publication_id, media_order, file_id)
            SELECT publication_id, media_order, file_id FROM deleted_publication_media WHERE publication_id = v_id;
            INSERT INTO publication_reactions (id, publication_id, user_login, kind)
            SELECT id, publication_id, user_login, kind FROM deleted_publication_reactions WHERE publication_id = v_id;
            INSERT INTO publication_reaction_totals (publication_id, kind, total)
            SELECT publication_id, kind, total FROM deleted_publication_reaction_totals WHERE publication_id = v_id;
            DELETE f FROM deleted_publication_media m STRAIGHT_JOIN deleted_files f ON f.file_id = m.file_id
            WHERE m.publication_id = v_id;
            DELETE FROM deleted_publications WHERE id = v_id;
            SET v_restored = v_restored + 1;
        END IF;
        SELECT MIN(id) INTO v_id FROM deleted_publications WHERE decision_id = p_decision_id AND id > v_id;
    END WHILE;
    SELECT v_restored > 0 AS restored;
END //

-- Turns the reactions to posts older than the given time into numbers.
CREATE PROCEDURE forget_reactions(IN p_before DATETIME(6))
BEGIN
    INSERT INTO publication_reaction_totals (publication_id, kind, total)
    SELECT publication_id, kind, total FROM (
        SELECT r.publication_id, r.kind, COUNT(*) AS total
        FROM publication_reactions r JOIN publications p ON p.id = r.publication_id
        WHERE p.created_at < p_before
        GROUP BY r.publication_id, r.kind
    ) AS counted
    ON DUPLICATE KEY UPDATE total = publication_reaction_totals.total + counted.total;
    DELETE r FROM publication_reactions r JOIN publications p ON p.id = r.publication_id
    WHERE p.created_at < p_before;

    INSERT INTO deleted_publication_reaction_totals (publication_id, kind, total)
    SELECT publication_id, kind, total FROM (
        SELECT r.publication_id, r.kind, COUNT(*) AS total
        FROM deleted_publication_reactions r JOIN deleted_publications p ON p.id = r.publication_id
        WHERE p.created_at < p_before
        GROUP BY r.publication_id, r.kind
    ) AS counted
    ON DUPLICATE KEY UPDATE total = deleted_publication_reaction_totals.total + counted.total;
    DELETE r FROM deleted_publication_reactions r JOIN deleted_publications p ON p.id = r.publication_id
    WHERE p.created_at < p_before;
END //

DELIMITER ;
