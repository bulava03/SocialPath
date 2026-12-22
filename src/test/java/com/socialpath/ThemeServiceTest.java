package com.socialpath;

import com.socialpath.dto.request.CustomThemeForm;
import com.socialpath.entity.UserTheme;
import com.socialpath.exception.InvalidImageException;
import com.socialpath.media.AvatarImageProcessor;
import com.socialpath.repository.UserThemeRepository;
import com.socialpath.service.FileStorageService;
import com.socialpath.service.ThemeService;
import com.socialpath.theme.Background;
import com.socialpath.theme.Theme;
import jakarta.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ThemeServiceTest {

    private static final MockMultipartFile PHOTO = new MockMultipartFile("photo", new byte[] {1});

    private UserThemeRepository themes;
    private FileStorageService files;
    private AvatarImageProcessor images;
    private ThemeService service;
    private final UserTheme saved = new UserTheme("anna");

    @BeforeEach
    void setUp() {
        themes = mock(UserThemeRepository.class);
        files = mock(FileStorageService.class);
        images = mock(AvatarImageProcessor.class);
        when(themes.findById("anna")).thenReturn(Optional.of(saved));
        when(themes.save(any())).thenAnswer(call -> call.getArgument(0));
        service = new ThemeService(themes, files, images, Validation.buildDefaultValidatorFactory().getValidator());
    }

    private static CustomThemeForm form(Background background) {
        CustomThemeForm form = new CustomThemeForm();
        form.setAccent("#c4447c");
        form.setFill("#d9cbb3");
        form.setBackground(background);
        form.setPanelOpacity(80);
        form.setCornerRadius(4);
        return form;
    }

    @Test
    void choose_KeepsTheOwnThemesSettings() {
        saved.setAccent("#c4447c");

        service.choose("anna", Theme.DARK, false);

        assertEquals(Theme.DARK, saved.getTheme());
        assertEquals("#c4447c", saved.getAccent());
    }

    @Test
    void followingTheDevice_KeepsTheThemeForLater() {
        saved.setTheme(Theme.ROSE);

        service.choose("anna", null, true);
        service.choose("anna", null, false);

        assertEquals(Theme.ROSE, saved.getTheme());
        assertFalse(saved.isFollowDevice());
    }

    @Test
    void saveCustom_ShowsItAndReplacesThePhoto() throws IOException {
        saved.setPhotoId("old.jpg");
        saved.setFollowDevice(true);
        when(images.processBackground(PHOTO)).thenReturn(new byte[] {2});

        service.saveCustom("anna", form(Background.PHOTO), PHOTO);

        assertEquals(Theme.CUSTOM, saved.getTheme());
        assertFalse(saved.isFollowDevice());
        assertEquals(80, saved.getPanelOpacity());
        verify(files).storeFile(saved.getPhotoId(), new byte[] {2});
        verify(files).deleteFileById("old.jpg");
    }

    @Test
    void saveCustom_WithABadPhoto_ChangesNothing() throws IOException {
        saved.setPhotoId("old.jpg");
        when(images.processBackground(PHOTO)).thenThrow(new InvalidImageException("damaged"));

        assertThrows(InvalidImageException.class, () -> service.saveCustom("anna", form(Background.PHOTO), PHOTO));

        verify(themes, never()).save(any());
        verify(files, never()).deleteFileById(any());
    }

    @Test
    void saveCustom_RefusesWhatThePageCannotSend() {
        CustomThemeForm noPhoto = form(Background.PHOTO);
        CustomThemeForm script = form(Background.COLOR);
        script.setAccent("red;}");
        CustomThemeForm glass = form(Background.COLOR);
        glass.setPanelOpacity(10);

        for (CustomThemeForm refused : new CustomThemeForm[] {noPhoto, script, glass}) {
            assertThrows(IllegalArgumentException.class, () -> service.saveCustom("anna", refused, null));
        }
        verify(themes, never()).save(any());
    }

    @Test
    void preview_LeavesTheSavedThemeAlone() {
        saved.setPhotoId("mine.jpg");

        String css = service.preview("anna", form(Background.PHOTO)).getCss();

        assertEquals("#4fb3a5", saved.getAccent());
        assertEquals(true, css.contains("--brand:#c4447c") && css.contains("url('/images/mine.jpg')"));
    }
}
