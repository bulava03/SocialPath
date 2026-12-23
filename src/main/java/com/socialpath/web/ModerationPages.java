package com.socialpath.web;

import com.socialpath.dto.response.BlockView;
import com.socialpath.entity.User;
import com.socialpath.service.DecisionService;
import com.socialpath.service.HandleAvatarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** What the pages open to a user with a blocked account have in common. */
@Component
@RequiredArgsConstructor
class ModerationPages {

    /** The only screen left once a block without an end is final. */
    static final String FINAL = "user/blocked";

    private final DecisionService decisions;
    private final HandleAvatarService handleAvatarService;

    /**
     * Prepares the header, which has less in it while the account is blocked.
     * @param me the signed-in user
     * @param view the page wanted
     * @param model the model to populate
     * @return the page, or the screen with the last word instead
     */
    String open(User me, String view, Model model) {
        BlockView block = decisions.blockOf(me);
        model.addAttribute("block", block);
        handleAvatarService.handleAvatar(me, model, false);
        return block != null && block.isLastWord() ? FINAL : view;
    }
}
