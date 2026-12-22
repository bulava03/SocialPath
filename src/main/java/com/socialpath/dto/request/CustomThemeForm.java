package com.socialpath.dto.request;

import com.socialpath.entity.UserTheme;
import com.socialpath.theme.Background;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** The settings of a user's own theme, without the photo itself. */
@Data
public class CustomThemeForm {

    private static final String COLOR = "^#[0-9a-fA-F]{6}$";
    private static final String BAD_COLOR = "Choose a color from the palette.";

    private boolean dark;

    @NotNull(message = BAD_COLOR)
    @Pattern(regexp = COLOR, message = BAD_COLOR)
    private String accent;

    @NotNull(message = "Choose a background.")
    private Background background;

    @NotNull(message = BAD_COLOR)
    @Pattern(regexp = COLOR, message = BAD_COLOR)
    private String fill;

    /** Below 75% text gets hard to read over a bright photo. */
    @Min(value = 75, message = "Panels must be at least 75% solid.")
    @Max(value = 100, message = "Panels cannot be more than 100% solid.")
    private int panelOpacity;

    @Min(value = 0, message = "Corners can be from 0 to 28 pixels round.")
    @Max(value = 28, message = "Corners can be from 0 to 28 pixels round.")
    private int cornerRadius;

    /**
     * Puts the settings into a user's theme; the photo stays as it is.
     * @param theme the theme to change
     * @return the same theme
     */
    public UserTheme applyTo(UserTheme theme) {
        theme.setDark(dark);
        theme.setAccent(accent);
        theme.setBackground(background);
        theme.setFill(fill);
        theme.setPanelOpacity((byte) panelOpacity);
        theme.setCornerRadius((byte) cornerRadius);
        return theme;
    }
}
