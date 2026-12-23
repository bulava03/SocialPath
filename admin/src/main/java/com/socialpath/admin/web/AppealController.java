package com.socialpath.admin.web;

import com.socialpath.admin.account.Admin;
import com.socialpath.admin.review.AppealService;
import com.socialpath.admin.review.Verdict;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Appeals against other administrators' decisions. */
@Controller
public class AppealController {

    private final AppealService appeals;

    public AppealController(AppealService appeals) {
        this.appeals = appeals;
    }

    @GetMapping("/appeals")
    public String appeals(@AuthenticationPrincipal Admin me, Model model) {
        model.addAttribute("appeals", appeals.openAppeals(me.login()));
        model.addAttribute("total", appeals.countOpenAppeals(me.login()));
        return "appeals";
    }

    @PostMapping("/appeals/{id}")
    public String answer(@AuthenticationPrincipal Admin me, @PathVariable long id, @RequestParam Verdict verdict,
                         @RequestParam String conclusion, @RequestParam(required = false) List<Long> also) {
        appeals.answer(me.login(), id, verdict, conclusion, also == null ? List.of() : also);
        return "redirect:/appeals";
    }
}
