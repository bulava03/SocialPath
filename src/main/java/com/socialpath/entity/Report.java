package com.socialpath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;

/** One user's report; all reports of the same thing share a task. */
@Getter
@Entity
@Immutable
@Table(name = "reports")
public class Report {

    /** What the reporter chose. */
    @Getter
    @RequiredArgsConstructor
    public enum Reason {
        /** Advertising and the like. */
        SPAM("Spam"),
        /** Insults or threats. */
        ABUSE("Insults or threats"),
        /** Violence, nudity and other content that does not belong here. */
        INAPPROPRIATE("Inappropriate content"),
        /** Someone presents themselves as another person. */
        IMPERSONATION("Pretends to be someone else"),
        /** Anything else, told in the comment. */
        OTHER("Something else");

        private final String label;
    }

    @Id
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "reporter_login", length = 20, nullable = false)
    private String reporterLogin;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", length = 15, nullable = false)
    private Reason reason;

    @Column(name = "comment", length = 500)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
