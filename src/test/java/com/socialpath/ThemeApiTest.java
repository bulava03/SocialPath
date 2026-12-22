package com.socialpath;

import com.socialpath.entity.UserTheme;
import com.socialpath.theme.Theme;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.net.URI;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ThemeApiTest extends ApiTestSupport {

    private UserTheme saved() {
        UserTheme theme = new UserTheme("anna");
        when(themes.findById("anna")).thenReturn(Optional.of(theme));
        return theme;
    }

    @Test
    void theme_ListsAllWithTheirColors() throws Exception {
        saved();

        mvc.perform(signedIn(get("/api/me/theme")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("CLASSIC"))
                .andExpect(jsonPath("$.themes.length()").value(6))
                .andExpect(jsonPath("$.themes[0].palette.colors['text-on-brand']").value("#ffffff"))
                .andExpect(jsonPath("$.themes[1].palette.dark").value(true))
                .andExpect(jsonPath("$.themes[5].label").value("My theme"));
        mvc.perform(get("/api/me/theme")).andExpect(status().isUnauthorized());
    }

    @Test
    void choose_SavesTheTheme() throws Exception {
        UserTheme mine = saved();

        mvc.perform(signedIn(put("/api/me/theme").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"theme\":\"FOREST\",\"followDevice\":false}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("FOREST"));

        assertEquals(Theme.FOREST, mine.getTheme());
    }

    @Test
    void ownTheme_IsTriedAndSaved() throws Exception {
        UserTheme mine = saved();
        when(images.processBackground(any())).thenReturn(new byte[] {1});

        mvc.perform(signedIn(get(URI.create("/api/me/theme/preview?dark=false&accent=%23c4447c&background=COLOR"
                        + "&fill=%23d9cbb3&panelOpacity=90&cornerRadius=8"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.colors.brand").value("#c4447c"))
                .andExpect(jsonPath("$.picture").value(false))
                .andExpect(jsonPath("$.radius").value(8));
        verify(themes, never()).save(any());

        mvc.perform(signedIn(multipart("/api/me/theme/custom")
                        .file(new MockMultipartFile("photo", "a.jpg", "image/jpeg", new byte[] {1})))
                        .param("dark", "true").param("accent", "#c4447c").param("background", "PHOTO")
                        .param("fill", "#d9cbb3").param("panelOpacity", "90").param("cornerRadius", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.theme").value("CUSTOM"));
        assertNotNull(mine.getPhotoId());
    }

    @Test
    void ownTheme_WithBadSettings_SaysWhy() throws Exception {
        saved();

        mvc.perform(signedIn(get(URI.create("/api/me/theme/preview?accent=blue&background=COLOR&fill=%23d9cbb3"
                        + "&panelOpacity=90&cornerRadius=8"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Choose a color from the palette."));
    }
}
