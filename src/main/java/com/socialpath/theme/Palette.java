package com.socialpath.theme;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Everything a page is painted with, worked out from a {@link Look}. The
 * names are those of the CSS variables in layout.css. Whatever the accent,
 * text on it and text in it can be read: the shades are chosen by contrast.
 */
public final class Palette {

    private static final Rgb RED = Rgb.of("#c9302c");
    private static final Rgb LIGHT_RED = Rgb.of("#ff8f88");

    private final Look look;
    private final Map<String, String> colors = new LinkedHashMap<>();

    private Palette(Look look) {
        this.look = look;
        accent();
        danger();
        panels();
        header();
        shapes();
        page();
    }

    public static Palette of(Look look) {
        return new Palette(look);
    }

    public Look getLook() {
        return look;
    }

    /**
     * The values by the name of their CSS variable, without the dashes.
     * @return colors, sizes and shadows
     */
    public Map<String, String> getColors() {
        return colors;
    }

    /**
     * The palette as CSS declarations, for a rule or a style attribute. All
     * values are made here from numbers, so nothing a user typed gets in.
     * @return the declarations
     */
    public String getCss() {
        return colors.entrySet().stream().map(color -> "--" + color.getKey() + ":" + color.getValue())
                .collect(Collectors.joining(";")) + ";color-scheme:" + (look.dark() ? "dark" : "light");
    }

    /**
     * The text color for a filled button.
     * @param fill the button
     * @return white, or a dark shade of the button where white is hard to read
     */
    static Rgb textOn(Rgb fill) {
        Rgb dark = fill.mix(Rgb.BLACK, 0.86);
        return Rgb.WHITE.contrast(fill) >= 4.5 || Rgb.WHITE.contrast(fill) >= dark.contrast(fill) ? Rgb.WHITE : dark;
    }

    private Rgb textOnAccent() {
        return look.onAccent() != null ? look.onAccent() : textOn(look.accent());
    }

    private Rgb ink() {
        return look.dark() ? Rgb.WHITE : Rgb.BLACK;
    }

    private void accent() {
        Rgb accent = look.accent();
        Rgb pastel = look.surface().mix(accent, 0.35);
        Rgb hover = accent.mix(Rgb.WHITE, 0.1);
        colors.put("brand", accent.hex());
        colors.put("brand-hover", hover.hex());
        colors.put("brand-active", accent.readableOn(look.surface().mix(accent, 0.16), ink()).hex());
        colors.put("brand-soft", accent.alpha(look.dark() ? 0.16 : 0.13));
        colors.put("brand-soft-hover", accent.alpha(look.dark() ? 0.32 : 0.24));
        colors.put("brand-pastel", pastel.hex());
        colors.put("brand-pastel-ink", accent.readableOn(pastel, ink()).hex());
        colors.put("text-on-brand", textOnAccent().hex());
        colors.put("glow-brand", "0 4px 14px " + accent.alpha(look.dark() ? 0.3 : 0.45));
    }

    private void danger() {
        Rgb danger = look.dark() ? LIGHT_RED : RED;
        Rgb pastel = look.surface().mix(danger, 0.3);
        colors.put("danger", danger.hex());
        colors.put("danger-hover", danger.mix(Rgb.WHITE, 0.14).hex());
        colors.put("danger-soft", danger.alpha(look.dark() ? 0.15 : 0.1));
        colors.put("danger-line", danger.alpha(look.dark() ? 0.6 : 0.35));
        colors.put("danger-pastel", pastel.hex());
        colors.put("danger-pastel-ink", danger.readableOn(pastel, ink()).hex());
        colors.put("text-on-danger", textOn(danger).hex());
        colors.put("glow-danger", "0 4px 14px " + danger.alpha(look.dark() ? 0.25 : 0.42));
    }

    private void panels() {
        boolean dark = look.dark();
        Rgb surface = look.surface();
        colors.put("text", look.text().hex());
        colors.put("text-muted", look.muted().hex());
        colors.put("surface", surface.alpha(Math.max(look.opacity() - 0.05, 0.75)));
        colors.put("surface-strong", surface.alpha(look.opacity()));
        colors.put("surface-solid", surface.hex());
        colors.put("surface-sunken", ink().alpha(dark ? 0.07 : 0.04));
        colors.put("line", ink().alpha(dark ? 0.13 : 0.08));
        colors.put("edge", Rgb.WHITE.alpha(dark ? 0.1 : 0.6));
        colors.put("field", dark ? surface.mix(Rgb.BLACK, 0.28).hex() : Rgb.WHITE.hex());
        colors.put("field-line", ink().alpha(dark ? 0.24 : 0.14));
        colors.put("field-line-hover", ink().alpha(dark ? 0.4 : 0.26));
        colors.put("ring", dark ? surface.mix(Rgb.WHITE, 0.25).hex() : Rgb.WHITE.hex());
    }

    // A light theme has a bar of its accent; a bright bar over dark pages would only dazzle.
    private void header() {
        Rgb from = look.dark() ? look.surface() : look.accent();
        Rgb to = look.dark() || textOnAccent() != Rgb.WHITE ? from : look.accent().mix(Rgb.WHITE, 0.08);
        colors.put("header-from", from.hex());
        colors.put("header-to", to.hex());
        colors.put("header-ink", (look.dark() ? look.accent().readableOn(from, Rgb.WHITE) : textOnAccent()).hex());
        colors.put("header-line", Rgb.WHITE.alpha(look.dark() ? 0.1 : 0));
    }

    private void shapes() {
        int radius = look.radius();
        colors.put("radius", radius + "px");
        colors.put("radius-sm", Math.round(radius * 0.62) + "px");
        colors.put("radius-pill", radius < 6 ? "4px" : "999px");
        Rgb shadow = look.dark() ? Rgb.BLACK : new Rgb(20, 30, 45);
        colors.put("shadow", "0 8px 28px " + shadow.alpha(look.dark() ? 0.45 : 0.18));
        colors.put("shadow-sm", "0 2px 8px " + shadow.alpha(look.dark() ? 0.35 : 0.12));
    }

    private void page() {
        Rgb fill = look.fill();
        boolean paleFill = fill != null && Rgb.WHITE.contrast(fill) < 4.5;
        colors.put("page-color", (fill != null ? fill : look.surface().mix(Rgb.BLACK, 0.4)).hex());
        colors.put("page-image", image());
        colors.put("page-filter", fill != null || look.photoId() != null ? "none"
                : "hue-rotate(" + look.hue() + "deg) saturate(" + look.saturation() + ")");
        colors.put("page-shade", fill != null ? "transparent" : look.shade());
        colors.put("page-ink", paleFill ? "#262626" : "#ffffff");
        colors.put("page-ink-shadow", paleFill ? "none" : "0 1px 3px rgba(0, 0, 0, 0.45)");
    }

    private String image() {
        if (look.fill() != null) {
            return "none";
        }
        return look.photoId() == null ? "url('/pictures/index.jpg')" : "url('/images/" + look.photoId() + "')";
    }
}
