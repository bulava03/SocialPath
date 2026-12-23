package com.socialpath.repository;

import com.socialpath.entity.ReviewTask;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * The review tasks. An administrator is eligible for a task while they are
 * active, unless it is about themselves or they reported it.
 */
public interface ReviewTaskRepository extends Repository<ReviewTask, Long> {

    /** Whether the administrator "a" may decide on the task "t". */
    String ELIGIBLE = """
             a.active AND a.login <> t.user_login AND NOT EXISTS (
                SELECT 1 FROM reports r WHERE r.task_id = t.id AND r.reporter_login = a.login)
            """;

    /**
     * Makes sure there is an open task for a post or comment; the unique key
     * keeps it to one when several people report at the same moment.
     * @param publicationId the post or comment
     * @param author who wrote it
     * @param now the current time
     */
    @Modifying
    @Query(value = """
            INSERT INTO review_tasks (kind, publication_id, user_login, created_at)
            VALUES ('PUBLICATION', :publicationId, :author, :now)
            ON DUPLICATE KEY UPDATE created_at = review_tasks.created_at
            """, nativeQuery = true)
    void openForPublication(@Param("publicationId") Long publicationId, @Param("author") String author,
                            @Param("now") LocalDateTime now);

    /**
     * Makes sure there is an open task for a user.
     * @param login the user
     * @param now the current time
     */
    @Modifying
    @Query(value = """
            INSERT INTO review_tasks (kind, user_login, created_at) VALUES ('USER', :login, :now)
            ON DUPLICATE KEY UPDATE created_at = review_tasks.created_at
            """, nativeQuery = true)
    void openForUser(@Param("login") String login, @Param("now") LocalDateTime now);

    @Query(value = "SELECT id FROM review_tasks WHERE open_publication = :publicationId FOR UPDATE",
            nativeQuery = true)
    Long lockOpenForPublication(@Param("publicationId") Long publicationId);

    @Query(value = "SELECT id FROM review_tasks WHERE open_user = :login FOR UPDATE", nativeQuery = true)
    Long lockOpenForUser(@Param("login") String login);

    /**
     * Locks an open task until the end of the transaction, so it cannot be
     * decided on and given to someone else at the same moment.
     * @param id the task
     * @return the task, or empty when it is closed or does not exist
     */
    @Query(value = "SELECT * FROM review_tasks WHERE id = :id AND status = 'OPEN' FOR UPDATE", nativeQuery = true)
    Optional<ReviewTask> lockOpen(@Param("id") Long id);

    @Query("""
            select t from ReviewTask t
            where t.assigneeLogin = :admin and t.status = com.socialpath.entity.ReviewTask.Status.OPEN
              and (t.publicationId is not null or t.kind = com.socialpath.entity.ReviewTask.Kind.USER)
            order by t.id
            """)
    List<ReviewTask> findOpenOf(@Param("admin") String admin, Limit limit);

    @Query("""
            select count(t) from ReviewTask t
            where t.assigneeLogin = :admin and t.status = com.socialpath.entity.ReviewTask.Status.OPEN
              and (t.publicationId is not null or t.kind = com.socialpath.entity.ReviewTask.Kind.USER)
            """)
    long countOpenOf(@Param("admin") String admin);

    /**
     * Closes a task.
     * @param id the task
     * @param status the name of how it ended
     * @param now the current time
     */
    @Modifying
    @Query(value = "UPDATE review_tasks SET status = :status, closed_at = :now WHERE id = :id", nativeQuery = true)
    void close(@Param("id") Long id, @Param("status") String status, @Param("now") LocalDateTime now);

    /**
     * Closes the tasks about posts that somebody has deleted meanwhile.
     * @param now the current time
     */
    @Modifying
    @Query(value = """
            UPDATE review_tasks SET status = 'GONE', closed_at = :now
            WHERE status = 'OPEN' AND kind = 'PUBLICATION' AND publication_id IS NULL
            """, nativeQuery = true)
    void closeGone(@Param("now") LocalDateTime now);

    /**
     * Finds the open tasks to be given to somebody else: those whose
     * administrator has been removed or has reported the same thing since,
     * and those without one, as soon as there is anybody eligible.
     * @return the tasks, oldest first
     */
    @Query(value = """
            SELECT t.id FROM review_tasks t
            WHERE t.status = 'OPEN' AND (
                t.assignee_login IS NULL AND EXISTS (SELECT 1 FROM site_admins a WHERE
            """ + ELIGIBLE + """
                )
                OR t.assignee_login IS NOT NULL AND NOT EXISTS (
                    SELECT 1 FROM site_admins a WHERE a.login = t.assignee_login AND
            """ + ELIGIBLE + """
                ))
            ORDER BY t.id
            """, nativeQuery = true)
    List<Long> findMisplaced();

    /**
     * Picks who gets a task: the eligible administrator with the fewest open
     * ones, any of them when several have as few.
     * @param id the task
     * @return their login, or null when nobody is eligible
     */
    @Query(value = """
            SELECT a.login FROM site_admins a
            JOIN review_tasks t ON t.id = :id
            LEFT JOIN review_tasks mine ON mine.assignee_login = a.login AND mine.status = 'OPEN'
            WHERE
            """ + ELIGIBLE + """
            GROUP BY a.login
            ORDER BY COUNT(mine.id), RAND()
            LIMIT 1
            """, nativeQuery = true)
    String findLeastBusy(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE review_tasks SET assignee_login = :admin, assigned_at = :now WHERE id = :id",
            nativeQuery = true)
    void assign(@Param("id") Long id, @Param("admin") String admin, @Param("now") LocalDateTime now);
}
