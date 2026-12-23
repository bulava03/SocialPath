package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

/**
 * An appeal as the administrator who considers it sees it.
 * @param id the appeal
 * @param user who appeals
 * @param text their words
 * @param createdAt when, in UTC
 * @param decision the decision they appeal against
 * @param reports what people reported in the same case
 * @param related all other decisions about the user, newest first
 */
public record AppealView(long id, Person user, String text, LocalDateTime createdAt, DecisionView decision,
                         List<TaskView.Reported> reports, List<DecisionView> related) {
}
