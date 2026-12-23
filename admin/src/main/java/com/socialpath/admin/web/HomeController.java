package com.socialpath.admin.web;

import com.socialpath.admin.account.Admin;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String home(@AuthenticationPrincipal Admin me, Model model) {
        model.addAttribute("me", me);
        return "home";
    }
}
