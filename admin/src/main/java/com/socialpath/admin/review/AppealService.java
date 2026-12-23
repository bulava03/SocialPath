package com.socialpath.admin.review;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Considering appeals. An appeal is about one decision, but the
 * administrator sees the whole chain it belongs to, and may overturn other
 * mistaken decisions of it at the same time.
 */
@Service
public class AppealService {

    private static final int APPEALS_SHOWN = 20;
    private static final int CONCLUSION_LENGTH = 1000;

    private final DecisionStore decisions;
    private final TaskStore tasks;
    private final SiteData site;

    public AppealService(DecisionStore decisions, TaskStore tasks, SiteData site) {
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
        return new AppealView(appeal.id(), site.person(appeal.userLogin()).orElseThrow(), appeal.text(),
                appeal.createdAt(), subject, appeal.taskId() == null ? List.of() : tasks.reportsOf(appeal.taskId()),
                all.stream().filter(each -> each != subject).toList());
    }

    public long countOpenAppeals(String admin) {
        return decisions.countOpenOf(admin);
    }

    /**
     * Answers an appeal. The decision may be over long ago: then the answer
     * is all there is to give.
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
        decisions.close(id, verdict, words);
        if (verdict == Verdict.UPHELD) {
            return;
        }
        decisions.overturn(appeal.decisionId(), appeal.userLogin(), id);
        Set<Long> others = decisions.about(appeal.userLogin()).stream()
                .filter(each -> !admin.equals(each.admin())).map(DecisionView::id).collect(Collectors.toSet());
        alsoMistaken.stream().filter(others::contains)
                .forEach(each -> decisions.overturn(each, appeal.userLogin(), id));
    }
}
