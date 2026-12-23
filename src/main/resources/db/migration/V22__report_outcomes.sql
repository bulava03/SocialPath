-- Users follow what became of their reports, and what has lost its subject
-- is closed with that reason. post_ref and parent_ref remember the ids of a
-- post and of what it answers after both are gone, so they are no foreign keys.
ALTER TABLE reports
    ADD COLUMN post_ref   BIGINT      NULL,
    ADD COLUMN parent_ref BIGINT      NULL,
    -- NULL while the report is considered. The site is not told more than this.
    ADD COLUMN outcome    VARCHAR(15) NULL,
    ADD COLUMN closed_at  DATETIME(6) NULL,
    ADD KEY idx_reports_reporter (reporter_login),
    ADD CONSTRAINT chk_reports_outcome
        CHECK (outcome IN ('ACTION_TAKEN', 'DISMISSED', 'POST_GONE', 'PARENT_GONE'));

UPDATE reports r JOIN publications p ON p.id = r.publication_id
SET r.post_ref = p.id, r.parent_ref = p.parent_id;

UPDATE reports r JOIN review_tasks t ON t.id = r.task_id
SET r.closed_at = t.closed_at,
    r.outcome = CASE t.status WHEN 'DISMISSED' THEN 'DISMISSED' WHEN 'GONE' THEN 'POST_GONE' ELSE 'ACTION_TAKEN' END
WHERE t.status <> 'OPEN';

ALTER TABLE decisions
    ADD COLUMN parent_ref BIGINT      NULL,
    -- When a deleted comment lost its place for good, because what it answered
    -- is gone: there is nothing left to put back or to appeal against.
    ADD COLUMN moot_at    DATETIME(6) NULL,
    ADD KEY idx_decisions_parent (parent_ref);

UPDATE decisions d
JOIN (SELECT decision_id, MIN(id) AS id FROM deleted_publications GROUP BY decision_id) first ON first.decision_id = d.id
JOIN deleted_publications p ON p.id = first.id
SET d.parent_ref = p.parent_id;

-- CLOSED: the subject of the appeal is gone, and nobody has to answer it.
ALTER TABLE appeals
    DROP CONSTRAINT chk_appeals_status,
    DROP CONSTRAINT chk_appeals_conclusion;
ALTER TABLE appeals
    ADD CONSTRAINT chk_appeals_status CHECK (status IN ('OPEN', 'UPHELD', 'OVERTURNED', 'CLOSED')),
    ADD CONSTRAINT chk_appeals_conclusion CHECK (status IN ('OPEN', 'CLOSED') OR conclusion IS NOT NULL);

DROP PROCEDURE purge_thread;

DELIMITER //

-- Deletes for good the posts kept aside with a decision, and their files,
-- which the site then removes from disk. The text stays with the decision:
-- it can still be appealed against.
CREATE PROCEDURE purge_thread(IN p_decision_id BIGINT)
BEGIN
    UPDATE deleted_files f
    JOIN deleted_publication_media m ON m.file_id = f.file_id
    JOIN deleted_publications p ON p.id = m.publication_id
    SET f.expired = TRUE
    WHERE p.decision_id = p_decision_id;

    DELETE FROM deleted_publications WHERE decision_id = p_decision_id;
END //

-- Deletes the text as well, once no appeal can need it.
CREATE PROCEDURE forget_post(IN p_decision_id BIGINT)
BEGIN
    UPDATE decisions SET post_text = NULL WHERE id = p_decision_id;
END //

DELIMITER ;
