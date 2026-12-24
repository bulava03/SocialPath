package com.socialpath.web.rest;

import com.socialpath.dto.response.ReactionPeople;
import com.socialpath.entity.ReactionKind;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Reactions on the site's pages: the answers are pieces of a page, the errors JSON like those of its neighbours. */
@Controller
@RequestMapping("/reactions/post/{id}")
@RequiredArgsConstructor
public class ReactionsController {

    private final ReactionService reactions;

    /**
     * Reacts to a post or comment.
     * @param me the signed-in user
     * @param id the post or comment
     * @param kind the reaction; without one, the user's own is taken back
     * @param model the model to populate
     * @return the row of reactions as it is now
     */
    @PostMapping
    public String react(@CurrentUser User me, @PathVariable Long id, @RequestParam(required = false) ReactionKind kind,
                        Model model) {
        model.addAttribute("reactions", reactions.react(me.getLogin(), id, kind));
        model.addAttribute("id", id);
        // Whoever has just reacted may; whoever took a reaction back may have left the group since.
        model.addAttribute("may", kind != null || reactions.mayReact(me.getLogin(), id));
        return "renderComment/reactions :: bar";
    }

    @GetMapping
    public String people(@PathVariable Long id, @RequestParam(required = false) Long before, Model model) {
        ReactionPeople portion = reactions.people(id, before);
        model.addAttribute("people", portion.people());
        model.addAttribute("nextBefore", portion.nextBefore());
        return "renderComment/reactions :: people";
    }
}
