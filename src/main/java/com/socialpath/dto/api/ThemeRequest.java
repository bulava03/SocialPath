package com.socialpath.dto.api;

import com.socialpath.theme.Theme;

/**
 * Choosing a theme.
 * @param theme the theme, or null to keep the one before
 * @param followDevice show CLASSIC or DARK as the device is set, instead of it
 */
public record ThemeRequest(Theme theme, boolean followDevice) {
}
