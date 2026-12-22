package com.socialpath.web;

import com.socialpath.dto.request.CustomThemeForm;
import com.socialpath.entity.User;
import com.socialpath.entity.UserTheme;
import com.socialpath.exception.InvalidImageException;
import com.socialpath.security.CurrentSession;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.HandleAvatarService;
import com.socialpath.service.SessionService;
import com.socialpath.service.ThemeService;
import com.socialpath.theme.Background;
import com.socialpath.theme.Palette;
import com.socialpath.theme.Theme;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * The Security page's appearance tab: the themes and the user's own one. The
 * forms work as they are; script/appearance.js sends them without a reload
 * and shows the user's own theme while it is being made.
 */
@Controller
@RequestMapping("/security/appearance")
@RequiredArgsConstructor
public class AppearanceController {

    static final String TAB = "appearance";

    private final ThemeService themeService;
    private final SessionService sessionService;
    private final HandleAvatarService handleAvatarService;

    /**
     * A theme in the list.
     * @param id its name in the form
     * @param label its name on the page
     * @param css its colors, for the small picture of it
     */
    public record Choice(Theme id, String label, String css) {
    }

    @GetMapping
    public String appearanceTab(@CurrentUser User user,
                                @RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId, Model model) {
        return page(user, sessionId, themeService.of(user.getLogin()), model);
    }

    @PostMapping("/theme")
    public String choose(@CurrentUser User user, @RequestParam(required = false) Theme theme,
                         @RequestParam(defaultValue = "false") boolean followDevice) {
        themeService.choose(user.getLogin(), theme, followDevice);
        return "redirect:/security/" + TAB;
    }

    /**
     * Saves the user's own theme.
     * @param user the signed-in user
     * @param sessionId the session the request was made with
     * @param form the settings
     * @param binding problems with reading them
     * @param photo a new background photo, if one was chosen
     * @param model the model for showing the page again with an error
     * @return a redirect to the tab, or the tab with an error
     */
    @PostMapping("/custom")
    public String saveCustom(@CurrentUser User user, @RequestAttribute(CurrentSession.ATTRIBUTE) String sessionId,
                             CustomThemeForm form, BindingResult binding,
                             @RequestParam(required = false) MultipartFile photo, Model model) throws IOException {
        try {
            if (binding.hasErrors()) {
                throw new IllegalArgumentException("These settings cannot be used.");
            }
            themeService.saveCustom(user.getLogin(), form, photo);
            return "redirect:/security/" + TAB + "?saved";
        } catch (IllegalArgumentException | InvalidImageException e) {
            model.addAttribute("errorText", e.getMessage());
            return page(user, sessionId, themeService.of(user.getLogin()), model);
        }
    }

    /**
     * The colors the user's own theme would have.
     * @param user the signed-in user
     * @param form the settings, not saved
     * @param binding problems with reading them
     * @return CSS declarations, or 400 when the settings cannot be used
     */
    @GetMapping("/preview")
    public ResponseEntity<String> preview(@CurrentUser User user, CustomThemeForm form, BindingResult binding) {
        try {
            if (binding.hasErrors()) {
                return ResponseEntity.badRequest().build();
            }
            return ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN)
                    .body(themeService.preview(user.getLogin(), form).getCss());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    private String page(User user, String sessionId, UserTheme mine, Model model) {
        handleAvatarService.handleAvatar(user, model, false);
        List<Choice> choices = Arrays.stream(Theme.values())
                .map(theme -> new Choice(theme, theme.getLabel(), pictureCss(theme, mine)))
                .toList();
        model.addAttribute("tab", TAB);
        model.addAttribute("sessions", sessionService.list(user.getLogin(), sessionId));
        model.addAttribute("themes", choices);
        model.addAttribute("mine", mine);
        model.addAttribute("customShown", mine.getTheme() == Theme.CUSTOM && !mine.isFollowDevice());
        model.addAttribute("backgrounds", Background.values());
        return "user/security";
    }

    // Classic is painted by layout.css, where its header has kept the white text of the original design.
    private static String pictureCss(Theme theme, UserTheme mine) {
        String css = Palette.of(mine.lookOf(theme)).getCss();
        return theme == Theme.CLASSIC ? css + ";--header-ink:#ffffff" : css;
    }
}
