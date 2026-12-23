package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.SentReport;

/** The reports the user has sent, and the decisions about them. */
final class ModerationPages {

    private ModerationPages() {
    }

    static Page reports(Session session, Navigator navigator) {
        return Page.of(session, session.moderation()::reports, reports -> EntryCard.onPanel(EntryCard.list("My reports",
                "What has become of the reports you have sent.", "You have not reported anything.", reports,
                report -> card(report, navigator))));
    }

    private static EntryCard card(SentReport report, Navigator navigator) {
        var about = Ui.link((report.post() ? "A post of " : "About ") + report.name(),
                () -> navigator.openUser(report.login()));
        about.getStyleClass().add("author");
        EntryCard card = new EntryCard(about, report.reason(), report.createdAt());
        card.quote(report.text());
        if (report.comment() != null) {
            card.text("Your comment: " + report.comment());
        }
        card.answer(report.state(), report.closedAt() == null ? null : Ui.dateTime(report.closedAt()));
        return card;
    }

    static Page decisions(Session session, Navigator navigator) {
        return Page.of(session, session.moderation()::decisions, decisions -> EntryCard.onPanel(DecisionList.of(
                decisions, session.moderation(), session::run, navigator::reload)));
    }
}
