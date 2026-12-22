package com.socialpath.desktop.ui;

import com.socialpath.desktop.model.Themes;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThemesTest {

    private static Themes.Palette palette(boolean dark, int radius) {
        return new Themes.Palette(dark, Map.of("brand", "#f0943c"), radius, true, null, 0, 0.7);
    }

    private static Themes themes(String chosen, boolean followDevice) {
        return new Themes(chosen, followDevice, null, List.of(
                new Themes.Choice("CLASSIC", "Classic", palette(false, 16)),
                new Themes.Choice("DARK", "Dark", palette(true, 16)),
                new Themes.Choice("ROSE", "Rose", palette(false, 16))));
    }

    @Test
    void shown_IsTheChosenOne_OrAsTheDeviceIsSet() {
        assertNull(themes("CLASSIC", false).shown(true));
        assertFalse(themes("ROSE", false).shown(true).dark());
        assertTrue(themes("ROSE", true).shown(true).dark());
        assertNull(themes("ROSE", true).shown(false));
    }

    @Test
    void aThemeTheProgramDoesNotKnow_IsShownAsClassic() {
        assertNull(themes("NEON", false).shown(false));
    }

    @Test
    void css_NamesTheColorsAsTheStylesheetDoes() {
        assertEquals(".root{-sp-brand:#f0943c;}", ThemePainter.css(palette(true, 16)));
        assertTrue(ThemePainter.css(palette(true, 4)).contains(".button.primary"));
    }

    @Test
    void answerOfTheServer_IsRead() {
        Themes themes = JsonMapper.builder().build().readValue("""
                {"theme":"CUSTOM","followDevice":false,
                 "custom":{"dark":true,"accent":"#4fb3a5","background":"PHOTO","fill":"#22333b","photoId":"a.jpg",
                           "panelOpacity":92,"cornerRadius":22},
                 "themes":[{"id":"CUSTOM","label":"My theme","palette":{"dark":true,"colors":{"brand":"#4fb3a5"},
                            "radius":22,"picture":true,"photoId":"a.jpg","hue":0,"saturation":1.0}}]}
                """, Themes.class);

        assertEquals("a.jpg", themes.shown(false).photoId());
        assertEquals(92, themes.custom().panelOpacity());
    }
}
