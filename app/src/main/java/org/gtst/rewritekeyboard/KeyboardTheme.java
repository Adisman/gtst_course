package org.gtst.rewritekeyboard;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/** Colour themes for the keyboard. Drawables are built in code so adding a theme is one line. */
final class KeyboardTheme {
    final String id;
    final String name;
    final int background;
    final int key;
    final int keySpecial;
    final int keyPressed;
    final int keyText;
    final int accent;        // AI chips, enter key, selected emoji tab
    final int accentText;
    final int hint;          // status / secondary text

    private KeyboardTheme(String id, String name, int background, int key, int keySpecial,
                          int keyPressed, int keyText, int accent, int accentText, int hint) {
        this.id = id;
        this.name = name;
        this.background = background;
        this.key = key;
        this.keySpecial = keySpecial;
        this.keyPressed = keyPressed;
        this.keyText = keyText;
        this.accent = accent;
        this.accentText = accentText;
        this.hint = hint;
    }

    static final KeyboardTheme[] ALL = {
            t("charcoal", "Charcoal",      0xFF1F2329, 0xFF3A404A, 0xFF2B3038, 0xFF5A6372, 0xFFFFFFFF, 0xFF1E5C42, 0xFFFFFFFF, 0xFFB8C0CC),
            t("light",    "Light",         0xFFE8EAED, 0xFFFFFFFF, 0xFFCDD1D6, 0xFFB0B6BE, 0xFF202124, 0xFF1A73E8, 0xFFFFFFFF, 0xFF5F6368),
            t("amoled",   "AMOLED Black",  0xFF000000, 0xFF161616, 0xFF0C0C0C, 0xFF333333, 0xFFEDEDED, 0xFF333333, 0xFFFFFFFF, 0xFF9E9E9E),
            t("midnight", "Midnight Blue", 0xFF0F1A2E, 0xFF1E2D4A, 0xFF16233B, 0xFF33497A, 0xFFE3ECFF, 0xFF3D6BE0, 0xFFFFFFFF, 0xFF9DB0D6),
            t("forest",   "Forest",        0xFF14241A, 0xFF24402E, 0xFF1B3123, 0xFF3A6448, 0xFFE6F4EA, 0xFF4CAF50, 0xFF0B1F10, 0xFFA5C8AE),
            t("ocean",    "Ocean",         0xFF06303A, 0xFF0B4A59, 0xFF083B47, 0xFF12708A, 0xFFE0F7FA, 0xFF00ACC1, 0xFF002A31, 0xFF9BCFD8),
            t("sunset",   "Sunset",        0xFF2D1B2E, 0xFF4A2A40, 0xFF3A2135, 0xFF6E3C5C, 0xFFFFE9D6, 0xFFFF7043, 0xFF2D1300, 0xFFE0B3A8),
            t("rose",     "Rose",          0xFFFCE4EC, 0xFFFFFFFF, 0xFFF8BBD0, 0xFFF48FB1, 0xFF4A1830, 0xFFD81B60, 0xFFFFFFFF, 0xFF8E4A66),
            t("lavender", "Lavender",      0xFFEDE7F6, 0xFFFFFFFF, 0xFFD1C4E9, 0xFFB39DDB, 0xFF311B92, 0xFF7E57C2, 0xFFFFFFFF, 0xFF6A5A8C),
            t("sand",     "Sand",          0xFFF3EBDD, 0xFFFFFBF3, 0xFFE2D5BE, 0xFFCDB993, 0xFF3E2F1C, 0xFFB7791F, 0xFFFFFFFF, 0xFF7A6A52),
            t("contrast", "High Contrast", 0xFF000000, 0xFF000000, 0xFF000000, 0xFF444400, 0xFFFFFF00, 0xFFFFFF00, 0xFF000000, 0xFFFFFF00),
    };

    private static KeyboardTheme t(String id, String name, int bg, int key, int special, int pressed,
                                   int text, int accent, int accentText, int hint) {
        return new KeyboardTheme(id, name, bg, key, special, pressed, text, accent, accentText, hint);
    }

    static KeyboardTheme byId(String id) {
        for (KeyboardTheme t : ALL) if (t.id.equals(id)) return t;
        return ALL[0];
    }

    boolean isHighContrast() { return id.equals("contrast"); }

    Drawable keyBackground(float density) { return states(key, density); }

    Drawable specialKeyBackground(float density) { return states(keySpecial, density); }

    Drawable accentBackground(float density, float radiusDp) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(keyPressed, density, radiusDp));
        s.addState(new int[]{}, shape(accent, density, radiusDp));
        return s;
    }

    /** Transparent until pressed (used for emoji cells). */
    Drawable pressedOnlyBackground(float density) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(keyPressed, density, 8));
        s.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(0));
        return s;
    }

    private Drawable states(int normal, float density) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(keyPressed, density, 6));
        s.addState(new int[]{}, shape(normal, density, 6));
        return s;
    }

    private GradientDrawable shape(int color, float density, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * density);
        if (isHighContrast()) g.setStroke(Math.round(density), keyText);
        return g;
    }
}
