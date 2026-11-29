package org.gtst.rewritekeyboard;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** App-private settings: API key, model, appearance, and recently used emoji. */
final class Prefs {
    private static final String FILE = "rewrite_keyboard";
    static final String KEY_API = "api_key";
    static final String KEY_MODEL = "model";
    static final String KEY_THEME = "theme";
    static final String KEY_LAYOUT = "layout";
    static final String KEY_HEIGHT = "key_height";      // "small" | "medium" | "large"
    static final String KEY_NUMBER_ROW = "number_row";
    static final String KEY_HAPTIC = "haptic";
    private static final String KEY_RECENT = "recent_emoji";
    private static final int MAX_RECENT = 32;

    private Prefs() {}

    static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static String apiKey(Context c) { return sp(c).getString(KEY_API, ""); }
    static String model(Context c) { return sp(c).getString(KEY_MODEL, AiWriter.DEFAULT_MODEL); }
    static String theme(Context c) { return sp(c).getString(KEY_THEME, "charcoal"); }
    static String layout(Context c) { return sp(c).getString(KEY_LAYOUT, "qwerty"); }
    static String keyHeight(Context c) { return sp(c).getString(KEY_HEIGHT, "medium"); }
    static boolean numberRow(Context c) { return sp(c).getBoolean(KEY_NUMBER_ROW, false); }
    static boolean haptic(Context c) { return sp(c).getBoolean(KEY_HAPTIC, true); }

    static void save(Context c, String apiKey, String model) {
        sp(c).edit().putString(KEY_API, apiKey.trim()).putString(KEY_MODEL, model).apply();
    }

    static int keyHeightDp(Context c) {
        switch (keyHeight(c)) {
            case "small": return 44;
            case "large": return 58;
            default: return 50;
        }
    }

    /** A string that changes whenever an appearance setting changes. */
    static String appearanceSignature(Context c) {
        return theme(c) + "|" + layout(c) + "|" + keyHeight(c) + "|" + numberRow(c);
    }

    static List<String> recentEmoji(Context c) {
        String s = sp(c).getString(KEY_RECENT, "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split(" ")));
    }

    static void addRecentEmoji(Context c, String emoji) {
        List<String> list = recentEmoji(c);
        list.remove(emoji);
        list.add(0, emoji);
        while (list.size() > MAX_RECENT) list.remove(list.size() - 1);
        sp(c).edit().putString(KEY_RECENT, String.join(" ", list)).apply();
    }
}
