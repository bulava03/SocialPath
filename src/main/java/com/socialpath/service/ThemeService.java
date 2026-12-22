package com.socialpath.service;

import com.socialpath.dto.request.CustomThemeForm;
import com.socialpath.entity.UserTheme;
import com.socialpath.media.AvatarImageProcessor;
import com.socialpath.repository.UserThemeRepository;
import com.socialpath.theme.Background;
import com.socialpath.theme.Palette;
import com.socialpath.theme.Theme;
import com.socialpath.validation.ValidationResult;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

/** Each user's theme, shared by the website and the API. */
@Service
@RequiredArgsConstructor
public class ThemeService {

    private final UserThemeRepository themes;
    private final FileStorageService files;
    private final AvatarImageProcessor images;
    private final Validator validator;

    public UserTheme of(String login) {
        return themes.findById(login).orElseGet(() -> new UserTheme(login));
    }

    /**
     * Chooses a theme.
     * @param login whose theme it is
     * @param theme the theme, or null to keep the one before
     * @param followDevice show Classic or Dark as the device is set, instead of it
     * @return the saved choice
     */
    public UserTheme choose(String login, Theme theme, boolean followDevice) {
        UserTheme mine = of(login);
        if (theme != null) {
            mine.setTheme(theme);
        }
        mine.setFollowDevice(followDevice);
        return themes.save(mine);
    }

    /**
     * Saves the user's own theme and shows it.
     * @param login whose theme it is
     * @param form the settings
     * @param photo a new background photo, or null to keep the one before
     * @return the saved theme
     * @throws IllegalArgumentException with a message for the form when it cannot be accepted
     * @throws com.socialpath.exception.InvalidImageException when the photo is not a usable picture
     */
    public UserTheme saveCustom(String login, CustomThemeForm form, MultipartFile photo) throws IOException {
        requireValid(form);
        UserTheme mine = form.applyTo(of(login));
        boolean newPhoto = photo != null && !photo.isEmpty();
        if (mine.getBackground() == Background.PHOTO && !newPhoto && mine.getPhotoId() == null) {
            throw new IllegalArgumentException("Choose a photo for the background.");
        }
        String before = mine.getPhotoId();
        if (newPhoto) {
            String id = UUID.randomUUID() + ".jpg";
            files.storeFile(id, images.processBackground(photo));
            mine.setPhotoId(id);
        }
        mine.setTheme(Theme.CUSTOM);
        mine.setFollowDevice(false);
        UserTheme saved = themes.save(mine);
        if (newPhoto) {
            files.deleteFileById(before);
        }
        return saved;
    }

    /**
     * How the user's own theme would look with other settings; saves nothing.
     * @param login whose theme it is
     * @param form the settings
     * @return the palette
     */
    public Palette preview(String login, CustomThemeForm form) {
        requireValid(form);
        // The saved entity must not change: this is a copy with the photo only.
        UserTheme tried = form.applyTo(new UserTheme(login));
        tried.setPhotoId(of(login).getPhotoId());
        return Palette.of(tried.customLook());
    }

    private void requireValid(CustomThemeForm form) {
        ValidationResult validation = ValidationResult.of(validator.validate(form));
        if (!validation.isSuccess()) {
            throw new IllegalArgumentException(validation.getMessage());
        }
    }
}
