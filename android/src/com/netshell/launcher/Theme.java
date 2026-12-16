package com.netshell.launcher;

import android.graphics.Color;

import java.util.Locale;

/**
 * NetShell's colour theme, ported from NetShell's theme.js: the same 128 palette colours (16
 * colour families, each in 8 tones) and the same derived colours. One picked colour makes the whole
 * theme: it is the accent, and a deeper version of it is the secondary that gradients turn towards.
 * The backdrop stays black.
 */
final class Theme {

    static final String DEFAULT_PALETTE = "#38bdf8";

    /** 16 colour families, each in 8 tones from pale to deep. */
    static final String[] PALETTES = {
            "#db94a0", "#de7284", "#e44e67", "#ea2a4a", "#df1637", "#c31331", "#a5132b", "#871226",
            "#dc9d93", "#e07f70", "#e7604b", "#ed4126", "#e22e12", "#c62810", "#a72410", "#892010",
            "#ddae92", "#e2996e", "#ea8348", "#f16e22", "#e65e0f", "#c9520d", "#aa470d", "#8b3c0e",
            "#ddbf92", "#e2b46e", "#eaa948", "#f19e22", "#e6900f", "#c97e0d", "#aa6b0d", "#8b590e",
            "#dccd93", "#e0ca70", "#e7c84b", "#edc626", "#e2b912", "#c6a210", "#a78910", "#897110",
            "#d0d996", "#cedc75", "#cee151", "#cde52e", "#c0da1b", "#a8bf18", "#8fa116", "#758415",
            "#b1d699", "#9fd879", "#8cdb57", "#79de35", "#69d322", "#5cb81e", "#4f9c1c", "#428019",
            "#9ad5b3", "#7bd5a1", "#5bd78f", "#3ad97c", "#27ce6d", "#22b45f", "#1f9852", "#1c7d44",
            "#9ad6ce", "#7ad6ca", "#59d9c8", "#38dcc6", "#25d0b9", "#20b6a2", "#1d9a8a", "#1b7e71",
            "#96ced9", "#75cbdc", "#51c9e1", "#2ec7e5", "#1bbada", "#18a3bf", "#168aa1", "#157184",
            "#95bdda", "#38bdf8", "#50a5e2", "#2c99e8", "#188bdc", "#1579c1", "#1568a3", "#145685",
            "#94aadb", "#7293de", "#4e7be4", "#2a63ea", "#1652df", "#1348c3", "#133fa5", "#123587",
            "#a098d7", "#8578d9", "#6755dd", "#4a33e1", "#3820d5", "#311cba", "#2b1a9e", "#261881",
            "#bd9ad6", "#b07ad6", "#a459d9", "#9738dc", "#8925d0", "#7820b6", "#661d9a", "#551b7e",
            "#d39cd3", "#d37dd3", "#d55dd5", "#d63dd6", "#ca2bca", "#b125b1", "#962296", "#7b1e7b",
            "#b0b6bf", "#9ca6b4", "#8896aa", "#75869f", "#647790", "#58687e", "#4c596c", "#404a59",
    };

    private static final double LIGHTEST = 0.72;
    private static final double FILL_LUMINANCE = 0.16;
    private static final double[] FILL_DROPS = {0, 0.04, 0.08, 0.13, 0.19, 0.27};

    final String palette;
    final int accent;
    final int secondary;
    final int accentLine;
    final int accentGlow;
    final int accentSoft;
    final int accentInk;
    final int accentFill;
    final int[] shades;
    final int[] fillStops;

    static Theme from(String saved) {
        String hex = saved == null ? "" : saved.trim().toLowerCase(Locale.US);
        if (!hex.matches("#[0-9a-f]{6}")) {
            hex = DEFAULT_PALETTE;
        }
        return new Theme(hex);
    }

    private Theme(String palette) {
        this.palette = palette;
        accent = Color.parseColor(palette);
        double[] accentHsl = toHsl(accent);
        secondary = fromHsl(accentHsl[0], accentHsl[1], Math.max(0.2, accentHsl[2] - 0.18));
        accentLine = shade(accent, 0.85);
        accentGlow = withAlpha(secondary, Math.round(0.85f * 255));
        accentSoft = withAlpha(accent, Math.round(0.14f * 255));
        accentInk = Color.WHITE;
        accentFill = fillColour(accent);
        shades = shades(accent);
        int[] accentFills = fillShades(accent);
        int[] secondaryFills = fillShades(secondary);
        fillStops = new int[accentFills.length + secondaryFills.length];
        System.arraycopy(accentFills, 0, fillStops, 0, accentFills.length);
        System.arraycopy(secondaryFills, 0, fillStops, accentFills.length, secondaryFills.length);
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /** Moves a colour's own lightness up or down, keeping its hue and saturation. */
    static int shiftLightness(int color, double delta) {
        double[] hsl = toHsl(color);
        double level = Math.max(0, Math.min(1, hsl[2] + delta));
        return fromHsl(hsl[0], hsl[1], level);
    }

    private static double[] toHsl(int color) {
        double r = Color.red(color) / 255.0;
        double g = Color.green(color) / 255.0;
        double b = Color.blue(color) / 255.0;
        double max = Math.max(r, Math.max(g, b));
        double min = Math.min(r, Math.min(g, b));
        double l = (max + min) / 2;
        if (max == min) {
            return new double[]{0, 0, l};
        }
        double d = max - min;
        double s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
        double h;
        if (max == r) {
            h = ((g - b) / d + (g < b ? 6 : 0)) * 60;
        } else if (max == g) {
            h = ((b - r) / d + 2) * 60;
        } else {
            h = ((r - g) / d + 4) * 60;
        }
        return new double[]{h, s, l};
    }

    private static int fromHsl(double h, double s, double l) {
        double c = (1 - Math.abs(2 * l - 1)) * s;
        double x = c * (1 - Math.abs(((h / 60) % 2) - 1));
        double m = l - c / 2;
        double r;
        double g;
        double b;
        if (h < 60) {
            r = c;
            g = x;
            b = 0;
        } else if (h < 120) {
            r = x;
            g = c;
            b = 0;
        } else if (h < 180) {
            r = 0;
            g = c;
            b = x;
        } else if (h < 240) {
            r = 0;
            g = x;
            b = c;
        } else if (h < 300) {
            r = x;
            g = 0;
            b = c;
        } else {
            r = c;
            g = 0;
            b = x;
        }
        return Color.rgb(channel(r + m), channel(g + m), channel(b + m));
    }

    private static int channel(double value) {
        return (int) Math.round(Math.max(0, Math.min(1, value)) * 255);
    }

    /** Multiplies each channel by factor, the way NetShell's shade() does. */
    private static int shade(int color, double factor) {
        return Color.rgb(
                (int) Math.round(Color.red(color) * factor),
                (int) Math.round(Color.green(color) * factor),
                (int) Math.round(Color.blue(color) * factor));
    }

    private static int lighter(double[] hsl, double share) {
        double l = Math.min(LIGHTEST, Math.max(0.16, hsl[2] + (LIGHTEST - hsl[2]) * share));
        return fromHsl(hsl[0], hsl[1], l);
    }

    /** Six shades of one colour: three lighter, the colour itself, two sunk below it. */
    private static int[] shades(int color) {
        double[] hsl = toHsl(color);
        return new int[]{
                lighter(hsl, 1),
                lighter(hsl, 0.66),
                lighter(hsl, 0.33),
                color,
                shade(color, 0.7),
                shade(color, 0.45)
        };
    }

    private static double luminance(int color) {
        double r = linear(Color.red(color) / 255.0);
        double g = linear(Color.green(color) / 255.0);
        double b = linear(Color.blue(color) / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    /** Darkens a colour only as far as white text needs for a 5:1 contrast. */
    private static int fillColour(int color) {
        double[] hsl = toHsl(color);
        double level = hsl[2];
        while (level > 0.05 && luminance(fromHsl(hsl[0], hsl[1], level)) > FILL_LUMINANCE) {
            level -= 0.01;
        }
        return fromHsl(hsl[0], hsl[1], level);
    }

    private static int[] fillShades(int color) {
        double[] hsl = toHsl(fillColour(color));
        int[] result = new int[FILL_DROPS.length];
        for (int i = 0; i < FILL_DROPS.length; i++) {
            result[i] = fromHsl(hsl[0], hsl[1], Math.max(0.04, hsl[2] - FILL_DROPS[i]));
        }
        return result;
    }
}
