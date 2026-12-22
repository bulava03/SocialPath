package com.socialpath.entity;

import com.socialpath.theme.Background;
import com.socialpath.theme.Look;
import com.socialpath.theme.Rgb;
import com.socialpath.theme.Theme;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * How the site looks to a user, one row per user. Kept apart from
 * {@link User}, which is loaded for every author and friend on a page: only
 * the viewer's own theme is ever needed.
 */
@Data
@Entity
@Table(name = "user_themes")
@NoArgsConstructor
public class UserTheme {

    @Id
    @Column(name = "user_login", length = 20, nullable = false)
    private String userLogin;

    @Enumerated(EnumType.STRING)
    @Column(name = "theme", length = 10, nullable = false)
    private Theme theme = Theme.CLASSIC;

    /** Classic or Dark, as the device is set, instead of the theme. */
    @Column(name = "follow_device", nullable = false)
    private boolean followDevice;

    // The user's own theme, kept while another one is chosen.

    @Column(name = "dark", nullable = false)
    private boolean dark = true;

    @Column(name = "accent", length = 7, nullable = false, columnDefinition = "char(7)")
    private String accent = "#4fb3a5";

    @Enumerated(EnumType.STRING)
    @Column(name = "background", length = 10, nullable = false)
    private Background background = Background.PICTURE;

    /** The page's color, with the COLOR background. */
    @Column(name = "fill", length = 7, nullable = false, columnDefinition = "char(7)")
    private String fill = "#22333b";

    /** The page's picture, with the PHOTO background; null until one is uploaded. */
    @Column(name = "photo_id", length = 64)
    private String photoId;

    /** How solid the panels are, in percent. */
    @Column(name = "panel_opacity", nullable = false)
    private byte panelOpacity = 92;

    /** How round the corners are, in pixels. */
    @Column(name = "corner_radius", nullable = false)
    private byte cornerRadius = 22;

    public UserTheme(String userLogin) {
        this.userLogin = userLogin;
    }

    /**
     * What the user's own theme is made of: the panels and text of Classic
     * or Dark, with everything else as chosen.
     * @return its choices
     */
    public Look customLook() {
        Look base = (dark ? Theme.DARK : Theme.CLASSIC).getLook();
        boolean plain = background == Background.COLOR;
        String photo = background == Background.PHOTO ? photoId : null;
        String shade = dark ? "rgba(12, 15, 20, 0.72)" : base.shade();
        return new Look(dark, Rgb.of(accent), null, base.surface(), base.text(), base.muted(), shade, base.hue(),
                base.saturation(), plain ? Rgb.of(fill) : null, photo, panelOpacity / 100.0, cornerRadius);
    }

    /**
     * What a theme is made of for this user.
     * @param chosen any theme
     * @return its choices
     */
    public Look lookOf(Theme chosen) {
        return chosen == Theme.CUSTOM ? customLook() : chosen.getLook();
    }
}
