package com.socialpath.dto.response;

import com.socialpath.entity.Report;
import com.socialpath.service.ThreadPlace;

import java.time.LocalDateTime;
import java.util.List;

/**
 * A review task as its administrator sees it.
 * @param id the task
 * @param createdAt when the thing was first reported
 * @param user who the report is about
 * @param publication the reported post or comment, or null when the user is reported
 * @param place where it was published, or null when the user is reported
 * @param reports what people say about it, without telling who they are
 */
public record ReviewTaskView(Long id, LocalDateTime createdAt, UserSearchResult user,
                             PublicationPresentable publication, ThreadPlace place, List<Reported> reports) {

    /**
     * One report.
     * @param reason the reason as shown
     * @param comment the reporter's words, or null
     * @param createdAt when it was sent
     */
    public record Reported(String reason, String comment, LocalDateTime createdAt) {

        public static Reported from(Report report) {
            return new Reported(report.getReason().getLabel(), report.getComment(), report.getCreatedAt());
        }
    }
}
