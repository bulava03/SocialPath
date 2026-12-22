package com.socialpath.web.rest.api;

import com.socialpath.dto.api.PaletteResponse;
import com.socialpath.dto.api.ThemeRequest;
import com.socialpath.dto.api.ThemeResponse;
import com.socialpath.dto.request.CustomThemeForm;
import com.socialpath.entity.User;
import com.socialpath.security.CurrentUser;
import com.socialpath.service.ThemeService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** The signed-in user's theme. The server works the colors out, so every client shows the same ones. */
@RestController
@RequestMapping("/api/me/theme")
@RequiredArgsConstructor
public class ThemeApiController {

    private final ThemeService themeService;

    @GetMapping
    public ThemeResponse theme(@CurrentUser User me) {
        return ThemeResponse.of(themeService.of(me.getLogin()));
    }

    @PutMapping
    public ThemeResponse choose(@CurrentUser User me, @RequestBody ThemeRequest request) {
        return ThemeResponse.of(themeService.choose(me.getLogin(), request.theme(), request.followDevice()));
    }

    /**
     * Saves the user's own theme and shows it. Sent as multipart/form-data because of the photo.
     * @param me the signed-in user
     * @param form the settings
     * @param binding problems with reading them
     * @param photo a new background photo, if one was chosen
     * @return the theme as it is now
     */
    @PostMapping("/custom")
    public ThemeResponse saveCustom(@CurrentUser User me, CustomThemeForm form, BindingResult binding,
                                    @RequestParam(required = false) MultipartFile photo) throws IOException {
        requireRead(binding);
        return ThemeResponse.of(themeService.saveCustom(me.getLogin(), form, photo));
    }

    /**
     * The colors the user's own theme would have with these settings; saves nothing.
     * @param me the signed-in user
     * @param form the settings
     * @param binding problems with reading them
     * @return the colors
     */
    @GetMapping("/preview")
    public PaletteResponse preview(@CurrentUser User me, CustomThemeForm form, BindingResult binding) {
        requireRead(binding);
        return PaletteResponse.of(themeService.preview(me.getLogin(), form));
    }

    private static void requireRead(BindingResult binding) {
        if (binding.hasErrors()) {
            throw new IllegalArgumentException("These settings cannot be used.");
        }
    }
}
