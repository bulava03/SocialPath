package com.socialpath.admin.web;

import com.socialpath.admin.account.Admin;
import com.socialpath.admin.review.BlockPeriod;
import com.socialpath.admin.review.BlockReason;
import com.socialpath.admin.review.Decision;
import com.socialpath.admin.review.DecisionStore;
import com.socialpath.admin.review.Grounds;
import com.socialpath.admin.review.Reason;
import com.socialpath.admin.review.ReviewService;
import com.socialpath.admin.review.SiteData;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The administrators' pages: their tasks, and any user with their posts. */
@Controller
public class ReviewController {

    private static final int POSTS_SHOWN = 20;

    private final ReviewService review;
    private final DecisionStore decisions;
    private final SiteData site;

    public ReviewController(ReviewService review, DecisionStore decisions, SiteData site) {
        this.review = review;
        this.decisions = decisions;
        this.site = site;
    }

    @GetMapping("/")
    public String tasks(@AuthenticationPrincipal Admin me, Model model) {
        model.addAttribute("tasks", review.openTasks(me.login()));
        model.addAttribute("total", review.countOpenTasks(me.login()));
        return "tasks";
    }

    /**
     * Decides on a task.
     * @param me the administrator
     * @param id the task
     * @param decision the decision
     * @param reason why the post is deleted
     * @param note the same in the administrator's words
     * @param period how long to block for
     * @param blockReason why the user is blocked
     * @param blockNote the same in the administrator's words
     * @return the tasks again
     */
    @PostMapping("/tasks/{id}")
    public String decide(@AuthenticationPrincipal Admin me, @PathVariable long id, @RequestParam Decision decision,
                         @RequestParam(required = false) Reason reason, @RequestParam(required = false) String note,
                         @RequestParam(required = false) BlockPeriod period,
                         @RequestParam(required = false) BlockReason blockReason,
                         @RequestParam(required = false) String blockNote) {
        // The form has the fields of every decision; only those of the chosen one have to make sense.
        Grounds deletion = decision == Decision.DISMISS || reason == null ? null : Grounds.of(reason, note);
        Grounds block = decision == Decision.BLOCK ? Grounds.of(blockReason, blockNote) : null;
        review.decide(me.login(), id, decision, deletion, period, block);
        return "redirect:/";
    }

    /**
     * Finds a user by the whole login and shows their latest posts and the
     * decisions about them.
     * @param login the login, or null for the empty form
     * @param model the model to populate
     * @return the page
     */
    @GetMapping("/users")
    public String user(@RequestParam(required = false) String login, Model model) {
        if (login != null && !login.isBlank()) {
            model.addAttribute("login", login);
            site.person(login.strip()).ifPresent(person -> {
                model.addAttribute("person", person);
                model.addAttribute("record", review.recordOf(person.login()));
                model.addAttribute("decisions", decisions.about(person.login()));
                model.addAttribute("posts", site.latestPosts(person.login(), POSTS_SHOWN));
            });
        }
        return "user";
    }

    @PostMapping("/users/{login}/block")
    public String block(@AuthenticationPrincipal Admin me, @PathVariable String login, @RequestParam BlockPeriod period,
                        @RequestParam BlockReason blockReason, @RequestParam(required = false) String blockNote,
                        RedirectAttributes page) {
        review.block(me.login(), login, period, Grounds.of(blockReason, blockNote));
        return pageOf(login, page);
    }

    @PostMapping("/users/{login}/unblock")
    public String unblock(@AuthenticationPrincipal Admin me, @PathVariable String login, RedirectAttributes page) {
        review.unblock(me.login(), login);
        return pageOf(login, page);
    }

    @PostMapping("/users/{login}/posts/{id}/delete")
    public String deletePost(@AuthenticationPrincipal Admin me, @PathVariable String login, @PathVariable long id,
                             @RequestParam Reason reason, @RequestParam(required = false) String note,
                             RedirectAttributes page) {
        review.deletePost(me.login(), id, Grounds.of(reason, note));
        return pageOf(login, page);
    }

    @PostMapping("/users/{login}/decisions/{id}/restore")
    public String restorePost(@AuthenticationPrincipal Admin me, @PathVariable String login, @PathVariable long id,
                              RedirectAttributes page) {
        if (!review.restorePost(me.login(), login, id)) {
            page.addAttribute("notRestored", "");
        }
        return pageOf(login, page);
    }

    private static String pageOf(String login, RedirectAttributes page) {
        page.addAttribute("login", login);
        return "redirect:/users";
    }
}
