package com.socialpath.repository;

import com.socialpath.entity.Report;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/** Users' reports. */
public interface ReportRepository extends Repository<Report, Long> {

    /**
     * Adds a report to a task, unless this user has already added one.
     * @param taskId the task
     * @param reporter who reports
     * @param reason the name of the reason
     * @param comment their words, or null
     * @param now the current time
     * @return 1, or 0 when they have reported it before
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO reports (task_id, reporter_login, reason, comment, created_at)
            VALUES (:taskId, :reporter, :reason, :comment, :now)
            """, nativeQuery = true)
    int add(@Param("taskId") Long taskId, @Param("reporter") String reporter, @Param("reason") String reason,
            @Param("comment") String comment, @Param("now") LocalDateTime now);

    /**
     * Whether a user has reported a post before, reviewed since or not: a
     * dismissed report cannot be repeated until it succeeds.
     * @param publicationId the post or comment
     * @param reporter the user
     * @return true when they have
     */
    @Query("""
            select count(r) > 0 from Report r join ReviewTask t on t.id = r.taskId
            where t.publicationId = :publicationId and r.reporterLogin = :reporter
            """)
    boolean existsForPublication(@Param("publicationId") Long publicationId, @Param("reporter") String reporter);

    List<Report> findByTaskIdInOrderById(Collection<Long> taskIds);
}
