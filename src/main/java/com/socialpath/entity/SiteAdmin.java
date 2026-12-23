package com.socialpath.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/**
 * An administrator of the site, not to be confused with the admins of a
 * group. The site only reads them: they are appointed and removed by the
 * superadmin's program, which works on the database directly.
 */
@Getter
@Entity
@Immutable
@Table(name = "site_admins")
public class SiteAdmin {

    @Id
    @Column(name = "login", length = 20, nullable = false)
    private String login;

    /** Computed by the database: never removed, or appointed again since. */
    @Column(name = "active", nullable = false)
    private boolean active;
}
