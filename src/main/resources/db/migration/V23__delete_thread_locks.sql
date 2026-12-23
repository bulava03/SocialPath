-- The same procedure as in V13, with one statement changed. Deleting the rows
-- with "WHERE id IN (SELECT ...) ORDER BY id DESC" made MySQL go through the
-- whole table and lock every post until the end of the transaction, so a
-- reply written meanwhile in any thread waited or failed with a deadlock.
DELIMITER //

DROP PROCEDURE delete_thread //

CREATE PROCEDURE delete_thread(IN p_root_id BIGINT)
BEGIN
    DECLARE v_step INT DEFAULT 0;
    DECLARE v_frontier INT DEFAULT 1;
    DECLARE v_id BIGINT;

    -- Left over only if an earlier call on this connection failed midway.
    DROP TEMPORARY TABLE IF EXISTS thread_rows, thread_start, thread_media;

    -- Every row of the tree; step and depth tell where the next step starts.
    CREATE TEMPORARY TABLE thread_rows (
        id    BIGINT NOT NULL PRIMARY KEY,
        step  INT    NOT NULL,
        depth INT    NOT NULL
    );
    -- Where the current step starts.
    CREATE TEMPORARY TABLE thread_start (id BIGINT NOT NULL PRIMARY KEY);
    CREATE TEMPORARY TABLE thread_media (file_id VARCHAR(64) NOT NULL);

    INSERT INTO thread_start SELECT id FROM publications WHERE id = p_root_id;

    WHILE v_frontier > 0 DO
        -- The start nodes of a later step are already collected (at depth 999
        -- of the step before); IGNORE keeps their first entry.
        INSERT IGNORE INTO thread_rows (id, step, depth)
        WITH RECURSIVE tree (id, depth) AS (
            SELECT id, 0 FROM thread_start
            UNION ALL
            SELECT p.id, t.depth + 1
            FROM publications p
            JOIN tree t ON p.parent_id = t.id
            WHERE t.depth < 999
        )
        SELECT id, v_step, depth FROM tree;

        DELETE FROM thread_start;
        INSERT INTO thread_start SELECT id FROM thread_rows WHERE step = v_step AND depth = 999;
        SET v_frontier = ROW_COUNT();
        SET v_step = v_step + 1;
    END WHILE;

    INSERT INTO thread_media
    SELECT pm.file_id FROM publication_media pm JOIN thread_rows r ON r.id = pm.publication_id;

    -- One row at a time, each found by its key, newest first.
    SELECT MAX(id) INTO v_id FROM thread_rows;
    WHILE v_id IS NOT NULL DO
        DELETE FROM publications WHERE id = v_id;
        SELECT MAX(id) INTO v_id FROM thread_rows WHERE id < v_id;
    END WHILE;

    -- The result comes last, so that any error above reaches the caller
    -- instead of a result.
    SELECT file_id FROM thread_media;

    DROP TEMPORARY TABLE thread_rows, thread_start, thread_media;
END //

DELIMITER ;
