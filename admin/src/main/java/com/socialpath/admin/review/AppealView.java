package com.socialpath.admin.review;

import java.time.LocalDateTime;
import java.util.List;

/**
 * An appeal as the administrator who considers it sees it.
 * @param id the appeal
 * @param user who appeals
 * @param instance 2, or 3 for the last one, whose answer is final
 * @param text their words
 * @param createdAt when, in UTC
 * @param decision the decision they appeal against
 * @param reports what people reported in the same case
 * @param related all other decisions about the user, newest first
 * @param record how often the user has been punished, this decision included
 */
public record AppealView(long id, Person user, int instance, String text, LocalDateTime createdAt, DecisionView decision,
                         List<TaskView.Reported> reports, List<DecisionView> related,
                         UserRecord record) {
}
