package com.socialpath.admin.web;

import com.socialpath.admin.account.Admin;
import com.socialpath.admin.review.AppealService;
import com.socialpath.admin.review.BlockPeriod;
import com.socialpath.admin.review.BlockReason;
import com.socialpath.admin.review.Reason;
import com.socialpath.admin.review.ReviewService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** What every page of a signed-in administrator shows. */
@ControllerAdvice(assignableTypes = {ReviewController.class, AppealController.class})
class CommonModel {

    private final ReviewService review;
    private final AppealService appeals;

    CommonModel(ReviewService review, AppealService appeals) {
        this.review = review;
        this.appeals = appeals;
    }

    @ModelAttribute
    void fill(@AuthenticationPrincipal Admin me, Model model) {
        model.addAttribute("me", me);
        model.addAttribute("periods", BlockPeriod.values());
        model.addAttribute("reasons", Reason.values());
        model.addAttribute("blockReasons", BlockReason.values());
        model.addAttribute("taskCount", review.countOpenTasks(me.login()));
        model.addAttribute("appealCount", appeals.countOpenAppeals(me.login()));
    }
}
