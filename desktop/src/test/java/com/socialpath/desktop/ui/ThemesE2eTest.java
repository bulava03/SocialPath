package com.socialpath.desktop.ui;

import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ThemesE2eTest extends EndToEndTest {

    private static final String DARK = "#f0943c";
    private static final String OWN = "#4fb3a5";
    private static final String VIOLET = "#7a62c9";

    private static void appearance(Program program) {
        program.menu("Security");
        program.click("Appearance");
        program.sees("Same as my device");
    }

    private static void hasBrand(Program program, String color) {
        for (int i = 0; i < 100 && !Objects.equals(color, program.themeColor("brand")); i++) {
            Part.await("the program", () -> true);
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
        assertEquals(color, program.themeColor("brand"));
    }

    @Test
    void aTheme_IsAppliedAtOnce_AndIsThereOnTheNextStart() {
        Someone anna = someone();
        Program first = program(anna);
        appearance(first);
        assertNull(first.themeColor("brand"));
        first.click("Dark");
        hasBrand(first, DARK);
        close(first);

        Program second = program(anna);
        second.sees(anna.name());
        hasBrand(second, DARK);
        // The sign-in screen belongs to nobody yet.
        second.menu("Log out");
        second.sees("Welcome back");
        hasBrand(second, null);
    }

    @Test
    void theOwnTheme_IsShownWhileItIsMade_AndKeptOnlyWhenSaved() {
        Someone anna = someone();
        Program program = program(anna);
        appearance(program);
        program.click("My theme");
        program.sees("Make it yours");
        hasBrand(program, OWN);

        program.click("Violet");
        hasBrand(program, VIOLET);
        program.click("Undo changes");
        hasBrand(program, OWN);
        program.click("Violet");
        hasBrand(program, VIOLET);
        program.menu("My page");
        hasBrand(program, OWN);

        appearance(program);
        program.click("Violet");
        program.click("Save my theme");
        program.sees("Your theme has been saved.");
        program.menu("My page");
        program.sees("No posts yet.");
        hasBrand(program, VIOLET);

        // Another theme does not erase it.
        appearance(program);
        program.click("Rose");
        hasBrand(program, "#b83260");
        program.click("My theme");
        hasBrand(program, VIOLET);
    }

    @Test
    void theOwnTheme_TakesAPhoto() throws IOException {
        File photo = photo(Color.CRIMSON);
        Someone anna = someone();
        Program first = program(anna);
        appearance(first);
        first.click("My theme");
        first.click("My photo");
        first.click("Save my theme");
        first.sees("Choose a photo for the background.");
        first.use(OwnThemeForm.class, form -> form.usePhoto(photo.toPath()));
        first.hasBackground(Color.CRIMSON);
        first.click("Save my theme");
        first.sees("Your theme has been saved.");
        close(first);

        Program second = program(anna);
        second.sees(anna.name());
        second.hasBackground(Color.CRIMSON);
    }

    @Test
    void theProgram_FollowsTheDevice_AndTheThemeChosenBeforeComesBack() {
        Program program = program(someone());
        appearance(program);
        program.click("Rose");
        hasBrand(program, "#b83260");

        program.click("Same as my device");
        hasBrand(program, null);
        program.setDevice(true);
        hasBrand(program, DARK);
        program.setDevice(false);
        hasBrand(program, null);

        program.click("Same as my device");
        hasBrand(program, "#b83260");
        program.setDevice(true);
        program.menu("My page");
        program.sees("No posts yet.");
        hasBrand(program, "#b83260");
    }
}
