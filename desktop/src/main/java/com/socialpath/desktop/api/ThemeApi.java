package com.socialpath.desktop.api;

import com.socialpath.desktop.model.Themes;

import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

/** The signed-in user's theme. */
public class ThemeApi {

    private static final String PATH = "/api/me/theme";

    private final ApiClient client;

    private record Chosen(String theme, boolean followDevice) {
    }

    public ThemeApi(ApiClient client) {
        this.client = client;
    }

    public Themes themes() {
        return client.get(PATH, Themes.class);
    }

    /**
     * Chooses a theme.
     * @param theme its id, or null to keep the one before
     * @param followDevice show Classic or Dark as the computer is set, instead of it
     * @return the themes as they are now
     */
    public Themes choose(String theme, boolean followDevice) {
        return client.put(PATH, new Chosen(theme, followDevice), Themes.class);
    }

    /**
     * Saves the user's own theme and chooses it.
     * @param settings its settings
     * @param photo a new background photo, or null to keep the one before
     * @return the themes as they are now
     */
    public Themes saveCustom(Themes.Custom settings, Path photo) {
        MultipartBody body = new MultipartBody().file("photo", photo);
        fields(settings).forEach(body::text);
        return client.upload(PATH + "/custom", body, Themes.class);
    }

    /**
     * The colors the user's own theme would have; saves nothing.
     * @param settings its settings
     * @return the colors
     */
    public Themes.Palette preview(Themes.Custom settings) {
        return client.get(PATH + "/preview?" + fields(settings).entrySet().stream()
                .map(field -> field.getKey() + "=" + ApiClient.encode(field.getValue()))
                .collect(Collectors.joining("&")), Themes.Palette.class);
    }

    private static Map<String, String> fields(Themes.Custom settings) {
        return Map.of("dark", String.valueOf(settings.dark()), "accent", settings.accent(),
                "background", settings.background(), "fill", settings.fill(),
                "panelOpacity", String.valueOf(settings.panelOpacity()),
                "cornerRadius", String.valueOf(settings.cornerRadius()));
    }
}
