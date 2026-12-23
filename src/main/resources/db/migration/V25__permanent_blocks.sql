-- A block is given for an especially serious violation or for too many of
-- them, not for one post, so it has reasons of its own; deleted posts keep
-- theirs. An administrator can add an explanation to either, and has to when
-- none of the usual reasons fits.
ALTER TABLE decisions
    ADD COLUMN note        VARCHAR(500) NULL AFTER reason,
    -- The permanent block a decision was closed with, as if three
    -- administrators had confirmed it. Lifting the block opens it again.
    ADD COLUMN closed_with BIGINT       NULL,
    ADD CONSTRAINT fk_decisions_closed_with
        FOREIGN KEY (closed_with) REFERENCES decisions (id) ON DELETE SET NULL;

UPDATE decisions
SET note = CASE reason
        WHEN 'SPAM' THEN 'Spam'
        WHEN 'ABUSE' THEN 'Insults or threats'
        WHEN 'INAPPROPRIATE' THEN 'Inappropriate content'
        WHEN 'IMPERSONATION' THEN 'Pretends to be someone else'
        ELSE 'Violation of the rules' END,
    reason = 'OTHER'
WHERE kind = 'BLOCK';

DROP PROCEDURE archive_thread;
DROP PROCEDURE restore_thread;

DELIMITER //

-- Takes off the site everything that hangs under the posts listed in the
-- temporary table kept_start, they included, and keeps it with a decision.
-- The trees are collected as in delete_thread, any depth of them.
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

-- One post or comment, with everything under it.
CREATE PROCEDURE archive_thread(IN p_root_id BIGINT, IN p_decision_id BIGINT)
BEGIN
    DROP TEMPORARY TABLE IF EXISTS kept_start;
    CREATE TEMPORARY TABLE kept_start (id BIGINT NOT NULL PRIMARY KEY);
    INSERT INTO kept_start SELECT id FROM publications WHERE id = p_root_id FOR UPDATE;
    CALL archive_kept(p_decision_id);
END //

-- Everything a user has written, for a permanent block. Without a collation
-- the parameter would have the database's, which cannot be compared with the columns.
CREATE PROCEDURE archive_author(IN p_login VARCHAR(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci, IN p_decision_id BIGINT)
BEGIN
    DROP TEMPORARY TABLE IF EXISTS kept_start;
    CREATE TEMPORARY TABLE kept_start (id BIGINT NOT NULL PRIMARY KEY);
    -- What answers the user's own post or comment is found from there.
    INSERT INTO kept_start
    SELECT p.id FROM publications p LEFT JOIN publications above ON above.id = p.parent_id
    WHERE p.author_login = p_login AND NOT (above.author_login <=> p_login);
    CALL archive_kept(p_decision_id);
END //

-- Puts back what was deleted with a decision, oldest first: a reply is always
-- newer than what it answers. A post whose parent or group is gone stays,
-- with everything under it. The result is one row: whether anything is back.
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
            DELETE f FROM deleted_publication_media m STRAIGHT_JOIN deleted_files f ON f.file_id = m.file_id
            WHERE m.publication_id = v_id;
            DELETE FROM deleted_publications WHERE id = v_id;
            SET v_restored = v_restored + 1;
        END IF;
        SELECT MIN(id) INTO v_id FROM deleted_publications WHERE decision_id = p_decision_id AND id > v_id;
    END WHILE;
    SELECT v_restored > 0 AS restored;
END //

DELIMITER ;
