-- A post deleted by an administrator can be put back for half a year, in
-- case it was a mistake. Until then it lies in tables of its own, with its
-- replies and the ids they had, so nothing on the site has to know about it.
-- What users delete themselves is deleted at once, as before.
CREATE TABLE deleted_publications (
    id           BIGINT      NOT NULL,
    -- The decision it was deleted with; the row with the smallest id is the post itself.
    decision_id  BIGINT      NOT NULL,
    author_login VARCHAR(20) NOT NULL,
    group_id     BIGINT      NULL,
    parent_id    BIGINT      NULL,
    root_id      BIGINT      NULL,
    text         TEXT        NULL,
    created_at   DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_deleted_publications_decision (decision_id),
    CONSTRAINT fk_deleted_publications_decision
        FOREIGN KEY (decision_id) REFERENCES decisions (id) ON DELETE CASCADE,
    CONSTRAINT fk_deleted_publications_author
        FOREIGN KEY (author_login) REFERENCES users (login) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE deleted_publication_media (
    publication_id BIGINT      NOT NULL,
    media_order    INT         NOT NULL,
    file_id        VARCHAR(64) NOT NULL,
    PRIMARY KEY (publication_id, media_order),
    CONSTRAINT fk_deleted_media_publication
        FOREIGN KEY (publication_id) REFERENCES deleted_publications (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

-- The site shows no file on this list, and removes it from disk once it has expired.
ALTER TABLE deleted_files
    ADD COLUMN expired BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE deleted_files SET expired = TRUE;

-- Until when a deleted post can be put back; its text here goes with it.
ALTER TABLE decisions
    ADD COLUMN restorable_until DATETIME(6) NULL;

DELIMITER //

-- Takes a post or comment with all of its replies off the site and keeps
-- them. The tree is collected as in delete_thread (V13), which then deletes
-- it; its result, the ids of the files, is the result here as well.
CREATE PROCEDURE archive_thread(IN p_root_id BIGINT, IN p_decision_id BIGINT)
BEGIN
    DECLARE v_step INT DEFAULT 0;
    DECLARE v_frontier INT DEFAULT 1;

    DROP TEMPORARY TABLE IF EXISTS kept_rows, kept_start;
    CREATE TEMPORARY TABLE kept_rows (
        id    BIGINT NOT NULL PRIMARY KEY,
        step  INT    NOT NULL,
        depth INT    NOT NULL
    );
    CREATE TEMPORARY TABLE kept_start (id BIGINT NOT NULL PRIMARY KEY);

    INSERT INTO kept_start SELECT id FROM publications WHERE id = p_root_id FOR UPDATE;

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
    FROM publications p JOIN kept_rows k ON k.id = p.id;

    INSERT INTO deleted_publication_media (publication_id, media_order, file_id)
    SELECT m.publication_id, m.media_order, m.file_id
    FROM publication_media m JOIN kept_rows k ON k.id = m.publication_id;

    INSERT IGNORE INTO deleted_files (file_id)
    SELECT m.file_id FROM publication_media m JOIN kept_rows k ON k.id = m.publication_id;

    DROP TEMPORARY TABLE kept_rows, kept_start;
    CALL delete_thread(p_root_id);
END //

-- Puts back what was deleted with a decision. The result is one row: whether
-- it worked. It does not when the post it answered, or its group, is gone.
CREATE PROCEDURE restore_thread(IN p_decision_id BIGINT)
BEGIN
    DECLARE v_post BIGINT;
    DECLARE v_parent BIGINT;
    DECLARE v_group BIGINT;
    DECLARE v_possible BOOLEAN DEFAULT FALSE;

    SELECT MIN(id) INTO v_post FROM deleted_publications WHERE decision_id = p_decision_id;
    IF v_post IS NOT NULL THEN
        SELECT parent_id, group_id INTO v_parent, v_group FROM deleted_publications WHERE id = v_post;
        -- Shared locks keep both in place until the end of the transaction.
        SET v_possible = (v_parent IS NULL OR EXISTS (SELECT 1 FROM publications WHERE id = v_parent FOR SHARE))
            AND (v_group IS NULL OR EXISTS (SELECT 1 FROM social_groups WHERE id = v_group FOR SHARE));
    END IF;

    IF v_possible THEN
        -- Oldest first: a reply is always newer than what it answers.
        INSERT INTO publications (id, author_login, group_id, parent_id, root_id, text, created_at)
        SELECT id, author_login, group_id, parent_id, root_id, text, created_at
        FROM deleted_publications WHERE decision_id = p_decision_id ORDER BY id;

        INSERT INTO publication_media (publication_id, media_order, file_id)
        SELECT m.publication_id, m.media_order, m.file_id
        FROM deleted_publication_media m JOIN deleted_publications p ON p.id = m.publication_id
        WHERE p.decision_id = p_decision_id;

        DELETE f FROM deleted_files f
        JOIN deleted_publication_media m ON m.file_id = f.file_id
        JOIN deleted_publications p ON p.id = m.publication_id
        WHERE p.decision_id = p_decision_id;

        DELETE FROM deleted_publications WHERE decision_id = p_decision_id;
    END IF;
    SELECT v_possible AS restored;
END //

-- Deletes for good what was deleted with a decision: the text wherever it is
-- kept, and the files, which the site then removes from disk.
CREATE PROCEDURE purge_thread(IN p_decision_id BIGINT)
BEGIN
    UPDATE deleted_files f
    JOIN deleted_publication_media m ON m.file_id = f.file_id
    JOIN deleted_publications p ON p.id = m.publication_id
    SET f.expired = TRUE
    WHERE p.decision_id = p_decision_id;

    DELETE FROM deleted_publications WHERE decision_id = p_decision_id;
    UPDATE decisions SET post_text = NULL WHERE id = p_decision_id;
END //

DELIMITER ;
