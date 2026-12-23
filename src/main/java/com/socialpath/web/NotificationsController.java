package com.socialpath.web;

import com.socialpath.dto.response.NotificationView;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

/** The page behind the bell. */
@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationsController {

    private final NotificationService notifications;
    private final ModerationPages pages;

    /**
     * The number on the bell.
     * @param unread how many notifications the user has not seen
     */
    public record Unread(int unread) {
    }

    /**
     * Shows the notifications; those shown count as read from now on.
     * @param me the signed-in user
     * @param model the model to populate
     * @return the page
     */
    @GetMapping
    public String page(@CurrentUser User me, Model model) {
        List<NotificationView> latest = notifications.of(me.getLogin());
        if (!latest.isEmpty()) {
            notifications.markRead(me.getLogin(), latest.getFirst().id());
        }
        model.addAttribute("notifications", latest);
        return pages.open(me, "user/notifications", model);
    }

    @GetMapping("/unread")
    @ResponseBody
    public Unread unread(@CurrentUser User me) {
        return new Unread(notifications.unread(me.getLogin()));
    }
}
