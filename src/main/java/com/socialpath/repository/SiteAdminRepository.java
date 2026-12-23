package com.socialpath.repository;

import com.socialpath.entity.SiteAdmin;
import org.springframework.data.repository.Repository;

/** The site's administrators, for reading only: see {@link SiteAdmin}. */
public interface SiteAdminRepository extends Repository<SiteAdmin, String> {

    boolean existsByLoginAndActiveTrue(String login);
}
