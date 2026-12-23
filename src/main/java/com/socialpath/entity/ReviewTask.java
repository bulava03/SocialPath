package com.socialpath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/**
 * Something users reported, for one administrator to decide on. Changed only
 * with the statements of ReviewTaskRepository: deleting a post changes its
 * tasks in the database, and saving an entity read before would undo that.
 */
@Getter
@Entity
@Immutable
@Table(name = "review_tasks")
public class ReviewTask {

    /** What is reported. */
    public enum Kind {
        /** A post or a comment. */
        PUBLICATION,
        /** A user. */
        USER
    }

    /** Where the task is, or how it ended. */
    public enum Status {
        /** Waits for a decision. */
        OPEN,
        /** The post or comment was deleted. */
        DELETED,
        /** The user was blocked; a reported post is deleted as well. */
        BLOCKED,
        /** Nothing wrong was found. */
        DISMISSED,
        /** The post was deleted by someone else before the decision. */
        GONE
    }

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 12, nullable = false)
    private Kind kind;

    /** The post or comment; null for a reported user, and once it is deleted. */
    @Column(name = "publication_id")
    private Long publicationId;

    /** Who the report is about: the user, or the author of the post. */
    @Column(name = "user_login", length = 20, nullable = false)
    private String userLogin;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 10, nullable = false)
    private Status status;

    /** The administrator who decides; null while there is nobody to give it to. */
    @Column(name = "assignee_login", length = 20)
    private String assigneeLogin;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
