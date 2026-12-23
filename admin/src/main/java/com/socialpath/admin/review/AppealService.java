package com.socialpath.admin.review;

import com.socialpath.admin.log.ActionLog;
import com.socialpath.admin.review.NotificationStore.Kind;
import org.bson.Document;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

/**
 * Considering appeals. An appeal is about one decision, which is final once
 * two appeals have been rejected, each by another administrator. But whoever
 * considers it sees the whole chain it belongs to, and may overturn other
 * mistaken decisions of it at the same time.
 */
@Service
public class AppealService {

    private static final int APPEALS_SHOWN = 20;
    private static final int CONCLUSION_LENGTH = 1000;

    private final DecisionStore decisions;
    private final TaskStore tasks;
    private final SiteData site;
    private final NotificationStore notifications;
    private final ActionLog log;
    private final Clock clock;

    public AppealService(DecisionStore decisions, TaskStore tasks, SiteData site, NotificationStore notifications,
                         ActionLog log, Clock clock) {
        this.clock = clock;
        this.notifications = notifications;
        this.log = log;
        this.decisions = decisions;
        this.tasks = tasks;
        this.site = site;
    }

    /**
     * The oldest open appeals of an administrator.
     * @param admin their login
     * @return up to 20 appeals
     */
    public List<AppealView> openAppeals(String admin) {
        return decisions.openOf(admin, APPEALS_SHOWN).stream().map(this::view).toList();
    }

    private AppealView view(DecisionStore.Appeal appeal) {
        List<DecisionView> all = decisions.about(appeal.userLogin());
        DecisionView subject = all.stream().filter(each -> each.id() == appeal.decisionId()).findFirst().orElseThrow();
        return new AppealView(appeal.id(), site.person(appeal.userLogin()).orElseThrow(), appeal.instance(), appeal.text(),
                appeal.createdAt(), subject, appeal.taskId() == null ? List.of() : tasks.reportsOf(appeal.taskId()),
                all.stream().filter(each -> each != subject).toList(),
                UserRecord.of(all, LocalDateTime.now(clock)));
    }

    public long countOpenAppeals(String admin) {
        return decisions.countOpenOf(admin);
    }

    /**
     * Answers an appeal. The decision may be over long ago: then the answer
     * is all there is to give. Otherwise a mistaken block is lifted, and a
     * deleted post put back.
     * @param admin the administrator, who must have the appeal
     * @param id the appeal
     * @param verdict whether the decision was right
     * @param conclusion why; the user reads it
     * @param alsoMistaken other decisions of the chain to be overturned; those
     *        of the administrator's own are left for somebody else
     */
    @Transactional
    public void answer(String admin, long id, Verdict verdict, String conclusion, Collection<Long> alsoMistaken) {
        DecisionStore.Appeal appeal = decisions.lockOpen(id).filter(open -> admin.equals(open.assigneeLogin()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "The appeal is no longer yours"));
        String words = conclusion.strip();
        if (words.isEmpty() || words.length() > CONCLUSION_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A conclusion of up to 1000 characters is needed");
        }
        List<DecisionView> all = decisions.about(appeal.userLogin());
        String decidedBy = all.stream().filter(each -> each.id() == appeal.decisionId()).findFirst()
                .map(DecisionView::admin).orElse(null);
        Document entry = new Document("user", appeal.userLogin()).append("appeal", id)
                .append("decision", appeal.decisionId()).append("decidedBy", decidedBy).append("instance", appeal.instance())
                .append("text", appeal.text()).append("conclusion", words);
        decisions.close(id, verdict, words);
        if (verdict == Verdict.UPHELD) {
            notifications.aboutDecision(appeal.userLogin(), Kind.APPEAL_REJECTED, appeal.decisionId());
            log.action(admin, "UPHOLD", entry);
            return;
        }
        List<Long> others = all.stream()
                .filter(each -> alsoMistaken.contains(each.id()) && each.id() != appeal.decisionId())
                .filter(each -> each.isOpenWith(appeal.decisionId()) && !admin.equals(each.admin())).map(DecisionView::id).toList();
        decisions.overturn(appeal.decisionId(), appeal.userLogin(), id);
        notifications.aboutDecision(appeal.userLogin(), Kind.APPEAL_ACCEPTED, appeal.decisionId());
        others.forEach(each -> {
            decisions.overturn(each, appeal.userLogin(), id);
            notifications.aboutDecision(appeal.userLogin(), Kind.FOUND_MISTAKEN, each);
        });
        List<Long> mistaken = Stream.concat(Stream.of(appeal.decisionId()), others.stream()).toList();
        log.action(admin, "OVERTURN", entry.append("alsoMistaken", others)
                .append("restoredPosts", decisions.restorePosts(mistaken)));
    }
}
