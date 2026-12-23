package com.socialpath.web;

import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** The page where users follow the reports they have sent. */
@Controller
@RequiredArgsConstructor
public class MyReportsController {

    private final ReportService reports;
    private final HandleAvatarService handleAvatarService;

    @GetMapping("/reports")
    public String page(@CurrentUser User me, Model model) {
        model.addAttribute("reports", reports.of(me.getLogin()));
        handleAvatarService.handleAvatar(me, model, false);
        return "user/reports";
    }
}
