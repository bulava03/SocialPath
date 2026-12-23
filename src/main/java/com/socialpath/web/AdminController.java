package com.socialpath.web;

import com.socialpath.entity.BlockPeriod;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.ModerationService;
import com.socialpath.service.ModerationService.Decision;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The pages of the site's administrators; SecurityConfig lets nobody else in.
 * Nothing here appoints administrators: only the superadmin's program does.
 */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final ModerationService moderation;
    private final HandleAvatarService handleAvatarService;

    @GetMapping("/tasks")
    public String tasks(@CurrentUser User me, Model model) {
        model.addAttribute("tasks", moderation.openTasks(me.getLogin()));
        model.addAttribute("total", moderation.countOpenTasks(me.getLogin()));
        model.addAttribute("periods", BlockPeriod.values());
        handleAvatarService.handleAvatar(me, model, false);
        return "admin/tasks";
    }

    @PostMapping("/tasks/{id}")
    public String decide(@CurrentUser User me, @PathVariable Long id, @RequestParam Decision decision,
                         @RequestParam(required = false) BlockPeriod period) {
        moderation.decide(me.getLogin(), id, decision, period);
        return "redirect:/admin/tasks";
    }

    @PostMapping("/users/{login}/block")
    public String block(@CurrentUser User me, @PathVariable String login, @RequestParam BlockPeriod period,
                        RedirectAttributes page) {
        moderation.block(me.getLogin(), login, period);
        return pageOf(login, page);
    }

    @PostMapping("/users/{login}/unblock")
    public String unblock(@CurrentUser User me, @PathVariable String login, RedirectAttributes page) {
        moderation.unblock(me.getLogin(), login);
        return pageOf(login, page);
    }

    private static String pageOf(String login, RedirectAttributes page) {
        page.addAttribute("anotherUserLogin", login);
        return "redirect:/user/anotherUserPage";
    }
}
