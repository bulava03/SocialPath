package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Notification;
import com.socialpath.desktop.model.SentReport;
import javafx.scene.Node;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * What has become of the user's reports, posts and appeals. The lists are
 * shown on pages of their own, and on the screen of a blocked account.
 */
final class ModerationPages {

    private ModerationPages() {
    }

    static Page reports(Session session, Navigator navigator) {
        return Page.of(session, session.moderation()::reports,
                reports -> EntryCard.onPanel(reportList(reports, navigator::openUser)));
    }

    /**
     * The decisions about the user.
     * @param session the session
     * @param navigator shows the page anew after an appeal
     * @param appeal the decision to appeal against, whose form is then open, or null
     * @return the page
     */
    static Page decisions(Session session, Navigator navigator, Long appeal) {
        return Page.of(session, session.moderation()::decisions,
                decisions -> EntryCard.onPanel(DecisionList.of(decisions, session, appeal, false, navigator::reload)));
    }

    /**
     * The notifications, which are read from now on.
     * @param session the session
     * @param navigator opens what they are about
     * @param onRead runs when they have been read
     * @return the page
     */
    static Page notifications(Session session, Navigator navigator, Runnable onRead) {
        return Page.of(session, session.moderation()::notifications, latest -> {
            onRead.run();
            return EntryCard.onPanel(notificationList(latest, navigator::openDecisions, navigator::openReports));
        });
    }

    /**
     * The list of sent reports.
     * @param reports the reports
     * @param openUser opens the page of whom a report is about, or null when no pages can be opened
     * @return the list
     */
    static VBox reportList(List<SentReport> reports, Consumer<String> openUser) {
        return EntryCard.list("My reports", "What has become of the reports you have sent.",
                "You have not reported anything.", reports, report -> card(report, openUser));
    }

    private static EntryCard card(SentReport report, Consumer<String> openUser) {
        String about = (report.post() ? "A post of " : "About ") + report.name();
        EntryCard card = new EntryCard(title(about, openUser == null ? null : () -> openUser.accept(report.login())),
                report.reason(), report.createdAt());
        card.quote(report.text());
        if (report.comment() != null) {
            card.text("Your comment: " + report.comment());
        }
        card.answer(report.state(), report.closedAt() == null ? null : Ui.dateTime(report.closedAt()));
        return card;
    }

    /**
     * The list of notifications.
     * @param latest the notifications
     * @param openDecisions opens the decisions, with the form for an appeal against the given one, or null
     * @param openReports opens the sent reports
     * @return the list
     */
    static VBox notificationList(List<Notification> latest, Consumer<Long> openDecisions, Runnable openReports) {
        return EntryCard.list("Notifications", "What has happened to your posts, appeals and reports.", "Nothing yet.",
                latest, each -> card(each, openDecisions, openReports));
    }

    private static EntryCard card(Notification notification, Consumer<Long> openDecisions, Runnable openReports) {
        Runnable open = notification.decisionId() != null ? () -> openDecisions.accept(null)
                : notification.reportId() != null ? openReports : null;
        EntryCard card = new EntryCard(title(notification.text(), open), null, notification.createdAt());
        card.quote(notification.detail());
        if (notification.appealable()) {
            card.getChildren().add(Ui.button("Appeal", "soft", () -> openDecisions.accept(notification.decisionId())));
        }
        if (notification.unread()) {
            card.getStyleClass().add("unread");
        }
        return card;
    }

    private static Node title(String text, Runnable open) {
        if (open == null) {
            return Ui.label(text, "author");
        }
        var link = Ui.link(text, open);
        link.getStyleClass().add("author");
        return link;
    }
}
