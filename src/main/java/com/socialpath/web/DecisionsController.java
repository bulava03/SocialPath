package com.socialpath.web;

import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.DecisionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The administrators' decisions about the user, with appeals. For a user with
 * a blocked account this is where every page of the site leads.
 */
@Controller
@RequestMapping("/decisions")
@RequiredArgsConstructor
public class DecisionsController {

    private final DecisionService decisions;
    private final ModerationPages pages;

    /**
     * Shows the decisions.
     * @param me the signed-in user
     * @param appeal the decision to appeal against, whose form is then open, or null
     * @param model the model to populate
     * @return the page
     */
    @GetMapping
    public String page(@CurrentUser User me, @RequestParam(required = false) Long appeal, Model model) {
        model.addAttribute("openId", appeal);
        model.addAttribute("decisions", decisions.about(me.getLogin()));
        return pages.open(me, "user/decisions", model);
    }

    /**
     * Sends an appeal.
     * @param me the signed-in user
     * @param id the decision
     * @param text the appeal
     * @param model the model for showing the page again with an error
     * @return the page
     */
    @PostMapping("/{id}/appeal")
    public String appeal(@CurrentUser User me, @PathVariable long id, @RequestParam String text, Model model) {
        try {
            decisions.appeal(me, id, text);
        } catch (IllegalArgumentException e) {
            model.addAttribute("errorText", e.getMessage());
            model.addAttribute("failedId", id);
            model.addAttribute("failedText", text);
            return page(me, id, model);
        }
        return "redirect:/decisions";
    }
}
