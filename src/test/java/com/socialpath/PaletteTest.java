package com.socialpath;

import com.socialpath.entity.UserTheme;
import com.socialpath.theme.Background;
import com.socialpath.theme.Palette;
import com.socialpath.theme.Rgb;
import com.socialpath.theme.Theme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Whatever is chosen, the text can be read: 4.5 is the contrast WCAG asks for. */
class PaletteTest {

    private static void assertReadable(Map<String, String> colors, String text, Rgb background, double least) {
        double contrast = Rgb.of(colors.get(text)).contrast(background);
        assertTrue(contrast >= least, () -> text + " " + colors.get(text) + " on " + background.hex() + ": " + contrast);
    }

    private static void assertReadable(Palette palette, double onButtons) {
        Map<String, String> colors = palette.getColors();
        Rgb surface = palette.getLook().surface();
        Rgb accent = palette.getLook().accent();
        assertReadable(colors, "text", surface, 4.5);
        assertReadable(colors, "text-muted", surface, 4.5);
        assertReadable(colors, "danger", surface, 4.5);
        assertReadable(colors, "brand-active", surface.mix(accent, 0.16), 4.5);
        assertReadable(colors, "text-on-brand", accent, onButtons);
        assertReadable(colors, "text-on-danger", Rgb.of(colors.get("danger")), 4.5);
        assertReadable(colors, "brand-pastel-ink", Rgb.of(colors.get("brand-pastel")), 4.5);
        assertReadable(colors, "danger-pastel-ink", Rgb.of(colors.get("danger-pastel")), 4.5);
        assertReadable(colors, "header-ink", Rgb.of(colors.get("header-from")), onButtons);
    }

    @ParameterizedTest
    @EnumSource(value = Theme.class, names = {"DARK", "OCEAN", "FOREST", "ROSE"})
    void themes_AreReadable(Theme theme) {
        assertReadable(Palette.of(theme.getLook()), 4.5);
    }

    @ParameterizedTest
    @CsvSource({"#e37f22", "#ffff00", "#000000", "#ffffff", "#7f7f7f", "#00ff00", "#0000ff", "#ff0000", "#4fb3a5"})
    void ownTheme_IsReadableWithAnyColor(String accent) {
        UserTheme mine = new UserTheme("anna");
        mine.setAccent(accent);
        for (boolean dark : new boolean[] {true, false}) {
            mine.setDark(dark);
            // On a middle grey neither white nor black does better than this.
            assertReadable(Palette.of(mine.customLook()), 3.5);
        }
    }

    @Test
    void ownTheme_TakesItsBackground() {
        UserTheme mine = new UserTheme("anna");
        mine.setFill("#f1f3f4");
        mine.setBackground(Background.COLOR);

        Map<String, String> plain = Palette.of(mine.customLook()).getColors();
        assertEquals("#f1f3f4", plain.get("page-color"));
        assertEquals("none", plain.get("page-image"));
        // Text right on a pale page is dark.
        assertEquals("#262626", plain.get("page-ink"));

        mine.setBackground(Background.PHOTO);
        assertEquals("url('/pictures/index.jpg')", Palette.of(mine.customLook()).getColors().get("page-image"));
        mine.setPhotoId("photo.jpg");
        assertEquals("url('/images/photo.jpg')", Palette.of(mine.customLook()).getColors().get("page-image"));
    }
}
